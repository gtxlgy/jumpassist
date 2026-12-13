//! 跳一跳助手的识别与蓄力核心。
//!
//! 这里是原 Java 实现的移植，行为逐行对齐（有 `tests/parity` 与合成帧测试守着），
//! 但换成了零依赖、可测试、可被 Flutter（dart:ffi）与 Android 服务复用的 Rust。

pub mod bonus;
pub mod contour;
pub mod detector;
pub mod ffi;
pub mod frame;
pub mod jni_bridge;
pub mod model;
pub mod testkit;

pub use bonus::Bonus;
pub use detector::{detect, Detection, FRAME_WIDTH};
pub use model::{JumpModel, MAX_MILLISECONDS};
