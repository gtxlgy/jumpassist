#!/usr/bin/env bash
# 一条命令出 APK：Rust 交叉编译 → flutter build apk → 复制到 dist/
set -euo pipefail
cd "$(dirname "$0")/.."

arch="$(uname -m)"
if [[ "$arch" != "x86_64" && "$arch" != "amd64" ]]; then
  cat >&2 <<MSG
当前主机是 $arch，打不了 APK：
  · Flutter SDK 的 dart/gen_snapshot 只有 x86_64 版本；
  · Android NDK 的 clang 也只有 x86_64 版本。
请在 x86_64 电脑上跑这个脚本，或者把仓库推到 GitHub 用 .github/workflows/android.yml 出包。
MSG
  exit 1
fi

./scripts/build_rust_android.sh

flutter pub get
flutter build apk --release

mkdir -p dist
out="dist/JumpAssist-$(date +%Y%m%d).apk"
cp build/app/outputs/flutter-apk/app-release.apk "$out"
ls -lh "$out"
