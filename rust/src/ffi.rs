//! C ABI：给 Dart(`dart:ffi`) 和 Kotlin(JNI 侧的 `System.loadLibrary`) 共用。
//!
//! 所有返回都用 `ja_plan` 写进一块 10 个 f64 的数组，避免 Dart 端维护结构体布局：
//! `[ok, startX, startY, goalX, goalY, distance, durationMs, bonus, signature, scale]`

use std::os::raw::c_char;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::slice;

use crate::bonus::Bonus;
use crate::detector;
use crate::model::{self, JumpModel};

pub const PLAN_LEN: usize = 10;

/// Dart 侧调用一次识别需要的输出槽位数量。
#[no_mangle]
pub extern "C" fn ja_plan_len() -> usize {
    PLAN_LEN
}

/// 分配一块 `len` 个 u32 的缓冲区（像素位图），用完必须 `ja_free`。
#[no_mangle]
pub unsafe extern "C" fn ja_alloc(len: usize) -> *mut u32 {
    let mut buffer = vec![0u32; len];
    let pointer = buffer.as_mut_ptr();
    std::mem::forget(buffer);
    pointer
}

/// 分配一块 `len` 个 f64 的输出区（8 字节对齐，供 Dart 的 `Pointer<Double>` 使用）。
#[no_mangle]
pub unsafe extern "C" fn ja_alloc_f64(len: usize) -> *mut f64 {
    let mut buffer = vec![0f64; len];
    let pointer = buffer.as_mut_ptr();
    std::mem::forget(buffer);
    pointer
}

/// 释放 `ja_alloc_f64` 申请的缓冲区。
#[no_mangle]
pub unsafe extern "C" fn ja_free_f64(pointer: *mut f64, len: usize) {
    if pointer.is_null() || len == 0 {
        return;
    }
    drop(Vec::from_raw_parts(pointer, len, len));
}

/// 释放 `ja_alloc` 申请的缓冲区。
#[no_mangle]
pub unsafe extern "C" fn ja_free(pointer: *mut u32, len: usize) {
    if pointer.is_null() || len == 0 {
        return;
    }
    drop(Vec::from_raw_parts(pointer, len, len));
}

/// 识别一帧并算出本次该按多久。返回 1 表示识别成功，0 表示这一帧不可用。
#[no_mangle]
pub unsafe extern "C" fn ja_plan(
    pixels: *const u32,
    width: i32,
    height: i32,
    frames_per_second: i32,
    offset_ms: i32,
    out: *mut f64,
) -> i32 {
    let plan = if pixels.is_null() || out.is_null() || width <= 0 || height <= 0 {
        None
    } else {
        let frame = slice::from_raw_parts(pixels, (width as usize) * (height as usize));
        catch_unwind(AssertUnwindSafe(|| {
            compute(frame, width, height, frames_per_second, offset_ms)
        }))
        .ok()
        .flatten()
    };
    let slots = slice::from_raw_parts_mut(out, PLAN_LEN);
    match plan {
        Some(values) => {
            slots.copy_from_slice(&values);
            1
        }
        None => {
            slots.fill(0.0);
            0
        }
    }
}

fn compute(
    pixels: &[u32],
    width: i32,
    height: i32,
    frames_per_second: i32,
    offset_ms: i32,
) -> Option<[f64; PLAN_LEN]> {
    let detection = detector::detect(pixels, width, height)?;
    let distance = detection.distance();
    let duration = JumpModel::new(frames_per_second).duration(distance, offset_ms);
    Some([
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
    ])
}

/// 给定世界距离反查长按时长；-1 表示超出可跳范围。
#[no_mangle]
pub extern "C" fn ja_duration(world_distance: f64, frames_per_second: i32, offset_ms: i32) -> i32 {
    JumpModel::new(frames_per_second).duration(world_distance, offset_ms)
}

/// 给定按压毫秒对应的世界距离（校准曲线用）。
#[no_mangle]
pub extern "C" fn ja_distance(milliseconds: i32, frames_per_second: i32) -> f64 {
    model::distance_at(milliseconds.max(0), frames_per_second.max(1))
}

/// 1 世界单位在当前画面宽度下等于多少像素。
#[no_mangle]
pub extern "C" fn ja_pixels_per_unit(canvas_width: f64) -> f64 {
    model::pixels_per_world_unit(canvas_width)
}

#[no_mangle]
pub extern "C" fn ja_version() -> *const c_char {
    b"jump_core 2.0.0\0".as_ptr() as *const c_char
}
