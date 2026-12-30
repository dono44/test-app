#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/xmrig-src"
BUILD="$ROOT/xmrig-build"

: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to the Android NDK}"
TOOLCHAIN="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake"
[[ -f "$TOOLCHAIN" ]] || {
  echo "Android NDK toolchain not found: $TOOLCHAIN" >&2
  exit 1
}

if [[ ! -d "$SRC/.git" ]]; then
  git clone --depth 1 --recurse-submodules https://github.com/xmrig/xmrig.git "$SRC"
fi

cmake -S "$SRC" -B "$BUILD" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$TOOLCHAIN" \
  -DANDROID_ABI=arm64-v8a \
  -DANDROID_PLATFORM=android-26 \
  -DCMAKE_BUILD_TYPE=Release \
  -DWITH_HWLOC=OFF -DWITH_OPENCL=OFF -DWITH_CUDA=OFF \
  -DWITH_TLS=OFF -DWITH_ASM=OFF

cmake --build "$BUILD" --config Release --parallel 2

BIN="$(find "$BUILD" -type f -name xmrig -perm -111 -print -quit)"
[[ -n "$BIN" ]] || {
  echo "XMRig binary not produced by the Android NDK build." >&2
  exit 1
}

DEST="$ROOT/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$DEST"
install -m 0755 "$BIN" "$DEST/libxmrig.so"
file "$DEST/libxmrig.so"
