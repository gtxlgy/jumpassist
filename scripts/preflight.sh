#!/usr/bin/env bash
# 检查打 APK 所需的环境，缺什么就直说，不猜。
set -uo pipefail
missing=0

say()  { printf '%-28s %s\n' "$1" "$2"; }
fail() { printf '%-28s %s\n' "$1" "$2"; missing=$((missing + 1)); }

arch="$(uname -m)"
case "$arch" in
  x86_64|amd64) say "主机架构" "$arch ✓" ;;
  *) fail "主机架构" "$arch ✗ —— Flutter SDK 与 Android NDK 只提供 x86_64 宿主工具" ;;
esac

if command -v flutter >/dev/null 2>&1; then
  say "flutter" "$(flutter --version 2>/dev/null | head -1)"
else
  fail "flutter" "未安装（需要 3.22+）"
fi

if command -v java >/dev/null 2>&1; then
  say "java" "$(java -version 2>&1 | head -1)"
else
  fail "java" "未安装（Gradle 需要 JDK 17+）"
fi

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -n "$sdk" && -d "$sdk" ]]; then
  say "Android SDK" "$sdk"
  [[ -d "$sdk/platforms/android-34" || -d "$sdk/platforms/android-35" ]] \
    && say "  platform 34/35" "✓" \
    || fail "  platform 34/35" "缺：sdkmanager 'platforms;android-35'"
  compgen -G "$sdk/build-tools/*" >/dev/null \
    && say "  build-tools" "✓" \
    || fail "  build-tools" "缺：sdkmanager 'build-tools;35.0.0'"
else
  fail "Android SDK" "未设置 ANDROID_HOME"
fi

ndk="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -n "$ndk" && -d "$ndk" ]]; then
  say "Android NDK" "$ndk"
else
  fail "Android NDK" "未设置 ANDROID_NDK_HOME（Rust 交叉编译要用）"
fi

command -v cargo >/dev/null 2>&1 && say "cargo" "$(cargo --version)" || fail "cargo" "未安装"
command -v cargo-ndk >/dev/null 2>&1 && say "cargo-ndk" "✓" || fail "cargo-ndk" "缺：cargo install cargo-ndk"

echo
if [[ $missing -eq 0 ]]; then
  echo "环境齐了：./scripts/build_apk.sh 可以直接出包。"
else
  echo "还缺 $missing 项。在 x86_64 电脑上装好后再跑；或者直接推 GitHub 用 .github/workflows/android.yml 出包。"
  exit 1
fi
