#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BUILDER_DIR="$ROOT/.build-tools/xmrig-for-android"
BUILDER_COMMIT="9e227e960863057b230b9d6c5c517e4d4b934fba"
NDK="${ANDROID_NDK_HOME:-${ANDROID_HOME:-}/ndk/27.1.12297006}"

if [[ ! -d "$NDK" ]]; then
  echo "Android NDK not found: $NDK" >&2
  exit 1
fi

export ANDROID_HOME="${ANDROID_HOME:-$(dirname "$(dirname "$NDK")")}"
export ANDROID_NDK_HOME="$NDK"
export ANDROID_NDK_ROOT="$NDK"
export ABIS="arm64-v8a"
export ANDROID_API="29"
export JOBS="${JOBS:-2}"

if [[ ! -d "$BUILDER_DIR/.git" ]]; then
  mkdir -p "$(dirname "$BUILDER_DIR")"
  git clone https://github.com/XMRig-for-Android/xmrig-for-android.git "$BUILDER_DIR"
fi

git -C "$BUILDER_DIR" fetch --depth 1 origin "$BUILDER_COMMIT"
git -C "$BUILDER_DIR" checkout --detach "$BUILDER_COMMIT"

# The upstream helper always passes its optional donation-strategy patch.
# Remove that argument rather than applying a patch that redirects donation traffic.
UPSTREAM_BUILD="$BUILDER_DIR/xmrig/lib-builder/build.sh"
python3 - "$UPSTREAM_BUILD" <<'PY'
from pathlib import Path
import sys

path = Path(sys.argv[1])
text = path.read_text(encoding="utf-8")
old = 'build_xmrig_variant xmrig https://github.com/xmrig/xmrig.git "$XMRIG_VERSION" "$BASE_DIR/xmrig.patch"'
new = 'build_xmrig_variant xmrig https://github.com/xmrig/xmrig.git "$XMRIG_VERSION"'
if old not in text:
    raise SystemExit("Expected upstream XMRig build invocation not found; refusing an unverified edit.")
path.write_text(text.replace(old, new, 1), encoding="utf-8")
PY

make -C "$BUILDER_DIR/xmrig/lib-builder" xmrig

BUILT="$BUILDER_DIR/xmrig/lib-builder/build/src/xmrig/build/arm64-v8a/xmrig"
if [[ ! -f "$BUILT" ]]; then
  echo "XMRig binary not found at expected path: $BUILT" >&2
  find "$BUILDER_DIR/xmrig/lib-builder/build" -type f -name xmrig -print || true
  exit 1
fi

DEST="$ROOT/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$DEST"
install -m 0755 "$BUILT" "$DEST/libxmrig.so"

CXX_RUNTIME="$NDK/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so"
if [[ -f "$CXX_RUNTIME" ]]; then
  install -m 0644 "$CXX_RUNTIME" "$DEST/libc++_shared.so"
fi

echo "=== Binary verification ==="
file "$DEST/libxmrig.so"
readelf -h "$DEST/libxmrig.so" | grep -E 'Class:|Machine:'
readelf -d "$DEST/libxmrig.so" | grep NEEDED || true
