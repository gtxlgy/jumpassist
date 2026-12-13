# 原版源码（对照用）

这里的 `original/` 是最初那份 Java 实现（含 `src/main/java/local/jumpassist/*.java`），
**不参与编译**，只用来跑对照测试：

```bash
./verification/run_parity.sh            # 默认就用 reference/original
./verification/run_parity.sh <别的源码目录>
```

`Harness.java` 会和这四份 Java 一起编译，输出与 `cargo run --example parity` 逐项比对。
