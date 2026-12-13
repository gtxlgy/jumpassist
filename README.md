# 跳一跳助手 · 原生 Kotlin + Rust

[![android](https://github.com/gtxlgy/jumpassist/actions/workflows/android.yml/badge.svg)](https://github.com/gtxlgy/jumpassist/actions/workflows/android.yml)

微信「跳一跳」的屏幕识别助手：无障碍截图 → Rust 识别棋子与下一块台面 → 算出长按毫秒 → 派发手势。

**2.2.0 起不再使用 Flutter**；**2.3.0 起玻璃直接用 [kyant 的 backdrop 原库](https://github.com/Kyant0/AndroidLiquidGlass)**
（`io.github.kyant0:backdrop:2.0.2`，Apache-2.0），界面用 Jetpack Compose 写。

- 仓库：<https://github.com/gtxlgy/jumpassist>
- 包名：`com.gtxlgy.jumpassist`
- 设计规范：[DESIGN.md](DESIGN.md)　视觉稿：[design/preview.html](design/preview.html)

---

## 为什么去掉 Flutter

上一版把悬浮条做成无障碍服务里的 `FlutterEngine` + `FlutterView`，实机暴露三个问题：

1. 服务里没有 Activity，`runApp` 需要先等视图挂好，时序很脆；
2. 引擎本身要 30 MB 内存、首帧有可见延迟；
3. 悬浮窗里再嵌一个渲染引擎，和系统手势、无障碍派发的长按容易打架。

现在悬浮条是一个普通 `View`：窗口 `addView` 立刻可见，触摸区域按 View 计算，
玻璃用 `Canvas` 绘制（`GlassFrame`），背后是**真实游戏截图**裁切出来的模糊层。

---

## 架构

```
┌───────────────────────────── 同一个进程 ─────────────────────────────┐
│ MainActivity ── HomeScreen（Compose + drawBackdrop 玻璃卡片）         │
│                                                                     │
│ JumpService（无障碍）                                                │
│   · 窗口判定（微信是否整屏在前台）                                    │
│   · takeScreenshot → 缩到 414 宽 → CapturedFrame                     │
│   · dispatchGesture 长按                                            │
│   · PanelScreen（Compose，玻璃背面是真实游戏截图）+ MarkersView        │
│                                                                     │
│ AssistRuntime（状态机）                                              │
│   截图 → Rust 识别 → 双帧判稳 → 长按 → 等落地（1.1s / 加分台 2.7s）    │
└───────────────────────────┬─────────────────────────────────────────┘
                            │ JNI（RustCore.nativePlan）
┌───────────────────────────▼─────────────────────────────────────────┐
│ Rust  libjump_core.so                                               │
│   detector · 棋子连通域 + 脚点 + 比例尺                              │
│   contour  · 台面上轮廓拟合（方/圆模板）                              │
│   bonus    · 五种加分台颜色模板分类                                   │
│   model    · 按压毫秒 ↔ 世界距离（复刻游戏 touchEndAnim/checkHit2Core）│
└─────────────────────────────────────────────────────────────────────┘
```

---

## 验证状态

| 项目 | 命令 | 结果 |
| --- | --- | --- |
| Rust 单元 + 合成帧测试 | `cd rust && cargo test` | 10 项全过（识别、圆台、加分台、时长反查、换皮肤） |
| 与原 Java 实现逐项对照 | `./verification/run_parity.sh` | 3 个场景输出**逐字节一致** |
| 原生构建 | GitHub Actions | ✅ 产出 APK（Compose 后约 21 MB） |
| 实机运行 | —— | ❌ 还没有在真机上跑过这套原生界面 |

---

## 目录

```
app/src/main/kotlin/com/gtxlgy/jumpassist/
  MainActivity.kt     首页入口、权限跳转、链接跳转
  HomeScreen.kt       首页（Compose + kyant 玻璃）
  PanelScreen.kt      游戏内悬浮条（Compose）
  PanelState.kt       悬浮条状态桥
  ComposeOverlay.kt   服务里的 ComposeView 宿主
  MarkersView.kt      起落点标记（整屏、不可触摸）
  JumpService.kt      无障碍服务：截图、手势、窗口、悬浮窗
  AssistRuntime.kt    识别状态机
  RustCore.kt         JNI 绑定（nativePlan / nativeDistance / nativeDuration）
  Settings.kt         设置（键名与原版一致）
  Theme.kt            设计令牌
rust/src/             detector / contour / bonus / model / ffi / jni_bridge / testkit
reference/original/   原版 Java 源码（只给对照测试用，不参与编译）
verification/         与原 Java 实现的对照脚本
design/preview.html   静态视觉稿
```

---

## 设计规范

- **组件与配色**：全部来自 [miuix](https://github.com/compose-miuix-ui/miuix)（`top.yukonga.miuix.kmp:miuix-ui`），
  页面骨架用 `TopAppBar` / `Card` / `BasicComponent` / `SmallTitle` / `TabRow` / `Switch` / `Slider` / `TextButton`，
  颜色一律取 `MiuixTheme.colorScheme`，字阶取默认 `Text`。
- **金标联盟（移动智能终端生态联盟）UX 项**：沉浸式状态栏、跟随系统的深/浅色、字号随系统缩放、
  返回手势（`enableOnBackInvokedCallback`）、`resizeableActivity` 分屏/折叠屏、自适应图标、最小权限（无任何权限）。
- 应用内只有一处自绘：蓄力曲线（库里没有等价组件）。

## 签名

`app/jumpassist.jks` 是固定在仓库里的自签名密钥（store/key 密码均为 `jumpassist`），
CI 用它给 release 包签名，所以**每次构建签名一致，可以直接覆盖安装**。
这是个人项目图省事的做法；要上架请换成自己的私钥，并把密码放进 CI secrets。

## 构建

```bash
# 1. Rust 交叉编译进 jniLibs（需要 Android NDK + cargo-ndk）
cargo install cargo-ndk
export ANDROID_NDK_HOME=/path/to/ndk
./scripts/build_rust_android.sh

# 2. 打 APK
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

或者把仓库推到 GitHub，`.github/workflows/android.yml` 会自动出包（不需要装 Flutter）。
`./scripts/preflight.sh` 可以检查本机环境缺什么。

---

## 与原版的功能对照

| 功能 | 原版 | 现在 |
| --- | --- | --- |
| 无障碍授权 / 电池优化跳转 | ✅ | ✅ |
| 帧率 30/60/90/120 | ✅ | ✅ 分段控件 + 实时曲线 |
| 长按补偿 −80…+80 ms | ✅ | ✅ 滑杆 + 数值胶囊 + 重置 |
| 悬浮条（识别/跳一次/连跳/停止） | ✅ 原生 View | ✅ 原生玻璃面板 |
| 起落点标记 | ✅ | ✅（配色跟随新设计） |
| 无浮窗连跳 | ✅ | ✅ |
| 切出微信暂停 | ✅ | ✅ |
| 加分台多等 2.7 s | ✅ | ✅ |
| 双帧判稳 / 7 次重试 / 分数指纹 | ✅ | ✅ 同一套常量 |
| 换皮肤识别 | ❌ 只认默认皮肤 | ✅ 轮廓兜底 |

算法参数（414 宽归一化、检测带 24%–79%、判稳 3.5px、重试 400ms、等待 1100/2700ms、
按压点 x=50% y≤75%）全部沿用原版。

---

## 已知限制

1. **玻璃是真库、但背景是"补"的**：首页的玻璃背景由 `layerBackdrop` 记录，真实折射；
   悬浮条在无障碍窗口里拿不到系统级模糊，所以把每帧截图裁切后塞进 `rememberCanvasBackdrop` 交给库处理——
   折射/模糊是库算的，但背景分辨率受截图限制（414 宽）。
2. **默认皮肤优先**：颜色路径命中就用原版算法，其它颜色走轮廓兜底；纯色棋子贴着浅色背景仍可能识别失败。
3. **截图依赖系统**：`FLAG_SECURE` 画面截不到，部分 ROM 有频率限制。
4. **构建要求**：依赖的 backdrop 2.0.2 按 **compileSdk 37.2** 编译，Compose 1.13 要求 37.1，
   所以工程用 `compileSdk = 37 + compileSdkMinor = 2`，需要 AGP 9 + Gradle 9.5（CI 里已配好）。
4. **原生界面未经实机验证**：这一版是照着上一版设计稿重写的，装机后可能需要微调间距。
