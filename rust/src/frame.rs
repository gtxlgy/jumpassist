//! 像素与颜色工具。和原版 `BoardDetector` 里的静态方法逐行对应，
//! 颜色一律按 0xRRGGBB 处理（Alpha 通道忽略）。

#[inline]
pub fn red(pixel: u32) -> i32 {
    ((pixel >> 16) & 255) as i32
}

#[inline]
pub fn green(pixel: u32) -> i32 {
    ((pixel >> 8) & 255) as i32
}

#[inline]
pub fn blue(pixel: u32) -> i32 {
    (pixel & 255) as i32
}

/// 切比雪夫距离：三通道差值的最大值。原版用它判定「同一种颜色」。
#[inline]
pub fn color_distance(a: u32, b: u32) -> i32 {
    let dr = (red(a) - red(b)).abs();
    let dg = (green(a) - green(b)).abs();
    let db = (blue(a) - blue(b)).abs();
    dr.max(dg).max(db)
}

/// 一帧 ARGB 像素的只读视图。
#[derive(Clone, Copy)]
pub struct Frame<'a> {
    pub pixels: &'a [u32],
    pub width: i32,
    pub height: i32,
}

impl<'a> Frame<'a> {
    #[inline]
    pub fn at(&self, x: i32, y: i32) -> u32 {
        self.pixels[(y * self.width + x) as usize] & 0x00ff_ffff
    }

    #[inline]
    pub fn in_bounds(&self, x: i32, y: i32) -> bool {
        x >= 0 && y >= 0 && x < self.width && y < self.height
    }
}
