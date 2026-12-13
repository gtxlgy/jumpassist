#!/usr/bin/env bash
# 离线能跑的全部验证：Rust 测试 + 与原 Java 实现对照。
set -euo pipefail
cd "$(dirname "$0")/.."

echo "== 1/2 Rust 单元与合成帧测试 =="
(cd rust && cargo test)

echo "== 2/2 与原 Java 实现逐项对照 =="
./verification/run_parity.sh

echo "全部通过。"
