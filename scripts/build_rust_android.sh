#!/usr/bin/env bash
# 交叉编译 Rust 核心并放进 jniLibs。
#   cargo install cargo-ndk        (只需一次)
#   export ANDROID_NDK_HOME=/path/to/ndk
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
out="$root/android/app/src/main/jniLibs"

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "缺少 cargo-ndk：cargo install cargo-ndk" >&2
  exit 1
fi

cd "$root/rust"
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o "$out" build --release
find "$out" -name 'libjump_core.so' -exec ls -lh {} \;
