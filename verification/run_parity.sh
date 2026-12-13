#!/usr/bin/env bash
# 用原版 Java 实现跑同一批合成画面，和 Rust 移植版逐项比对。
#   ./verification/run_parity.sh <原版源码目录>
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
original="${1:-$root/reference/original}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

mkdir -p "$work/local/jumpassist"
for f in BoardDetector PlatformContour JumpModel BonusPlatform; do
  cp "$original/src/main/java/local/jumpassist/$f.java" "$work/local/jumpassist/"
done
cp "$root/verification/java/local/jumpassist/Harness.java" "$work/local/jumpassist/"

python3 - "$work/local/jumpassist/BonusPlatform.java" <<'PY'
import sys
path = sys.argv[1]
text = open(path).read()
needle = "    static BonusPlatform match("
if "int[] samples()" not in text:
    text = text.replace(needle, "    int[] samples() { return samples; }\n\n" + needle)
open(path, "w").write(text)
PY

javac -encoding UTF-8 -d "$work/out" "$work"/local/jumpassist/*.java
java -cp "$work/out" local.jumpassist.Harness > "$work/java.txt"
(cd "$root/rust" && cargo run --offline -q --release --example parity) > "$work/rust.txt"

echo "--- Java ---"; cat "$work/java.txt"
echo "--- Rust ---"; cat "$work/rust.txt"
if diff -u "$work/java.txt" "$work/rust.txt"; then
  echo "PASS: Rust 移植与原 Java 实现逐项一致"
else
  echo "FAIL: 输出不一致" >&2
  exit 1
fi
