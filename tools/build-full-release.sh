#!/usr/bin/env bash
# Build, verify and stage the complete signed Endfield Codex full APK.
#
# The public Git repository contains source/text only. All game images, original
# UI icon resources and content URLs are read from a private external asset
# store (outside the repository), validated first, and staged into build/:
#
#   ENDFIELD_ASSETS_DIR (or --assets-dir / -Pendfield.assetsDir)
#     assets/...                   647 required WebP images
#     res/drawable/...             63 original drawable XML icons
#     res/drawable-nodpi/...       25 original PNG icons
#     content/data-overlay.json    real source URLs + 61 optional media URLs
#
# Usage:
#   tools/build-full-release.sh [--assets-dir DIR] [--with-checks]
#
# Environment:
#   ENDFIELD_ASSETS_DIR       private asset store (default: ~/endfield-codex-assets)
#   ENDFIELD_KEYSTORE_FILE    release keystore path (or gitignored keystore.properties)
#   ENDFIELD_KEYSTORE_PASSWORD / ENDFIELD_KEY_ALIAS / ENDFIELD_KEY_PASSWORD
#   ENDFIELD_RUN_TESTS=1      also run :app:testDebugUnitTest :app:lintDebug
#
# Outputs:
#   dist/Endfield-Codex-Beta-0.1.0.apk
#   dist/Endfield-Codex-Beta-0.1.0.apk.sha256
#   app/build/outputs/apk/debug/app-debug.apk (verified full debug output)

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"

if [ -f "${HOME}/Tools/env/toolchain.sh" ]; then
    # shellcheck disable=SC1091
    . "${HOME}/Tools/env/toolchain.sh" >/dev/null 2>&1 || true
fi

ASSETS_DIR="${ENDFIELD_ASSETS_DIR:-}"
RUN_TESTS="${ENDFIELD_RUN_TESTS:-0}"
APK_VERSION_NAME="0.1.0-beta"
DIST_BASENAME="Endfield-Codex-Beta-0.1.0"
DIST_DIR="$REPO_ROOT/dist"
DIST_APK="$DIST_DIR/${DIST_BASENAME}.apk"
DIST_SHA="$DIST_DIR/${DIST_BASENAME}.apk.sha256"

while [ $# -gt 0 ]; do
    case "$1" in
        --assets-dir)
            if [ $# -lt 2 ]; then echo "ERROR: --assets-dir requires a path" >&2; exit 2; fi
            ASSETS_DIR="$2"
            shift 2
            ;;
        --assets-dir=*)
            ASSETS_DIR="${1#*=}"
            shift
            ;;
        --with-checks)
            RUN_TESTS=1
            shift
            ;;
        -h|--help)
            sed -n '^# ' "$0" | sed 's/^# \{0,1\}//'
            exit 0
            ;;
        *)
            echo "ERROR: unknown argument: $1 (try --help)" >&2
            exit 2
            ;;
    esac
done

if [ -z "$ASSETS_DIR" ]; then
    ASSETS_DIR="$HOME/endfield-codex-assets"
fi
if [ ! -d "$ASSETS_DIR" ]; then
    echo "ERROR: external asset store not found: $ASSETS_DIR" >&2
    echo "Set ENDFIELD_ASSETS_DIR or pass --assets-dir to a complete private asset store outside the repository." >&2
    exit 2
fi

for tool in python3 gradle; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "ERROR: required command not found: $tool" >&2
        exit 2
    fi
done

echo "==> Validating external asset store: $ASSETS_DIR"
python3 tools/verify_external_assets.py --repo "$REPO_ROOT" --assets-dir "$ASSETS_DIR"

GRADLE_TASKS=(:app:assembleDebug :app:assembleRelease)
if [ "$RUN_TESTS" = "1" ]; then
    GRADLE_TASKS+=(:app:testDebugUnitTest :app:lintDebug)
fi

echo "==> Building complete debug + signed release APKs (BUNDLED_ASSETS=true)"
gradle "${GRADLE_TASKS[@]}" \
    -Pendfield.assetsDir="$ASSETS_DIR" \
    --console=plain

DEBUG_APK="$REPO_ROOT/app/build/outputs/apk/debug/app-debug.apk"
RELEASE_APK="$REPO_ROOT/app/build/outputs/apk/release/app-release.apk"
if [ ! -f "$DEBUG_APK" ]; then
    echo "ERROR: debug APK missing after build: $DEBUG_APK" >&2
    exit 1
fi
if [ ! -f "$RELEASE_APK" ]; then
    echo "ERROR: release APK missing after build: $RELEASE_APK" >&2
    exit 1
fi

echo "==> Verifying debug APK contains every required image, icon and full-build data"
python3 tools/verify_apk.py --repo "$REPO_ROOT" --assets-dir "$ASSETS_DIR" \
    --apk "$DEBUG_APK" --mode debug

echo "==> Verifying signed release APK contains every required image, icon and full-build data"
python3 tools/verify_apk.py --repo "$REPO_ROOT" --assets-dir "$ASSETS_DIR" \
    --apk "$RELEASE_APK" --mode release

echo "==> Staging release APK + SHA-256 into dist/"
mkdir -p "$DIST_DIR"
cp -f "$RELEASE_APK" "$DIST_APK"
python3 - "$DIST_APK" "$DIST_SHA" <<'PY'
import hashlib
import os
import sys

apk_path, sha_path = sys.argv[1], sys.argv[2]
with open(apk_path, "rb") as fh:
    data = fh.read()
digest = hashlib.sha256(data).hexdigest()
basename = os.path.basename(apk_path)
with open(sha_path, "w", encoding="utf-8") as fh:
    fh.write(f"{digest}  {basename}\n")

print(f"Release APK: {apk_path}")
print(f"Size: {len(data)} bytes")
print(f"SHA-256: {digest}")
print(f"SHA-256 file: {sha_path}")
PY

echo "==> Done. Complete APK ready for GitHub Release publication:"
echo "    $DIST_APK"
echo "    $DIST_SHA"
