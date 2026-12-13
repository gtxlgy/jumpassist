# 跳一跳助手 · Flutter + Rust 重制版

[![android](https://github.com/gtxlgy/jumpassist/actions/workflows/android.yml/badge.svg)](https://github.com/gtxlgy/jumpassist/actions/workflows/android.yml)


微信「跳一跳」的屏幕识别助手：无障碍截图 → 识别棋子与下一块台面 → 算出长按毫秒 → 派发手势。
**功能与原版一致，界面与实现全部重写**：Flutter 做界面，Rust 做视觉与蓄力计算，Kotlin 只保留无障碍的「看」和「按」。

- 仓库：<https://github.com/gtxlgy/jumpassist>
- 包名：`com.gtxlgy.jumpassist`（v2.1.0）
- 设计规范（HyperOS 令牌、玻璃参数、组件映射）：[DESIGN.md](DESIGN.md)
- 视觉稿（手机浏览器直接打开）：[design/preview.html](design/preview.html)

---

## 验证状态

这些是**真的跑过**的，不是计划：

| 项目 | 命令 | 结果 |
| --- | --- | --- |
| Rust 单元 + 合成帧测试 | `cd rust && cargo test` | 10 项全过（识别、圆形台面、加分台、时长反查、边界、**换皮肤识别**） |
| 与原 Java 实现逐项对照 | `./verification/run_parity.sh`（原版已随包放在 `reference/original`） | 3 个场景输出**逐字节一致**（起点/落点/比例尺/分数指纹/加分台/距离/时长） |
| Dart ↔ Rust 端到端 | `dart run tool/ffi_check.dart /tmp/frame.bin` | 识别出 507 ms，与 Java 基准一致 |
| Dart 静态分析 | `dart analyze` | 0 error / 0 warning（仅 6 条 Flutter 3.50 对 `material.dart` 的弃用提示） |
| 折射着色器语法 | `glslangValidator -S frag` | 通过（GLSL ES 3.0，`FlutterFragCoord` 打桩） |

没跑过的：**没有真机或模拟器**。`flutter build apk`、无障碍授权、悬浮窗、手势派发都还没在设备上验证过，
这部分逻辑是照原版逐行移植的，但请当作「需要实机复测」的代码。

---

## 架构

```
┌──────────────────────────── Flutter（Dart）────────────────────────────┐
│ 首页 HomeScreen                     游戏内面板 OverlayScreen（独立引擎） │
│   · 状态/设置/校准曲线                · 状态、距离、长按、四个操作按钮   │
└───────────────▲────────────────────────────────────▲───────────────────┘
                │ MethodChannel com.gtxlgy.jumpassist/bridge│
┌───────────────┴──────────────┐      ┌───────────────┴───────────────────┐
│ MainActivity（Kotlin）        │      │ JumpService（Kotlin, 无障碍）      │
│  · 权限跳转、电池优化、设置读写 │      │  · 窗口判定（微信是否整屏在前台）  │
└───────────────────────────────┘      │  · takeScreenshot → 缩到 414 宽    │
                                       │  · dispatchGesture 长按            │
                                       │  · 悬浮窗（FlutterView）+ 标记 View │
                                       └───────────────┬───────────────────┘
                                                       │ 通道回传像素/时长
┌──────────────────────────────────────────────────────▼─────────────────┐
│ Rust（libjump_core.so，crate: jump_core）                                │
│  detector  · 棋子连通域 + 脚点 + 比例尺                                  │
│  contour   · 台面上轮廓拟合（方/圆模板）                                  │
│  bonus     · 五种加分台颜色模板分类                                       │
│  model     · 按压毫秒 ↔ 世界距离（复刻游戏 touchEndAnim / checkHit2Core）  │
└─────────────────────────────────────────────────────────────────────────┘
```

**玻璃为什么能「真折射」**：`ui.ImageFilter.shader`（Impeller 专有）会把模糊后的背景作为
采样源交给片元着色器，`shaders/liquid_glass.frag` 按圆角矩形距离场把采样点沿法线向内挤，
最外 `u_bend` 像素内逐渐加强，再叠 8.5% 边缘高光和轻微色散。非 Impeller 设备、
着色器编译失败或资源缺失时自动退回高斯模糊（`GlassShader.filter` 返回 null）。

**为什么悬浮面板要分两步启动**：服务可能只跑「无浮窗连跳」，这时引擎没有 FlutterView，
而 `runApp` 在没有 implicit view 时会直接抛 `StateError`。所以 `overlayMain` 只把控制器和通道跑起来，
等服务的悬浮窗把 FlutterView 挂好、发来 `panel.attach` 之后才 `runApp`；窗口本身创建一次，
之后靠 `alpha` 和 `FLAG_NOT_TOUCHABLE` 显隐，保证 `runApp` 只执行一次。

**为什么识别循环跑在 Dart 里**：状态机（重试 7 次、双帧判稳、落地等待、加分台 2.7 s）用 async/await 写
比 Kotlin 回调清楚得多；Kotlin 只暴露 `capture()` / `press()` 两个原子操作，两边职责不重叠。

**为什么面板是 Flutter、标记是原生 View**：全屏的标记层必须 `FLAG_NOT_TOUCHABLE`，
否则无障碍派发的长按会被它截胡，游戏收不到触摸；而面板只需要占屏幕底部一小块，
用 Flutter 渲染才能做出玻璃质感。

---

## 目录

```
lib/
  main.dart                 两个入口：首页 + overlayMain（服务拉起）
  app.dart                  深/浅色两套主题
  core/native_core.dart     dart:ffi 绑定（像素缓冲复用，避免每帧 1.2MB 抖动）
  core/overlay_bootstrap.dart 服务引擎的「无界面启动器」（先跑控制器，视图就绪后才 runApp）
  core/service_bridge.dart  MethodChannel 封装
  core/jump_controller.dart 识别→判稳→长按→等待 状态机
  core/settings.dart        设置（键名与原版 SharedPreferences 一致）
  ui/tokens.dart            HyperOS 设计令牌（唯一事实来源）
  ui/glass/                 LiquidGlass 组件族 + glass_shader.dart（Impeller 折射）
  screens/home_screen.dart  首页重绘
  screens/overlay_screen.dart 游戏内悬浮条
rust/src/                   detector / contour / bonus / model / ffi / testkit
android/                    Kotlin 无障碍服务 + 悬浮窗 + 清单
shaders/liquid_glass.frag   Impeller 折射着色器
design/preview.html         静态视觉稿（可直接在浏览器看）
.github/workflows/android.yml  CI 出包（推上去就有一个可下载的 APK）
scripts/preflight.sh        环境体检
scripts/build_apk.sh        一条命令出包
verification/               与原 Java 实现的对照工具
reference/original/         原版 Java 源码（不参与编译，只给对照测试用）
LICENSE                     允许二创，禁止商用
```

---

## 构建

### 0. 先体检

```bash
./scripts/preflight.sh           # 缺什么直接说：flutter / SDK / NDK / cargo-ndk / 主机架构
```

> **这台手机打不出 APK**：Flutter 的 `dart`/`gen_snapshot` 与 Android NDK 的 `clang`
> 都只提供 x86_64 宿主版本，arm64 手机上跑不起来。所以出包要么在 x86_64 电脑上，
> 要么用 `.github/workflows/android.yml`（推上去点一下就行，产物在 Actions artifacts 里）。

### 1. Rust 核心

```bash
cd rust
cargo test                       # 先确认算法没问题

# 桌面自测（可选）
cargo run --release --example dump_frame -- /tmp/frame.bin
```

生成 Android 用的 `.so`（需要 Android NDK）：

```bash
cargo install cargo-ndk          # 只需一次
export ANDROID_NDK_HOME=/path/to/ndk
./scripts/build_rust_android.sh  # 产物进 android/app/src/main/jniLibs/<abi>/
```

### 2. Flutter 应用

```bash
flutter pub get
# android/local.properties 里要有 flutter.sdk 和 sdk.dir
./scripts/build_apk.sh           # Rust 交叉编译 + flutter build apk，产物在 dist/
```

Rust 侧已按 Android 15 的 16KB 内存页要求加了 `-Wl,-z,max-page-size=16384`（`rust/.cargo/config.toml`）。

Gradle wrapper 已随工程提供（`android/gradlew` + `gradle/wrapper/`，Gradle 8.10.2，
与 AGP 8.7.3 匹配）。国内网络下不动 `services.gradle.org` 时，
把 `android/gradle/wrapper/gradle-wrapper.properties` 的 `distributionUrl`
换成 `https://mirrors.cloud.tencent.com/gradle/gradle-8.10.2-all.zip`。

### 3. 装到手机

APK 装好后按「三步开始」走：无障碍授权 → 进微信「跳一跳」单人局 → 悬浮条点「识别」看两点是否落在
棋子脚下和台面中心，再「跳一次」或「连跳」。

---

## 与原版的功能对照

| 功能 | 原版 | 现在 |
| --- | --- | --- |
| 无障碍授权跳转（带高亮参数） | ✅ | ✅ |
| 电池优化定位 | ✅ | ✅ |
| 帧率 30/60/90/120 | ✅ 下拉框 | ✅ 分段控件，并画实时曲线 |
| 长按补偿 −80…+80 ms | ✅ 滑杆 | ✅ 滑杆 + 数值胶囊 + 重置 |
| 游戏内悬浮条（识别/跳一次/连跳/停止） | ✅ 原生 View | ✅ Flutter 玻璃面板 |
| 起落点标记 | ✅ | ✅ 原生 View（配色跟随新设计） |
| 无浮窗连跳 | ✅ | ✅ |
| 切出微信暂停 | ✅ | ✅（服务推 `foreground` 事件） |
| 加分台多等 2.7 s | ✅ | ✅ |
| 双帧判稳 / 7 次重试 / 分数指纹 | ✅ | ✅（同一套常量与判据） |
| 截图只在本机内存、无联网权限 | ✅ | ✅ |
| 意见反馈 / 博客 / 赞赏 | ✅ | ✅（赞赏图未随源码提供，放 `assets/appreciation.png` 即显示） |

算法参数（414 宽归一化、检测带 24%–79%、判稳容差 3.5px、重试 400ms、等待 1100/2700ms、
按压点 x=50% y≤75%）全部沿用原版，没有「顺手调一下」。

---

## 已知限制

1. **换皮肤靠轮廓兜底**：默认皮肤走原版的颜色快速路径；其它颜色会自动切到「圆形头顶 + 站得住」
   的轮廓识别。前提是棋子和背景有对比度（纯白棋子在浅色背景上仍可能失败）。
2. **依赖系统截图**：被 `FLAG_SECURE` 保护的画面截不到；部分国产 ROM 会限制无障碍截图频率，
   出错时会按 400ms 重试。
3. **玻璃是 Flutter 复刻**：没有实现 kyant 版的真实边缘折射，见 DESIGN.md 第 3 节。
4. **未实机验证**：见开头「验证状态」。
