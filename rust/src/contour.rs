//! 台面轮廓拟合：原版 `PlatformContour.java` 的移植。
//!
//! 思路：先把「上方是背景、下方是前景」的像素标成上轮廓，再假设下一块台面
//! 是边长已知的菱形（方形块）或圆（圆形块），沿等距投影的两条上边缘取样打分。
//! 得分最高、且离棋子脚点足够远、且不在棋子自己的台面上的那一个就是目标。

use crate::frame::color_distance;
use crate::model::floor_slope;

const AXIS_TOLERANCE: i32 = 24;
const MIN_RADIUS: i32 = 22;
const MAX_RADIUS: i32 = 103;
const EDGE_TOLERANCE: i32 = 3;
const SAMPLES_PER_SIDE: usize = 8;

/// 台面形状模板。`height` 是半径为 `radius` 时菱形顶点到中心的垂直距离。
#[derive(Clone, Copy)]
pub struct Shape {
    pub radius: i32,
    pub round: bool,
    pub height: i32,
    offset: [i32; SAMPLES_PER_SIDE],
    rise: [i32; SAMPLES_PER_SIDE],
}

impl Shape {
    pub fn new(radius: i32, round: bool) -> Self {
        let slope = floor_slope();
        let height = (slope * radius as f64).round() as i32;
        let mut offset = [0i32; SAMPLES_PER_SIDE];
        let mut rise = [0i32; SAMPLES_PER_SIDE];
        for sample in 0..SAMPLES_PER_SIDE {
            let horizontal = (radius as f64 * (0.10 + sample as f64 * 0.115)).round() as i32;
            offset[sample] = horizontal;
            rise[sample] = (slope * depth(horizontal as f64, radius as f64, round)).round() as i32;
        }
        Self { radius, round, height, offset, rise }
    }

    /// 候选点是否落在半径为中心、外扩 margin 的同一块台面内（用来排除「自己的台面」）。
    pub fn contains(&self, x: f64, y: f64, margin: i32) -> bool {
        let half_width = (self.radius + margin) as f64;
        x <= half_width && y.abs() <= floor_slope() * depth(x, half_width, self.round)
    }
}

/// 从中心往边缘的「深度」：圆形是 √(R²-x²)，方形是 R-x。
fn depth(x: f64, half_width: f64, round: bool) -> f64 {
    if round {
        (half_width * half_width - x * x).max(0.0).sqrt()
    } else {
        half_width - x
    }
}

#[derive(Clone, Copy)]
pub struct Face {
    pub x: i32,
    pub y: i32,
    pub shape: Shape,
    pub score: f64,
}

impl Face {
    pub fn radius(&self) -> i32 {
        self.shape.radius
    }

    pub fn is_round(&self) -> bool {
        self.shape.round
    }
}

/// 在 `[first, last)` 的带内找下一块台面的顶面中心。
pub fn find(
    pixels: &[u32],
    mask: &[bool],
    width: i32,
    first: i32,
    pawn_x: f64,
    foot_y: f64,
) -> Option<Face> {
    let last = foot_y as i32 - 7;
    if last <= first + 8 || width < 40 {
        return None;
    }
    let w = width as usize;
    let mut edges = vec![0u8; last as usize * w];
    // 逐列找「上方两行是背景、下方三行是前景」的位置，并向上下模糊 3 行。
    for x in 1..width - 1 {
        for y in first + 3..last - 3 {
            let index = (y * width + x) as usize;
            if !mask[index]
                || !mask[index + w]
                || !mask[index + 2 * w]
                || mask[index - w]
                || mask[index - 2 * w]
            {
                continue;
            }
            for offset in -EDGE_TOLERANCE..=EDGE_TOLERANCE {
                let edge = (index as i32 + offset * width) as usize;
                let value = (EDGE_TOLERANCE + 1 - offset.abs()) as u8;
                if edges[edge] < value {
                    edges[edge] = value;
                }
            }
        }
    }

    let mut best: Option<Face> = None;
    let mut radius = 13;
    while radius <= MAX_RADIUS {
        for round in [false, true] {
            if !round && radius < MIN_RADIUS {
                continue;
            }
            let shape = Shape::new(radius, round);
            let mut x = radius + 2;
            while x < width - radius - 2 {
                let dx = (x as f64 - pawn_x).abs();
                if dx >= 27.0 {
                    let axis_y = foot_y - floor_slope() * dx;
                    let top = (first + shape.height).max(axis_y as i32 - AXIS_TOLERANCE);
                    let bottom = (last - 1).min(axis_y as i32 + AXIS_TOLERANCE);
                    let mut y = top;
                    while y <= bottom {
                        if let Some(face) = evaluate(
                            &best, &shape, x, y, pawn_x, foot_y, pixels, mask, &edges, width,
                        ) {
                            best = Some(face);
                        }
                        y += 2;
                    }
                }
                x += 2;
            }
        }
        radius += 3;
    }

    let coarse = best?;
    let mut radius = coarse.shape.radius - 2;
    while radius <= coarse.shape.radius + 2 {
        let shape = Shape::new(radius, coarse.shape.round);
        let mut x = coarse.x - 2;
        while x <= coarse.x + 2 {
            if x - radius >= 2 && x + radius < width - 2 {
                let mut y = coarse.y - 2;
                while y <= coarse.y + 2 {
                    if y - shape.height >= first && y < last {
                        if let Some(face) = evaluate(
                            &best, &shape, x, y, pawn_x, foot_y, pixels, mask, &edges, width,
                        ) {
                            best = Some(face);
                        }
                    }
                    y += 1;
                }
            }
            x += 1;
        }
        radius += 1;
    }
    best
}

