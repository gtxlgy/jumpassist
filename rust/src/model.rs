//! 蓄力模型：原版 `JumpModel.java` 的移植。
//!
//! 游戏包里的 `touchEndAnim` / `checkHit2Core` 决定了「按住多少毫秒 = 跳多远」。
//! 这里把这段物理在整数毫秒上求值成一张表，再用最近邻反查长按时长，
//! 因此识别出的是屏幕距离，输出的是系统能直接派发的按压毫秒数。

/// 一屏宽度对应的世界单位（游戏原始设计稿 736 宽 = 60 世界单位）。
pub const SCREEN_WORLD_WIDTH: f64 = 60.0 * 414.0 / 736.0;

/// 等距投影下台面边缘的斜率：1/√3。
#[inline]
pub fn floor_slope() -> f64 {
    1.0 / 3.0_f64.sqrt()
}

/// 小于这个距离（世界单位）时判定为「贴脸」，不再尝试跳跃。
pub const MIN_DISTANCE: f64 = 4.0;

/// 建模的最大按压时长（毫秒）。
pub const MAX_MILLISECONDS: usize = 3000;

/// 复刻 Java `new BigDecimal(v).setScale(2, HALF_UP)`：按二进制真值四舍五入到两位。
#[inline]
pub fn round2(value: f64) -> f64 {
    (value * 100.0).round() / 100.0
}

/// 按压 `milliseconds` 毫秒、回弹动画已走过 `compression_frames` 帧时的水平位移（世界单位）。
pub fn distance(milliseconds: i32, compression_frames: i32) -> f64 {
    let t = milliseconds as f64 / 1000.0;
    let horizontal = round2((70.0 * t).min(150.0));
    let vertical = round2((135.0 + 15.0 * t).min(180.0));
    let start_y = round2(2.75 - compression_frames as f64 * 0.033875);
    let height_difference = 2.75 - start_y;
    let early_time =
        round2((-vertical + (vertical * vertical - 1440.0 * height_difference).sqrt()) / -720.0);
    horizontal * round2(vertical / 720.0 * 2.0 - early_time)
}

/// 屏幕位移 → 世界距离。`dy` 需要先按等距投影 (1/√3) 还原。
pub fn world_distance(dx: f64, dy: f64, canvas_width: f64) -> f64 {
    dx.hypot(dy / floor_slope()) * SCREEN_WORLD_WIDTH / canvas_width
}

/// 预先算好的「毫秒 → 距离」表，外加一个按最近邻反查的方法。
pub struct JumpModel {
    table: Vec<f64>,
}

impl JumpModel {
    pub fn new(frames_per_second: i32) -> Self {
        let fps = frames_per_second.max(1);
        let mut table = Vec::with_capacity(MAX_MILLISECONDS + 1);
        for ms in 0..=MAX_MILLISECONDS {
            let compression_frames = (ms as i32 * fps / 1000).min(99);
            table.push(distance(ms as i32, compression_frames));
        }
        Self { table }
    }

    pub fn table(&self) -> &[f64] {
        &self.table
    }

    /// 反查长按时长；距离超出可跳范围时返回 -1。
    ///
    /// 与 Java 版一致：从 100 ms 起找误差最小的下标，同样误差取更小的下标，
    /// 最后叠加用户补偿并夹在 85–3200 ms。
    pub fn duration(&self, world_distance: f64, offset_ms: i32) -> i32 {
        let max = *self.table.last().unwrap();
        if !world_distance.is_finite() || world_distance < MIN_DISTANCE || world_distance > max {
            return -1;
        }
        let mut best = 100usize;
        let mut best_error = f64::INFINITY;
        for ms in 100..self.table.len() {
            let error = (self.table[ms] - world_distance).abs();
            if error < best_error {
                best_error = error;
                best = ms;
            }
        }
        (best as i32 + offset_ms).clamp(85, 3200)
    }
}

/// 供测试与自检用的单点求值（不建表）。
pub fn distance_at(milliseconds: i32, frames_per_second: i32) -> f64 {
    let compression_frames = (milliseconds * frames_per_second / 1000).min(99);
    distance(milliseconds, compression_frames)
}

/// 屏幕像素与世界单位的换算：414 宽画面里 1 世界单位 = 12.27 px。
pub fn pixels_per_world_unit(canvas_width: f64) -> f64 {
    canvas_width / SCREEN_WORLD_WIDTH
}
