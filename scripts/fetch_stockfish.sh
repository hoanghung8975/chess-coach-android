#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
SF_TAG="sf_19"
BASE_URL="https://github.com/official-stockfish/Stockfish/releases/download/${SF_TAG}"
CACHE_DIR="$ROOT_DIR/.stockfish-cache"
mkdir -p "$CACHE_DIR"

WANT_ANDROID_ARM64=0
WANT_ANDROID_ARMV7=0
WANT_LINUX_X64=0

if [ "$#" -eq 0 ]; then
  WANT_ANDROID_ARM64=1
fi

for arg in "$@"; do
  case "$arg" in
    --android-arm64) WANT_ANDROID_ARM64=1 ;;
    --android-armv7) WANT_ANDROID_ARMV7=1 ;;
    --linux-x64) WANT_LINUX_X64=1 ;;
    *)
      echo "Unknown option: $arg" >&2
      echo "Usage: $0 [--android-arm64] [--android-armv7] [--linux-x64]" >&2
      exit 1
      ;;
  esac
done

download_and_extract() {
  local archive="$1"
  local dest="$2"
  local tmp_dir
  if [ -x "$dest" ] && [ -s "$dest" ]; then
    echo "Stockfish binary already present: $dest"
    return 0
  fi
  echo "Downloading ${archive} (${SF_TAG})..."
  tmp_dir="$(mktemp -d)"
  trap 'rm -rf "$tmp_dir"' RETURN
  curl -fL --retry 3 --retry-delay 2 "${BASE_URL}/${archive}" -o "${tmp_dir}/${archive}"
  tar -xzf "${tmp_dir}/${archive}" -C "$tmp_dir"
  local bin
  bin="$(find "$tmp_dir" -type f -name 'stockfish*' ! -name '*.tar.gz' ! -name '*.md' ! -name '*.txt' | head -n 1)"
  if [ -z "$bin" ]; then
    echo "ERROR: Could not find extracted Stockfish binary in ${archive}" >&2
    exit 1
  fi
  mkdir -p "$(dirname "$dest")"
  cp "$bin" "$dest"
  chmod +x "$dest"
  echo "Installed Stockfish 19 binary to $dest ($(du -h "$dest" | cut -f1))"
}

if [ "$WANT_ANDROID_ARM64" -eq 1 ]; then
  download_and_extract "stockfish-android-arm64-universal.tar.gz" \
    "$ROOT_DIR/app/src/main/jniLibs/arm64-v8a/libstockfish.so"
fi

if [ "$WANT_ANDROID_ARMV7" -eq 1 ]; then
  download_and_extract "stockfish-android-armv7-neon.tar.gz" \
    "$ROOT_DIR/app/src/main/jniLibs/armeabi-v7a/libstockfish.so"
fi

if [ "$WANT_LINUX_X64" -eq 1 ]; then
  download_and_extract "stockfish-linux-x86-64-universal.tar.gz" \
    "$CACHE_DIR/stockfish-linux-x64"
fi
