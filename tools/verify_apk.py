#!/usr/bin/env python3
"""Verify that a built Endfield Codex APK is a complete, standalone full build.

Checks performed:
  * APK zip integrity, package id/version, min/target SDK
  * all 647 required WebP images present under assets/ (bytes match the external
    asset store when --assets-dir is supplied) and no optional videos/splash are
    accidentally baked into the APK
  * full-build JSON transformations in assets/data/*.json (bundled_local
    statuses, real source URLs, 61 optional media URLs, full license notices)
  * all 88 original game icon resources compiled into resources.arsc (63 XML +
    25 PNG; the 20 placeholder collisions must resolve to PNG game icons) plus
    the 13 bundled OFL fonts and youtube_player.html
  * APK signature via apksigner (release builds must be signed by the Endfield
    Codex release certificate and must not be debuggable)
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import zipfile
from pathlib import Path

WEBP_MAGIC = b"RIFF"
PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
EXPECTED_PACKAGE = "com.fem.endfield_codex"
EXPECTED_VERSION_CODE = "1001"
EXPECTED_VERSION_NAME = "0.1.0-beta"
FORBIDDEN_TEXT = (
    "not_bundled",
    "public build",
    "public repository",
    "\u0646\u0633\u062e\u0647\u0654 \u0639\u0645\u0648\u0645\u06cc",
    "\u0628\u0633\u062a\u0647\u200c\u0628\u0646\u062f\u06cc \u0646\u0634\u062f\u0647",
)


def find_build_tool(name: str) -> str:
    env_key = name.upper().replace("-", "_") + "_BIN"
    candidates: list[Path] = []
    if os.environ.get(env_key):
        candidates.append(Path(os.environ[env_key]))
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if sdk:
        build_tools = Path(sdk) / "build-tools"
        # Prefer 34.0.0 on Termux where newer aapt2 builds can fail to exec.
        candidates.append(build_tools / "34.0.0" / name)
        if build_tools.is_dir():
            for ver in sorted((p for p in build_tools.iterdir() if p.is_dir()), reverse=True):
                candidates.append(ver / name)
    candidates.extend(
        [
            Path.home() / "Tools" / "android-sdk" / "build-tools" / "34.0.0" / name,
            Path.home() / "Tools" / "android-sdk" / "build-tools"
            / sorted(
                (p.name for p in (Path.home() / "Tools" / "android-sdk" / "build-tools").glob("*")),
                reverse=True,
            )[0]
            / name
            if (Path.home() / "Tools" / "android-sdk" / "build-tools").is_dir()
            else Path("/nonexistent") / name,
        ]
    )
    for c in candidates:
        if c.is_file() and os.access(c, os.X_OK):
            try:
                probe = subprocess.run([str(c), "version"], capture_output=True, text=True, timeout=20)
                if probe.returncode == 0:
                    return str(c)
            except Exception:
                pass
    raise SystemExit(f"ERROR: could not find a working {name}; set {env_key} or ANDROID_HOME")


def run(cmd: list[str], *, timeout: int = 120) -> subprocess.CompletedProcess[str]:
    return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def parse_resource_dump(text: str) -> dict[tuple[str, str], list[dict[str, str]]]:
    resources: dict[tuple[str, str], list[dict[str, str]]] = {}
    current: tuple[str, str] | None = None
    res_re = re.compile(r"^\s*resource 0x[0-9a-fA-F]+ (\w+)/(\S+)\s*$")
    for line in text.splitlines():
        m = res_re.match(line)
        if m:
            current = (m.group(1), m.group(2))
            resources.setdefault(current, [])
            continue
        if current is not None:
            fm = re.search(r"\(file\) (\S+)(?: type=(\w+))?", line)
            if fm:
                cfg_match = re.search(r"\(([^)]*)\)\s+\(file\)", line)
                resources[current].append(
                    {
                        "file": fm.group(1),
                        "type": fm.group(2) or "",
                        "config": cfg_match.group(1) if cfg_match else "",
                        "line": line.strip(),
                    }
                )
    return resources


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--assets-dir", type=Path, default=None)
    parser.add_argument("--mode", choices=["debug", "release"], required=True)
    args = parser.parse_args()

    repo = args.repo.resolve()
    apk = args.apk.resolve()
    errors: list[str] = []
    notes: list[str] = []

    def problem(msg: str) -> None:
        errors.append(msg)

    if not apk.is_file():
        print(f"ERROR: APK not found: {apk}", file=sys.stderr)
        return 2

    aapt2 = find_build_tool("aapt2")
    apksigner = find_build_tool("apksigner")

    # ---------------------------------------------------------------- badging
    badging_res = run([aapt2, "dump", "badging", str(apk)])
    badging = badging_res.stdout + badging_res.stderr
    if badging_res.returncode != 0:
        problem(f"aapt2 dump badging failed: {badging[:300]}")
    pkg_match = re.search(
        r"package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'", badging
    )
    if not pkg_match:
        problem("could not parse package/version from aapt2 dump badging")
    else:
        pkg, vcode, vname = pkg_match.groups()
        if pkg != EXPECTED_PACKAGE:
            problem(f"package mismatch: {pkg} != {EXPECTED_PACKAGE}")
        if vcode != EXPECTED_VERSION_CODE:
            problem(f"versionCode mismatch: {vcode} != {EXPECTED_VERSION_CODE}")
        if vname != EXPECTED_VERSION_NAME:
            problem(f"versionName mismatch: {vname} != {EXPECTED_VERSION_NAME}")
        notes.append(f"package {pkg} {vname} ({vcode})")
    if "minSdkVersion:'26'" not in badging:
        problem("minSdkVersion is not 26")
    if "targetSdkVersion:'35'" not in badging:
        problem("targetSdkVersion is not 35")
    is_debuggable = "application-debuggable" in badging
    if args.mode == "release" and is_debuggable:
        problem("release APK is marked debuggable")

    # ------------------------------------------------------------ signature
    sig_res = run([apksigner, "verify", "--verbose", "--print-certs", str(apk)])
    sig_out = sig_res.stdout + sig_res.stderr
    if sig_res.returncode != 0:
        problem(f"apksigner verify failed (exit {sig_res.returncode}): {sig_out[:500]}")
    else:
        if "Verified using v2 scheme (APK Signature Scheme v2): true" not in sig_out:
            problem("APK is not verified with APK Signature Scheme v2")
        if args.mode == "release":
            if "Verified using v3 scheme (APK Signature Scheme v3): true" not in sig_out:
                problem("release APK is not verified with APK Signature Scheme v3")
            if "Signer #1 certificate DN: CN=Endfield Codex" not in sig_out:
                problem("release APK is not signed with the Endfield Codex release certificate")
        notes.append("signed (" + ("release cert CN=Endfield Codex" if args.mode == "release" else "debug cert") + ")")

    # ------------------------------------------------------ contract + repo
    contract = json.loads((repo / "tools" / "asset-contract.json").read_text(encoding="utf-8"))
    data_dir = repo / "content" / "data"
    operators = json.loads((data_dir / "operators.json").read_text(encoding="utf-8"))
    weapons = json.loads((data_dir / "weapons.json").read_text(encoding="utf-8"))
    gear_sets = json.loads((data_dir / "gear_sets.json").read_text(encoding="utf-8"))
    gear_items = json.loads((data_dir / "gear_items.json").read_text(encoding="utf-8"))
    content = json.loads((data_dir / "content.json").read_text(encoding="utf-8"))
    academy_assets = json.loads((data_dir / "academy_assets.json").read_text(encoding="utf-8"))
    media_manifest = json.loads((data_dir / "media_manifest.json").read_text(encoding="utf-8"))

    intentional_missing = set(contract.get("intentionallyMissingPaths", []))
    required_images = (
        {f"{o['imageDir'].rstrip('/')}/portrait.webp" for o in operators}
        | {w["icon"] for w in weapons if w.get("icon")}
        | {w["full"] for w in weapons if w.get("full")}
        | {g["icon"] for g in gear_sets if g.get("icon")}
        | {g["icon"] for g in gear_items if g.get("icon")}
        | {a["path"] for a in academy_assets["assets"]}
        | {c["image"] for c in content if c.get("image") and c["image"] not in intentional_missing}
    )
    if len(required_images) != contract["expectedCounts"]["totalUniqueImages"]:
        problem(
            f"repo required image count changed: {len(required_images)} != "
            f"{contract['expectedCounts']['totalUniqueImages']}"
        )

    # ------------------------------------------------------------- zip / assets
    try:
        zf = zipfile.ZipFile(apk)
    except zipfile.BadZipFile as exc:
        print(f"ERROR: invalid APK zip: {exc}", file=sys.stderr)
        return 1
    with zf:
        bad = zf.testzip()
        if bad is not None:
            problem(f"zip CRC failure at {bad}")
        names = set(zf.namelist())

        # Required full-build content JSON files.
        expected_data_files = {p.name for p in data_dir.glob("*.json")}
        for name in sorted(expected_data_files):
            if f"assets/data/{name}" not in names:
                problem(f"missing APK data asset assets/data/{name}")
        for required in ("assets/licenses/licenses.json", "assets/youtube_player.html"):
            if required not in names:
                problem(f"missing APK asset {required}")

        # Bundle media check: exactly the 647 required WebP images, nothing optional.
        found_media = {
            n[len("assets/"):]
            for n in names
            if n.startswith("assets/") and n.lower().endswith((".webp", ".png", ".jpg", ".jpeg", ".gif", ".mp4", ".webm", ".mov"))
        }
        missing_media = sorted(required_images - found_media)
        extra_media = sorted(found_media - required_images)
        if missing_media:
            problem(f"APK is missing {len(missing_media)} required images, e.g. {missing_media[:5]}")
        if extra_media:
            problem(f"APK has {len(extra_media)} unexpected media files, e.g. {extra_media[:5]}")

        store_assets = None
        if args.assets_dir is not None:
            store_assets = args.assets_dir.expanduser().resolve() / "assets"
            if not store_assets.is_dir():
                problem(f"assets store missing: {store_assets}")
                store_assets = None

        image_bytes_ok = 0
        image_hash_ok = 0
        for rel in sorted(required_images):
            entry = f"assets/{rel}"
            if entry not in names:
                continue
            raw = zf.read(entry)
            if len(raw) < 12 or raw[:4] != WEBP_MAGIC or raw[8:12] != b"WEBP":
                problem(f"invalid WebP asset in APK: {entry}")
                continue
            image_bytes_ok += 1
            if store_assets is not None:
                src = store_assets / rel
                if src.is_file() and sha256_bytes(src.read_bytes()) == sha256_bytes(raw):
                    image_hash_ok += 1
                elif src.is_file():
                    problem(f"APK asset bytes differ from external store: {rel}")
        if store_assets is not None and image_hash_ok != len(required_images):
            problem(f"only {image_hash_ok}/{len(required_images)} images matched external store hashes")
        notes.append(f"{image_bytes_ok}/{len(required_images)} required WebP images present")

        # ------------------------------------------------- full-build JSON checks
        def load_apk_json(name: str):
            entry = f"assets/data/{name}"
            if entry not in names:
                return None
            try:
                return json.loads(zf.read(entry).decode("utf-8"))
            except Exception as exc:  # noqa: BLE001
                problem(f"invalid JSON in {entry}: {exc}")
                return None

        for name in sorted(expected_data_files):
            entry = f"assets/data/{name}"
            if entry not in names:
                continue
            text = zf.read(entry).decode("utf-8", errors="replace")
            low = text.lower()
            for marker in FORBIDDEN_TEXT:
                if marker.lower() in low:
                    problem(f"public-build placeholder marker {marker!r} leaked into {entry}")

        def walk_asset_statuses(node, out: list[str]) -> None:
            if isinstance(node, dict):
                for k, v in node.items():
                    if k in ("assetStatus", "status") and isinstance(v, str):
                        out.append(v)
                    else:
                        walk_asset_statuses(v, out)
            elif isinstance(node, list):
                for v in node:
                    walk_asset_statuses(v, out)

        apk_aa = load_apk_json("academy_assets.json")
        if isinstance(apk_aa, dict):
            recs = apk_aa.get("assets", [])
            if len(recs) != 120:
                problem(f"APK academy_assets.json has {len(recs)} records, expected 120")
            if "bundled" not in apk_aa.get("policy", "").lower():
                problem("APK academy_assets.json policy is not full-build wording")
            if apk_aa.get("counts", {}).get("missing") != 0:
                problem("APK academy_assets.json counts.missing is not 0")
            for rec in recs:
                if rec.get("status") != "bundled_local":
                    problem(f"APK academy_assets.json status {rec.get('status')!r} for {rec.get('id')}")
                    break
                if "gryphline" not in rec.get("license", "").lower():
                    problem(f"APK academy_assets.json license missing attribution for {rec.get('id')}")
                    break
                if not str(rec.get("sourceUrl", "")).startswith("https://"):
                    problem(f"APK academy_assets.json sourceUrl missing for {rec.get('id')}")
                    break
            src_text = json.dumps(apk_aa.get("sources", []), ensure_ascii=False).lower()
            if "cc by-sa 4.0" not in src_text or "gryphline" not in src_text:
                problem("APK academy_assets.json sources lack CC BY-SA / Gryphline attribution")

        apk_academy = load_apk_json("academy.json")
        if isinstance(apk_academy, dict):
            statuses: list[str] = []
            walk_asset_statuses(apk_academy, statuses)
            if len(apk_academy.get("lessons", [])) != 50:
                problem(f"APK academy.json has {len(apk_academy.get('lessons', []))} lessons, expected 50")
            if set(statuses) != {"bundled_local"} or len(statuses) < 50:
                problem(f"APK academy.json asset statuses not fully bundled_local: {set(statuses)} ({len(statuses)})")

        apk_codex = load_apk_json("academy_codex.json")
        if isinstance(apk_codex, dict):
            statuses = []
            walk_asset_statuses(apk_codex, statuses)
            if set(statuses) != {"bundled_local"} or len(statuses) != 120:
                problem(f"APK academy_codex.json asset statuses wrong: {set(statuses)} ({len(statuses)})")

        apk_media = load_apk_json("media_manifest.json")
        if isinstance(apk_media, dict):
            assets = apk_media.get("assets", [])
            if len(assets) != 61:
                problem(f"APK media_manifest.json has {len(assets)} assets, expected 61")
            types: dict[str, int] = {}
            for a in assets:
                types[a.get("type", "")] = types.get(a.get("type", ""), 0) + 1
                if not str(a.get("url", "")).startswith(("https://", "http://")):
                    problem(f"APK media_manifest.json missing URL for {a.get('assetId')}")
                    break
                if not str(a.get("source", "")).strip():
                    problem(f"APK media_manifest.json missing source for {a.get('assetId')}")
                    break
            if types != {"splash": 36, "video": 25}:
                problem(f"APK media_manifest.json asset types unexpected: {types}")
            cfg = apk_media.get("config", {})
            joined_cfg = json.dumps(cfg, ensure_ascii=False).lower()
            if "public repository" in joined_cfg or "no game artwork" in joined_cfg:
                problem("APK media_manifest.json config still has public-build placeholder wording")
            if "36 operator portraits" not in joined_cfg:
                problem("APK media_manifest.json config does not describe bundled portraits")

        source_url_checks = {
            "content.json": (list, None),
            "operators.json": (list, None),
            "weapons.json": (list, None),
            "gear_items.json": (list, None),
            "gear_sets.json": (list, None),
            "operator_details.json": (dict, None),
        }
        expected_url_counts = contract["requiredOverlaySourceUrls"]
        for name, (kind, _) in source_url_checks.items():
            data = load_apk_json(name)
            if data is None:
                continue
            if kind is list and isinstance(data, list):
                urls = [item.get("sourceUrl", "") for item in data if isinstance(item, dict)]
            elif kind is dict and isinstance(data, dict):
                urls = [item.get("sourceUrl", "") for item in data.values() if isinstance(item, dict)]
            else:
                problem(f"APK {name} has unexpected JSON root type")
                continue
            valid = [u for u in urls if isinstance(u, str) and u.startswith(("https://", "http://"))]
            if len(valid) != expected_url_counts[name] or len(urls) != expected_url_counts[name]:
                problem(
                    f"APK {name} has {len(valid)}/{len(urls)} non-empty source URLs, "
                    f"expected {expected_url_counts[name]}"
                )

        apk_licenses = None
        lic_entry = "assets/licenses/licenses.json"
        if lic_entry in names:
            try:
                apk_licenses = json.loads(zf.read(lic_entry).decode("utf-8"))
            except Exception as exc:  # noqa: BLE001
                problem(f"invalid JSON in {lic_entry}: {exc}")
        if isinstance(apk_licenses, dict):
            app_meta = apk_licenses.get("app", {})
            if app_meta.get("package") != EXPECTED_PACKAGE or str(app_meta.get("versionCode")) != EXPECTED_VERSION_CODE:
                problem("APK licenses.json app metadata mismatch")
            deps = apk_licenses.get("dependencies", [])
            if len(deps) < 50:
                problem(f"APK licenses.json has only {len(deps)} runtime dependencies")
            notice_map = {a.get("id"): a for a in apk_licenses.get("assets", []) if isinstance(a, dict)}
            required_notices = {
                "app",
                "font-barlow",
                "font-chakra-petch",
                "font-mikhak",
                "font-vazirmatn",
                "lucide-icons",
                "endfield-wiki",
                "game-assets",
            }
            missing_notices = sorted(required_notices - set(notice_map))
            if missing_notices:
                problem(f"APK licenses.json missing asset notices: {missing_notices}")
            game_notice = notice_map.get("game-assets", {})
            wiki_notice = notice_map.get("endfield-wiki", {})
            if "full apk" not in str(game_notice.get("text", "")).lower():
                problem("APK licenses.json game-assets notice is not full-build wording")
            if "bundled in this full apk" not in str(wiki_notice.get("text", "")).lower():
                problem("APK licenses.json wiki notice does not credit bundled guide images")
            if "public repository" in json.dumps(apk_licenses, ensure_ascii=False).lower():
                problem("APK licenses.json contains public-repository wording")
            texts = apk_licenses.get("licenseTexts", {})
            apache_text = texts.get("Apache-2.0", "")
            if "Apache License" not in apache_text or "Version 2.0" not in apache_text[:200]:
                problem("APK licenses.json missing Apache-2.0 license text")

        # ----------------------------------------- compiled resources / icons
        res_dump = run([aapt2, "dump", "resources", str(apk)])
        if res_dump.returncode != 0:
            problem(f"aapt2 dump resources failed: {res_dump.stderr[:300]}")
            resources: dict[tuple[str, str], list[dict[str, str]]] = {}
        else:
            resources = parse_resource_dump(res_dump.stdout)

        required_res = contract["requiredRes"]
        xml_names = {n.rsplit(".", 1)[0] for n in required_res["drawable"]}
        png_names = {n.rsplit(".", 1)[0] for n in required_res["drawable-nodpi"]}
        # The 20 placeholder collisions in repo main res must resolve to PNG game icons.
        override_png = sorted(png_names - {"ic_endfield_industries", "ic_rarity_3", "ic_rarity_4", "ic_rarity_5", "ic_rarity_6"})
        missing_drawables: list[str] = []
        wrong_type: list[str] = []
        icon_count = 0
        for name in sorted(xml_names | png_names):
            entries = resources.get(("drawable", name))
            if not entries:
                missing_drawables.append(name)
                continue
            icon_count += 1
            types = {e["type"] for e in entries if e["type"]}
            files_exist = all(e["file"] in names for e in entries)
            if not files_exist:
                problem(f"drawable/{name} points to file missing from APK")
            if name in png_names:
                if "PNG" not in types:
                    wrong_type.append(f"{name} (expected PNG, got {sorted(types)})")
                else:
                    for e in entries:
                        raw = zf.read(e["file"])
                        if not raw.startswith(PNG_MAGIC):
                            problem(f"drawable/{name} file {e['file']} is not a PNG")
                            break
            elif name in xml_names:
                if "XML" not in types:
                    wrong_type.append(f"{name} (expected XML, got {sorted(types)})")
        if missing_drawables:
            problem(f"APK missing {len(missing_drawables)} required game icons: {missing_drawables[:8]}")
        if wrong_type:
            problem(f"APK icon resource type mismatch: {wrong_type[:8]}")
        # Explicitly verify the 20 overridden placeholder slots use PNG game icons.
        for name in override_png:
            entries = resources.get(("drawable", name), [])
            if not any(e["type"] == "PNG" for e in entries):
                problem(f"drawable/{name} placeholder was not overridden by the original PNG icon")
                break
        notes.append(f"{icon_count}/88 original game icon resources compiled")

        # 13 bundled OFL fonts.
        expected_fonts = sorted(p.stem for p in (repo / "app" / "src" / "main" / "res" / "font").glob("*.ttf"))
        missing_fonts = []
        for font in expected_fonts:
            entries = resources.get(("font", font))
            if not entries or not any(e["file"] in names for e in entries):
                missing_fonts.append(font)
        if missing_fonts:
            problem(f"APK missing bundled fonts: {missing_fonts}")
        notes.append(f"{len(expected_fonts) - len(missing_fonts)}/{len(expected_fonts)} fonts compiled")

    if errors:
        print(f"ERROR: APK verification failed for {apk}:", file=sys.stderr)
        for e in errors[:80]:
            print(f"  - {e}", file=sys.stderr)
        if len(errors) > 80:
            print(f"  ... and {len(errors) - 80} more", file=sys.stderr)
        return 1

    print(f"APK verification OK ({args.mode}): {apk}")
    print(f"  size: {apk.stat().st_size} bytes")
    print(f"  sha256: {sha256_bytes(apk.read_bytes())}")
    for note in notes:
        print(f"  {note}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