#[allow(clippy::too_many_arguments)]
fn evaluate(
    best: &Option<Face>,
    shape: &Shape,
    x: i32,
    y: i32,
    pawn_x: f64,
    foot_y: f64,
    pixels: &[u32],
    mask: &[bool],
    edges: &[u8],
    width: i32,
) -> Option<Face> {
    let dx = (x as f64 - pawn_x).abs();
    if dx < 27.0 || shape.contains(dx, foot_y - y as f64, 12) {
        return None;
    }
    let middle = y * width + x;
    if middle - 6 < 0 || middle + 6 >= mask.len() as i32 {
        return None;
    }
    let middle = middle as usize;
    if !mask[middle] || !mask[middle - 6] || !mask[middle + 6] {
        return None;
    }

    let (mut left, mut right, mut strength) = (0, 0, 0);
    for sample in 0..SAMPLES_PER_SIDE {
        let index = middle as i32 - shape.rise[sample] * width;
        let (a_pos, b_pos) = (index - shape.offset[sample], index + shape.offset[sample]);
        if a_pos < 0 || b_pos < 0 || b_pos as usize >= edges.len() {
            return None;
        }
        let a = edges[a_pos as usize];
        let b = edges[b_pos as usize];
        if a != 0 {
            left += 1;
        }
        if b != 0 {
            right += 1;
        }
        strength += (a as i32) + (b as i32);
    }
    let narrow = shape.radius < MIN_RADIUS;
    if left < 5 || right < 5 || left + right < if narrow { 11 } else { 13 } {
        return None;
    }
    if narrow && !narrow_cap(mask, width, x, y, shape.radius) {
        return None;
    }
    let axis_error = (y as f64 - (foot_y - floor_slope() * dx)).abs();
    let mut score = strength as f64 + (left + right) as f64 * 1.5 - axis_error * 0.12;
    if !shape.round {
        score += shoulder(edges, width, shape.radius, x, y, -1);
        score += shoulder(edges, width, shape.radius, x, y, 1);
    }
    if let Some(current) = best {
        if score <= current.score {
            return None;
        }
    }
    if dx < shape.radius as f64 + 24.0 && same_surface(pixels, width, x, y, pawn_x, foot_y) {
        return None;
    }
    Some(Face { x, y, shape: *shape, score })
}

/// 很窄的台面（半径 < 22）在游戏里是块「小方块」，两侧都有边界、下方还有柱体。
fn narrow_cap(mask: &[bool], width: i32, x: i32, y: i32, radius: i32) -> bool {
    let middle = (y * width + x) as usize;
    let (l3, r3) = ((middle as i32 - radius + 3), (middle as i32 + radius - 3));
    let (l5, r5) = ((middle as i32 - radius - 5), (middle as i32 + radius + 5));
    let below = (middle as i32 + 21 * width) as usize;
    x - radius >= 5
        && x + radius + 5 < width
        && l3 >= 0
        && r3 >= 0
        && l5 >= 0
        && r5 >= 0
        && below < mask.len()
        && mask[l3 as usize]
        && mask[r3 as usize]
        && !mask[l5 as usize]
        && !mask[r5 as usize]
        && mask[below]
}

/// 从棋子脚下到候选中心的连线上找颜色分界；找不到说明候选就是棋子自己站的台面。
fn same_surface(pixels: &[u32], width: i32, x: i32, y: i32, pawn_x: f64, foot_y: f64) -> bool {
    let face_index = (y + 6) * width + x;
    if face_index < 0 || face_index as usize >= pixels.len() {
        return true;
    }
    let face_color = pixels[face_index as usize];
    let length = (x as f64 - pawn_x).hypot(y as f64 - foot_y);
    let mut boundary_samples = 0;
    let mut d = 21.0;
    while d < length - 7.0 {
        let fraction = d / length;
        let px = (pawn_x + fraction * (x as f64 - pawn_x)).round() as i32;
        let py = (foot_y + fraction * (y as f64 - foot_y)).round() as i32;
        let index = (py * width + px) as usize;
        if index < pixels.len() && color_distance(pixels[index], face_color) > 15 {
            boundary_samples += 1;
            if boundary_samples > 1 {
                return false;
            }
        }
        d += 2.0;
    }
    true
}

/// 方块的顶点由两侧斜坡交出来，但宽度只能靠端点确认，因此给端点加分、给「继续延伸」扣分。
fn shoulder(edges: &[u8], width: i32, radius: i32, x: i32, y: i32, side: i32) -> f64 {
    let (mut present, mut continued) = (0, 0);
    for offset in -5i32..=9 {
        if offset == 0 || offset.abs() < 2 {
            continue;
        }
        let px = x + side * (radius + offset);
        let py = y + (floor_slope() * offset as f64).round() as i32;
        if px < 1 || px >= width - 1 || py * width >= edges.len() as i32 || py < 0 {
            continue;
        }
        if edges[(py * width + px) as usize] < 2 {
            continue;
        }
        if offset < 0 {
            present += 1;
        } else if offset >= 3 {
            continued += 1;
        }
    }
    (present * 2 - continued * 2) as f64
}
