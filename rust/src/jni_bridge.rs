//! JNI 胶水：给 Kotlin 的 `RustCore` 提供调用入口。
//!
//! 只做参数转换，业务逻辑都在 `detector` / `model` 里，所以这部分代码越薄越好。

use jni::objects::{JClass, JIntArray};
use jni::sys::{jdoubleArray, jint};
use jni::JNIEnv;

use crate::bonus::Bonus;
use crate::detector;
use crate::model::{self, JumpModel};

const PLAN_SLOTS: usize = 10;

/// `RustCore.nativePlan(pixels, width, height, fps, offset): DoubleArray?`
///
/// 返回 10 个双精度数：
/// `[ok, startX, startY, goalX, goalY, distance, durationMs, bonus, signature, scale]`
#[no_mangle]
pub extern "system" fn Java_com_gtxlgy_jumpassist_RustCore_nativePlan(
    env: JNIEnv,
    _class: JClass,
    pixels: JIntArray,
    width: jint,
    height: jint,
    fps: jint,
    offset: jint,
) -> jdoubleArray {
    if width <= 0 || height <= 0 {
        return std::ptr::null_mut();
    }
    let mut argb = vec![0i32; (width * height) as usize];
    if env.get_int_array_region(&pixels, 0, &mut argb).is_err() {
        return std::ptr::null_mut();
    }
    let frame: Vec<u32> = argb.iter().map(|value| *value as u32 & 0x00FF_FFFF).collect();

    let Some(detection) = detector::detect(&frame, width, height) else {
        return std::ptr::null_mut();
    };
    let distance = detection.distance();
    let duration = JumpModel::new(fps).duration(distance, offset);
    let values = [
        1.0,
        detection.start_x,
        detection.start_y,
        detection.goal_x,
        detection.goal_y,
        distance,
        duration as f64,
        detection.bonus.map(Bonus::code).unwrap_or(0) as f64,
        detection.score_signature as f64,
        detection.scale,
    ];

    let array = match env.new_double_array(PLAN_SLOTS as i32) {
        Ok(array) => array,
        Err(_) => return std::ptr::null_mut(),
    };
    if env.set_double_array_region(&array, 0, &values).is_err() {
        return std::ptr::null_mut();
    }
    array.into_raw()
}

/// `RustCore.nativeDistance(ms, fps)` —— 校准曲线用。
#[no_mangle]
pub extern "system" fn Java_com_gtxlgy_jumpassist_RustCore_nativeDistance(
    _env: JNIEnv,
    _class: JClass,
    milliseconds: jint,
    fps: jint,
) -> f64 {
    model::distance_at(milliseconds.max(0), fps.max(1))
}

/// `RustCore.nativeDuration(distance, fps, offset)` —— -1 表示超出范围。
#[no_mangle]
pub extern "system" fn Java_com_gtxlgy_jumpassist_RustCore_nativeDuration(
    _env: JNIEnv,
    _class: JClass,
    distance: f64,
    fps: jint,
    offset: jint,
) -> jint {
    JumpModel::new(fps).duration(distance, offset)
}

