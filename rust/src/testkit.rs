//! 合成画面生成器：不用真机截图也能验证识别链路，并和原 Java 版做逐像素对照。
//!
//! 所有栅格化都只用整数运算 + `round()`，保证 Java / Rust 两侧画出完全相同的画面。

use crate::bonus::Bonus;

/// 等距投影斜率 1/√3。
pub fn slope() -> f64 {
    1.0 / 3.0_f64.sqrt()
}

pub struct Canvas {
    pub width: i32,
    pub height: i32,
    pub pixels: Vec<u32>,
}

impl Canvas {
    /// 游戏背景：一层很淡的竖向渐变，亮度都在 144/150/128 之上。
    pub fn wallpaper(width: i32, height: i32) -> Canvas {
        let mut pixels = vec![0u32; (width * height) as usize];
        for y in 0..height {
            let r = 240 - y * 12 / height;
            let g = 242 - y * 12 / height;
            let b = 236 - y * 10 / height;
            let color = ((r as u32) << 16) | ((g as u32) << 8) | b as u32;
            for x in 0..width {
                pixels[(y * width + x) as usize] = color;
            }
        }
        Canvas { width, height, pixels }
    }

    pub fn set(&mut self, x: i32, y: i32, color: u32) {
        if x >= 0 && y >= 0 && x < self.width && y < self.height {
            self.pixels[(y * self.width + x) as usize] = color;
        }
    }

    pub fn get(&self, x: i32, y: i32) -> u32 {
        self.pixels[(y * self.width + x) as usize]
    }

    /// 台面顶面：中心 (cx, cy)、水平半径 radius 的菱形，上下边缘斜率 ±1/√3。
    pub fn rhombus(&mut self, cx: i32, cy: i32, radius: i32, color: u32) {
        let half_height = (slope() * radius as f64).round() as i32;
        for y in (cy - half_height)..=(cy + half_height) {
            let dy = (y - cy).abs() as f64;
            let half = radius as f64 - dy / slope();
            let x0 = round(cx as f64 - half);
            let x1 = round(cx as f64 + half);
            for x in x0..=x1 {
                self.set(x, y, color);
            }
        }
    }

    /// 圆形台面：世界坐标里的圆在等距投影下是上下压扁的椭圆（竖直半径 = 水平半径 / √3）。
    pub fn ellipse(&mut self, cx: i32, cy: i32, rx: f64, color: u32) {
        let ry = rx * slope();
        let limit_y = ry.ceil() as i32;
        let limit_x = rx.ceil() as i32;
        for y in (cy - limit_y)..=(cy + limit_y) {
            for x in (cx - limit_x)..=(cx + limit_x) {
                let dx = (x - cx) as f64 / rx;
                let dy = (y - cy) as f64 / ry;
                if dx * dx + dy * dy <= 1.0 {
                    self.set(x, y, color);
                }
            }
        }
    }

    /// 正圆：棋子头部是一个球，投影后仍是圆。
    pub fn disc(&mut self, cx: i32, cy: i32, radius: f64, color: u32) {
        let limit = radius.ceil() as i32;
        for y in (cy - limit)..=(cy + limit) {
            for x in (cx - limit)..=(cx + limit) {
                let dx = (x - cx) as f64;
                let dy = (y - cy) as f64;
                if dx * dx + dy * dy <= radius * radius {
                    self.set(x, y, color);
                }
            }
        }
    }

    /// 填充矩形（闭区间）。
    pub fn rect(&mut self, x0: i32, y0: i32, x1: i32, y1: i32, color: u32) {
        for y in y0..=y1 {
            for x in x0..=x1 {
                self.set(x, y, color);
            }
        }
    }

    /// 默认棋子：深蓝紫的球 + 一段稍窄的身体，中间刻意留 3 行空隙，
    /// 让头部成为一个独立的连通域（和游戏里的棋子一致）。
    pub fn pawn(&mut self, cx: i32, head_top: i32, color: u32) -> f64 {
        let head_center = head_top as f64 + 11.5;
        self.disc(cx, round(head_center), 11.5, color);
        let body_top = head_top + 26;
        let foot = head_top + 72;
        self.rect(cx - 12, body_top, cx + 12, foot, color);
        // 底座稍微外扩一点，落地时更好压在台面上。
        self.rect(cx - 14, foot - 3, cx + 14, foot, color);
        (head_top as f64 + 0.25) + (6.075 * (2.0f64 / 3.0).sqrt() + 0.945) * 12.266_666_666_666_666
    }

    /// 按某个加分台的模板坐标涂色，用来验证分类器。
    pub fn paint_bonus(&mut self, bonus: Bonus, cx: i32, cy: i32, radius: i32, scale: i32) {
        let unit = radius as f64 * scale as f64 / 10000.0;
        for &(dx, dy, color) in bonus.samples_for_test() {
            let px = cx + round(dx as f64 * unit);
            let py = cy + round(dy as f64 * unit);
            for oy in -1..=1 {
                for ox in -1..=1 {
                    self.set(px + ox, py + oy, color);
                }
            }
        }
    }
}

pub fn round(value: f64) -> i32 {
    if value >= 0.0 {
        (value + 0.5) as i32
    } else {
        -((-value + 0.5) as i32)
    }
}

/// 标准测试场景：棋子站在左边台面上，下一块台面在 30° 方向。
pub struct Scene {
    pub canvas: Canvas,
    pub pawn_x: i32,
    pub head_top: i32,
    pub goal_x: i32,
    pub goal_y: i32,
    pub goal_radius: i32,
    pub foot_y: f64,
}

pub const PAWN_COLOR: u32 = 0x3c4166;
pub const WARM_FACE: u32 = 0xd9d2c4;
pub const COOL_FACE: u32 = 0xcfc7b8;

pub fn standard_scene() -> Scene {
    standard_scene_with(PAWN_COLOR)
}

/// 同一个场景，但棋子换成任意颜色——用来验证「换皮肤也能识别」。
pub fn standard_scene_with(pawn_color: u32) -> Scene {
    let mut canvas = Canvas::wallpaper(414, 736);
    canvas.rhombus(207, 430, 120, WARM_FACE);
    let goal_x = 327;
    let goal_y = 322;
    canvas.rhombus(goal_x, goal_y, 60, COOL_FACE);
    let foot_y = canvas.pawn(207, 318, pawn_color);
    Scene {
        canvas,
        pawn_x: 207,
        head_top: 318,
        goal_x,
        goal_y,
        goal_radius: 60,
        foot_y,
    }
}

/// 更近、更小的一块圆形台面，棋子也放大一号（镜头拉近）。
pub fn zoomed_scene() -> Scene {
    let mut canvas = Canvas::wallpaper(414, 736);
    canvas.rhombus(150, 460, 130, WARM_FACE);
    let goal_x = 300;
    let goal_y = 316;
    canvas.ellipse(goal_x, goal_y, 52.0, COOL_FACE);
    let foot_y = canvas.pawn(150, 330, PAWN_COLOR);
    Scene {
        canvas,
        pawn_x: 150,
        head_top: 330,
        goal_x,
        goal_y,
        goal_radius: 52,
        foot_y,
    }
}
