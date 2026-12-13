#!/usr/bin/env bash
# 一条命令跑完全部可离线验证：Rust 测试、与原 Java 实现对照、Dart↔Rust 端到端、静态分析。
set -euo pipefail
cd "$(dirname "$0")/.."

echo "== 1/4 Rust 单元与合成帧测试 =="
(cd rust && cargo test --offline)

echo "== 2/4 导出合成帧 =="
(cd rust && cargo run --offline -q --release --example dump_frame -- /tmp/frame.bin)

echo "== 3/4 Dart FFI 端到端 =="
"${DART:-dart}" run tool/ffi_check.dart /tmp/frame.bin

echo "== 4/4 Dart 静态分析 =="
"${DART:-dart}" analyze

echo "全部通过。"
