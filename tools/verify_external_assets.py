#!/usr/bin/env python3
"""Validate the private external asset store required for a complete release build.

This script never modifies the repository or the asset store. It derives the
required asset list from the tracked text data + tools/asset-contract.json, then
checks that every image, icon resource, content overlay URL and media URL exists
in ENDFIELD_ASSETS_DIR (outside the repository).

Exit code 0 means the store is complete and safe to stage. Any missing or
invalid file produces a non-zero exit code with a readable list of problems.
"""

from __future__ import annotations

import argparse
import json
import os
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
WEBP_MAGIC = b"RIFF"
PNG_MAGIC = b"\x89PNG\r\n\x1a\n"


def load_json(path: Path):
    with path.open("r", encoding="utf-8") as fh:
        return json.load(fh)


def fail(errors: list[str], title: str) -> int:
    print(f"ERROR: {title}", file=sys.stderr)
    for line in errors[:60]:
        print(f"  - {line}", file=sys.stderr)
    if len(errors) > 60:
        print(f"  ... and {len(errors) - 60} more problem(s)", file=sys.stderr)
    return 1


def is_http_url(value) -> bool:
    return isinstance(value, str) and value.startswith(("https://", "http://")) and len(value) > 12


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=REPO_ROOT)
    parser.add_argument(
        "--assets-dir",
        type=Path,
        default=Path(os.environ.get("ENDFIELD_ASSETS_DIR", "")).expanduser()
        if os.environ.get("ENDFIELD_ASSETS_DIR")
        else None,
    )
    args = parser.parse_args()

    repo = args.repo.resolve()
    assets_dir = args.assets_dir
    if assets_dir is None:
        print(
            "ERROR: external assets directory is not configured.\n"
            "Set ENDFIELD_ASSETS_DIR (or pass --assets-dir) to the private asset store outside the repository.",
            file=sys.stderr,
        )
        return 2
    assets_dir = assets_dir.expanduser().resolve()

    errors: list[str] = []
    if not assets_dir.is_dir():
        return fail([f"asset store directory does not exist: {assets_dir}"], "External asset store missing")
    try:
        assets_dir.relative_to(repo)
        return fail([f"{assets_dir} is inside the repository; store media outside Git"], "Asset store location invalid")
    except ValueError:
        pass

    data_dir = repo / "content" / "data"
    contract = load_json(repo / "tools" / "asset-contract.json")
    expected_counts = contract["expectedCounts"]
    intentional_missing = set(contract.get("intentionallyMissingPaths", []))

    operators = load_json(data_dir / "operators.json")
    weapons = load_json(data_dir / "weapons.json")
    gear_sets = load_json(data_dir / "gear_sets.json")
    gear_items = load_json(data_dir / "gear_items.json")
    content = load_json(data_dir / "content.json")
    academy_assets = load_json(data_dir / "academy_assets.json")
    media_manifest = load_json(data_dir / "media_manifest.json")

    operator_paths = {f"{o['imageDir'].rstrip('/')}/portrait.webp" for o in operators}
    weapon_icon_paths = {w["icon"] for w in weapons if w.get("icon")}
    weapon_full_paths = {w["full"] for w in weapons if w.get("full")}
    gear_set_paths = {g["icon"] for g in gear_sets if g.get("icon")}
    gear_item_paths = {g["icon"] for g in gear_items if g.get("icon")}
    academy_paths = {a["path"] for a in academy_assets["assets"]}
    content_image_paths = {c["image"] for c in content if c.get("image")}

    # Legacy content.json intentionally references two images with no verified source.
    content_required = content_image_paths - intentional_missing
    legacy_extras = content_required - (
        operator_paths | weapon_icon_paths | weapon_full_paths | gear_set_paths | gear_item_paths | academy_paths
    )
    required = (
        operator_paths
        | weapon_icon_paths
        | weapon_full_paths
        | gear_set_paths
        | gear_item_paths
        | content_required
        | academy_paths
    )

    actual_counts = {
        "operatorPortraits": len(operator_paths),
        "weaponIcons": len(weapon_icon_paths),
        "weaponFull": len(weapon_full_paths),
        "gearSets": len(gear_set_paths),
        "gearItems": len(gear_item_paths),
        "academyItems": sum(1 for a in academy_assets["assets"] if a.get("kind") == "item"),
        "academyEnemies": sum(1 for a in academy_assets["assets"] if a.get("kind") == "enemy"),
        "academyFactory": sum(1 for a in academy_assets["assets"] if a.get("kind") == "factory"),
        "academyWorld": sum(1 for a in academy_assets["assets"] if a.get("kind") == "world"),
        "legacyEntryExtras": len(legacy_extras),
        "totalUniqueImages": len(required),
    }
    for key, expected in expected_counts.items():
        if actual_counts.get(key) != expected:
            errors.append(
                f"repo content count mismatch for {key}: content has {actual_counts.get(key)}, contract expects {expected}"
            )

    for path in sorted(required):
        if path in intentional_missing:
            errors.append(f"required path is also listed as intentionally missing: {path}")
        file = assets_dir / "assets" / path
        if not file.is_file():
            errors.append(f"missing image: assets/{path}")
            continue
        if file.stat().st_size < 12:
            errors.append(f"empty/tiny image: assets/{path} ({file.stat().st_size} bytes)")
            continue
        head = file.read_bytes()[:16]
        if file.suffix.lower() == ".webp":
            if not (head.startswith(WEBP_MAGIC) and head[8:12] == b"WEBP"):
                errors.append(f"invalid WebP file: assets/{path}")
        elif file.suffix.lower() == ".png":
            if not head.startswith(PNG_MAGIC):
                errors.append(f"invalid PNG file: assets/{path}")

    # Detect unexpected media that would silently widen the packaged asset set.
    media_root = assets_dir / "assets"
    found_media: set[str] = set()
    if media_root.is_dir():
        for dirpath, _dirnames, filenames in os.walk(media_root):
            for name in filenames:
                p = Path(dirpath) / name
                rel = p.relative_to(media_root).as_posix()
                if p.suffix.lower() in {".webp", ".png", ".jpg", ".jpeg", ".gif", ".mp4", ".webm"}:
                    found_media.add(rel)
    extras = sorted(found_media - required)
    if extras:
        errors.append(
            f"unexpected extra media under {media_root} ({len(extras)} files): "
            + ", ".join(extras[:8])
            + (" ..." if len(extras) > 8 else "")
        )

    # Required original UI/game icon resources (drop-in source resources).
    required_res = contract["requiredRes"]
    for name in required_res["drawable"]:
        f = assets_dir / "res" / "drawable" / name
        if not f.is_file() or f.stat().st_size < 20:
            errors.append(f"missing/empty drawable resource: res/drawable/{name}")
        elif not (
            f.read_bytes().lstrip().startswith(b"<?xml")
            or f.read_bytes().lstrip().startswith(b"<vector")
        ):
            errors.append(f"drawable resource is not XML: res/drawable/{name}")
    for name in required_res["drawable-nodpi"]:
        f = assets_dir / "res" / "drawable-nodpi" / name
        if not f.is_file() or f.stat().st_size < 20:
            errors.append(f"missing/empty drawable resource: res/drawable-nodpi/{name}")
        elif not f.read_bytes().startswith(PNG_MAGIC):
            errors.append(f"drawable-nodpi resource is not PNG: res/drawable-nodpi/{name}")

    # Content overlay: real source URLs and optional media URLs, complete for the full APK.
    overlay_path = assets_dir / "content" / "data-overlay.json"
    if not overlay_path.is_file():
        errors.append("missing content/data-overlay.json in external asset store")
    else:
        try:
            overlay = load_json(overlay_path)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"invalid JSON in content/data-overlay.json: {exc}")
            overlay = None
        if isinstance(overlay, dict):
            source_urls = overlay.get("sourceUrls")
            expected_source_files = contract["requiredOverlaySourceUrls"]
            if not isinstance(source_urls, dict):
                errors.append("overlay.sourceUrls must be an object")
            else:
                for filename, expected_count in expected_source_files.items():
                    mapping = source_urls.get(filename)
                    if not isinstance(mapping, dict):
                        errors.append(f"overlay.sourceUrls missing object for {filename}")
                        continue
                    if len(mapping) != expected_count:
                        errors.append(
                            f"overlay.sourceUrls[{filename}] has {len(mapping)} entries, expected {expected_count}"
                        )
                    for key, url in mapping.items():
                        if not is_http_url(url):
                            errors.append(f"overlay sourceUrl invalid for {filename}:{key}")
                if set(source_urls) != set(expected_source_files):
                    errors.append(
                        f"overlay.sourceUrls file keys mismatch: {sorted(source_urls)} vs {sorted(expected_source_files)}"
                    )

                # Compare keys against the real catalog IDs / JSON keys.
                id_sets = {
                    "content.json": {c["id"] for c in content},
                    "operators.json": {o["id"] for o in operators},
                    "weapons.json": {w["id"] for w in weapons},
                    "gear_items.json": {g["id"] for g in gear_items},
                    "gear_sets.json": {g["id"] for g in gear_sets},
                    "operator_details.json": set(load_json(data_dir / "operator_details.json").keys()),
                }
                for filename, ids in id_sets.items():
                    mapping = source_urls.get(filename) if isinstance(source_urls, dict) else None
                    if isinstance(mapping, dict) and set(mapping) != ids:
                        missing = sorted(ids - set(mapping))
                        extra = sorted(set(mapping) - ids)
                        errors.append(
                            f"overlay.sourceUrls[{filename}] keys differ from catalog IDs "
                            f"(missing {len(missing)}, extra {len(extra)})"
                        )

            media_assets = overlay.get("mediaAssets")
            if not isinstance(media_assets, dict):
                errors.append("overlay.mediaAssets must be an object")
            else:
                expected_media_ids = {a["assetId"] for a in media_manifest["assets"]}
                if len(media_assets) != contract["requiredMediaAssetCount"]:
                    errors.append(
                        f"overlay.mediaAssets has {len(media_assets)} entries, expected {contract['requiredMediaAssetCount']}"
                    )
                if set(media_assets) != expected_media_ids:
                    errors.append("overlay.mediaAssets keys differ from content/data/media_manifest.json asset IDs")
                for asset_id, meta in media_assets.items():
                    if not isinstance(meta, dict):
                        errors.append(f"overlay.mediaAssets[{asset_id}] must be an object")
                        continue
                    if not is_http_url(meta.get("url")):
                        errors.append(f"overlay.mediaAssets[{asset_id}].url missing/invalid")
                    if not isinstance(meta.get("source"), str) or not meta["source"].strip():
                        errors.append(f"overlay.mediaAssets[{asset_id}].source missing")

            media_config = overlay.get("mediaConfig")
            if not isinstance(media_config, dict):
                errors.append("overlay.mediaConfig must be an object")
            else:
                for key in ("cdnBaseUrlNote", "optionalDownloadable", "bundled"):
                    if not media_config.get(key):
                        errors.append(f"overlay.mediaConfig.{key} is required")
                joined = json.dumps(media_config, ensure_ascii=False)
                for stale in ("public repository bundles no", "empty in the public repository", "no game artwork"):
                    if stale in joined:
                        errors.append(f"overlay.mediaConfig still contains public-repo placeholder wording: {stale!r}")
        elif overlay is not None:
            errors.append("content/data-overlay.json must be a JSON object")

    if errors:
        return fail(errors, f"External asset store is incomplete or invalid: {assets_dir}")

    total_bytes = sum(p.stat().st_size for p in assets_dir.rglob("*") if p.is_file())
    print("External asset store validation: OK")
    print(f"  location: {assets_dir}")
    print(f"  images: {len(required)} required files (all present, magic valid, no extras)")
    for key in expected_counts:
        print(f"    {key}: {actual_counts[key]}")
    print(
        "  resources: "
        f"{len(required_res['drawable'])} drawable XML + {len(required_res['drawable-nodpi'])} drawable-nodpi PNG"
    )
    print(
        f"  content overlay: {sum(contract['requiredOverlaySourceUrls'].values())} source URLs, "
        f"{contract['requiredMediaAssetCount']} optional media URLs"
    )
    print(f"  total store size: {total_bytes / (1024 * 1024):.2f} MiB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
