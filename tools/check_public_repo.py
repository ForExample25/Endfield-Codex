#!/usr/bin/env python3
"""Verify the public repository tracks only source/text and keeps game media out.

Checks:
  * no tracked APK/AAB, keystore, local.properties, local-config, build output
  * tracked media is limited to launcher PNGs, 13 OFL fonts and documentation
    images under docs/assets/ (hero banner + UI screenshots)
  * app/src/main/assets contains no game images/videos or media directories
  * tracked content/data JSON stays sanitized (not_bundled statuses, empty
    optional media URLs, sanitized academy_assets policy/licenses)
  * .gitignore keeps release/, dist/, secrets and private config ignored
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

MEDIA_EXT = {
    ".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".avif",
    ".mp4", ".webm", ".mov", ".mkv", ".avi",
    ".mp3", ".wav", ".ogg", ".m4a", ".flac",
    ".ttf", ".otf", ".woff", ".woff2",
}
ALLOWED_MEDIA_RE = (
    re.compile(r"^app/src/main/res/mipmap-[a-z0-9-]+/ic_launcher(_foreground|_round)?\.png$"),
    re.compile(r"^app/src/main/res/font/[a-z0-9_]+\.ttf$"),
    re.compile(r"^docs/assets/hero-banner\.webp$"),
    re.compile(r"^docs/assets/screenshots/[a-z0-9-]+\.webp$"),
)
ALLOWED_APP_MEDIA_COUNT = 15 + 13  # 5 densities x 3 launcher icons + 13 OFL fonts
ALLOWED_DOC_MEDIA_COUNT = 15  # 1 hero banner + 14 UI screenshots
ALLOWED_MEDIA_COUNT = ALLOWED_APP_MEDIA_COUNT + ALLOWED_DOC_MEDIA_COUNT
FORBIDDEN_PREFIXES = (
    "release/",
    "dist/",
    "local-config/",
    "app/build/",
    "build/",
    ".gradle/",
    "source_assets/",
    "optimized_media/",
    "scripts/",
)
FORBIDDEN_NAMES = {
    "keystore.properties",
    "local.properties",
    "ASSETS.md",
    "docs/ASSET_AUDIT.md",
    "docs/ASSET_OPTIMIZATION_REPORT.md",
    "docs/MEDIA_DELIVERY.md",
    "docs/asset_optimization_results.json",
}
FORBIDDEN_SUFFIXES = (".apk", ".aab", ".jks", ".keystore", ".p12")


def git_files(repo: Path) -> list[str]:
    res = subprocess.run(
        ["git", "-C", str(repo), "ls-files", "-z"], capture_output=True, check=True
    )
    return sorted(p for p in res.stdout.decode("utf-8").split("\0") if p)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parent.parent)
    args = parser.parse_args()
    repo = args.repo.resolve()
    errors: list[str] = []

    tracked = git_files(repo)
    if not tracked:
        errors.append("git ls-files returned no files (not a git repository?)")

    media: list[str] = []
    for rel in tracked:
        path = Path(rel)
        if rel in FORBIDDEN_NAMES or any(rel.startswith(p) for p in FORBIDDEN_PREFIXES):
            errors.append(f"forbidden path is tracked: {rel}")
        if rel.lower().endswith(FORBIDDEN_SUFFIXES):
            errors.append(f"forbidden artifact/secret is tracked: {rel}")
        if path.suffix.lower() in MEDIA_EXT:
            media.append(rel)
            if not any(rx.match(rel) for rx in ALLOWED_MEDIA_RE):
                errors.append(f"unwanted media file is tracked: {rel}")
    if len(media) != ALLOWED_MEDIA_COUNT:
        errors.append(
            f"tracked media allowlist count mismatch: {len(media)} found, "
            f"expected {ALLOWED_MEDIA_COUNT} (launcher PNGs + OFL TTF fonts + "
            f"documentation images)"
        )

    # No media or game asset directories in the source asset tree.
    assets_dir = repo / "app" / "src" / "main" / "assets"
    if assets_dir.is_dir():
        for p in assets_dir.rglob("*"):
            if p.is_file() and p.suffix.lower() in MEDIA_EXT:
                errors.append(f"source-only assets dir contains media: {p.relative_to(repo)}")
        for d in ("operators", "weapons", "gear", "guides"):
            if (assets_dir / d).exists():
                errors.append(f"source-only assets dir contains media directory: assets/{d}")
    else:
        errors.append("app/src/main/assets is missing")

    if not (repo / "app" / "src" / "main" / "assets" / "youtube_player.html").is_file():
        errors.append("youtube_player.html must stay bundled in app/src/main/assets")

    # Sanitized tracked content.
    data_dir = repo / "content" / "data"
    aa = json.loads((data_dir / "academy_assets.json").read_text(encoding="utf-8"))
    if "not bundled" not in aa.get("policy", "").lower():
        errors.append("content/data/academy_assets.json policy is not sanitized")
    if len(aa.get("assets", [])) != 120:
        errors.append("content/data/academy_assets.json must have 120 records")
    for rec in aa.get("assets", []):
        if rec.get("status") != "not_bundled":
            errors.append(f"tracked academy_assets.json has non-public status for {rec.get('id')}")
            break
        if "not bundled" not in rec.get("license", "").lower():
            errors.append(f"tracked academy_assets.json license not sanitized for {rec.get('id')}")
            break
    if "bundled_local" in json.dumps(aa, ensure_ascii=False):
        errors.append("tracked academy_assets.json must not contain bundled_local")

    for name in ("academy.json", "academy_codex.json"):
        text = (data_dir / name).read_text(encoding="utf-8")
        if "bundled_local" in text:
            errors.append(f"tracked content/data/{name} must not contain bundled_local")
        data = json.loads(text)

        def walk(node):
            if isinstance(node, dict):
                for k, v in node.items():
                    if k == "assetStatus" and v != "not_bundled":
                        errors.append(f"tracked content/data/{name} has assetStatus {v!r}")
                    else:
                        walk(v)
            elif isinstance(node, list):
                for v in node:
                    walk(v)

        walk(data)

    mm = json.loads((data_dir / "media_manifest.json").read_text(encoding="utf-8"))
    if len(mm.get("assets", [])) != 61:
        errors.append("content/data/media_manifest.json must have 61 optional media entries")
    for a in mm.get("assets", []):
        if a.get("url") != "":
            errors.append(f"tracked media_manifest.json has non-empty URL for {a.get('assetId')}")
            break
    if "no game artwork" not in json.dumps(mm.get("config", {}), ensure_ascii=False).lower():
        errors.append("tracked media_manifest.json config is not sanitized")

    # .gitignore must protect private/release paths.
    gitignore = (repo / ".gitignore").read_text(encoding="utf-8") if (repo / ".gitignore").is_file() else ""
    for needle in ("/local.properties", "/keystore.properties", "/local-config/", "/release/", "/dist/", "*.jks"):
        if needle not in gitignore:
            errors.append(f".gitignore missing protective entry: {needle}")

    if errors:
        print("ERROR: public repository check failed:", file=sys.stderr)
        for e in errors[:80]:
            print(f"  - {e}", file=sys.stderr)
        if len(errors) > 80:
            print(f"  ... and {len(errors) - 80} more", file=sys.stderr)
        return 1

    print("Public repository check: OK")
    print(f"  tracked files: {len(tracked)}")
    print(f"  tracked media allowlist: {len(media)} files (15 launcher PNGs + 13 OFL fonts + 15 docs images)")
    print("  source app/src/main/assets: no game media")
    print("  tracked content/data: sanitized (not_bundled, empty optional media URLs)")
    print("  secrets/release outputs: ignored and untracked")
    return 0


if __name__ == "__main__":
    sys.exit(main())
