//! 棋子与目标台面识别：原版 `BoardDetector.java` 的移植。
//!
//! 一帧画面按 414 宽归一化后：
//! 1. 逐行用 23 列采样投票估计背景色（游戏背景是一层很淡的渐变）；
//! 2. 和背景差的像素算前景，同时用「只改亮度不改色相」的规则吃掉投影；
//! 3. 在棋子专属的蓝色区间里做连通域，取最像默认棋子的那一个，反推脚点与比例尺；
//! 4. 交给 `contour` 找下一块台面的中心；
//! 5. 再记一个分数区指纹，用来判断「这一帧是不是跳之前的旧画面」。

use crate::bonus::Bonus;
use crate::contour::{self, Face};
use crate::frame::{blue, color_distance, green, red};
use crate::model;

pub const FRAME_WIDTH: i32 = 414;

#[derive(Clone, Copy)]
pub struct Detection {
    pub width: i32,
    pub height: i32,
    pub start_x: f64,
    pub start_y: f64,
    pub goal_x: f64,
    pub goal_y: f64,
    pub score_signature: i32,
    pub scale: f64,
    pub bonus: Option<Bonus>,
}

impl Detection {
    /// 屏幕距离换算成世界距离，并用棋子投影直径消除镜头缩放的影响。
    pub fn distance(&self) -> f64 {
        model::world_distance(
            self.goal_x - self.start_x,
            self.goal_y - self.start_y,
            self.width as f64,
        ) / self.scale
    }

    /// 两次识别是否落在同一个位置（抖动容差内）。
    pub fn agrees_with(&self, other: &Detection, tolerance: f64) -> bool {
        self.width == other.width
            && self.height == other.height
            && (self.start_x - other.start_x).hypot(self.start_y - other.start_y) <= tolerance
            && (self.goal_x - other.goal_x).hypot(self.goal_y - other.goal_y) <= tolerance
    }

    /// 是否还是跳之前那帧画面（位置和分数都没变）。
    pub fn repeats(&self, other: &Detection) -> bool {
        self.agrees_with(other, 6.0) && self.score_signature == other.score_signature
    }
}

pub fn detect(pixels: &[u32], width: i32, height: i32) -> Option<Detection> {
    if width != FRAME_WIDTH
        || height < (width as f64 * 1.35) as i32
        || height > width * 3
        || pixels.len() != (width * height) as usize
    {
        return None;
    }

    let first = (height as f64 * 0.24) as i32;
    let last = (height as f64 * 0.79) as i32;
    let mut pawn_mask = vec![false; pixels.len()];
    let mut object_mask = vec![false; pixels.len()];
    let mut valid_background_rows = 0;
    let background_rows = (height as f64 * 0.36) as i32 - first;
    let mut previous_background: i32 = -1;
    let mut samples = [0i32; 23];

    for y in first..last {
        let offset = (y * width) as usize;
        for i in 0..samples.len() {
            let column = (2 * i as i32 + 1) * width / (2 * samples.len() as i32);
            samples[i] = (pixels[offset + column as usize] & 0x00ff_ffff) as i32;
        }
        let background = row_background(&samples, previous_background);
        if background >= 0 {
            previous_background = background;
            if y < first + background_rows {
                valid_background_rows += 1;
            }
        }
        if previous_background < 0 {
            continue;
        }
        for x in 1..width - 1 {
            let index = offset + x as usize;
            let pixel = pixels[index];
            pawn_mask[index] = is_pawn(pixel);
            object_mask[index] = foreground(pixel, previous_background as u32);
        }
    }
    if (valid_background_rows as f64) < background_rows as f64 * 0.75 {
        return None;
    }

    let pawn = find_pawn(&pawn_mask, &object_mask, width, height, first, last)
        .or_else(|| find_pawn_any_skin(&object_mask, width, height, first, last))?;
    let face: Face = contour::find(pixels, &object_mask, width, first, pawn.x, pawn.foot_y)?;
    let bonus = if face.is_round() {
        None
    } else {
        Bonus::match_platform(pixels, width, height, face.x, face.y, face.radius())
    };
    Some(Detection {
        width,
        height,
        start_x: pawn.x,
        start_y: pawn.foot_y,
        goal_x: face.x as f64,
        goal_y: face.y as f64,
        score_signature: score_signature(pixels, width, height),
        scale: pawn.scale,
        bonus,
    })
}

/// 左上角分数区的明暗指纹。成功跳一次分数必变，即使下一块台面又落回同一个屏幕位置。
fn score_signature(pixels: &[u32], width: i32, height: i32) -> i32 {
    let mut signature: i32 = 1;
    let mut y = height / 9;
    while y < height / 4 {
        let mut x = width / 14;
        while x < width / 2 {
            let pixel = pixels[(y * width + x) as usize];
            let dark = red(pixel) < 125 && green(pixel) < 125 && blue(pixel) < 125;
            signature = signature
                .wrapping_mul(31)
                .wrapping_add(if dark { 1 } else { 0 });
            x += 4;
        }
        y += 4;
    }
    signature
}

/// 一行背景色：取 23 个采样里票数最多的亮色，并且必须和上一行接近（背景是连续渐变）。
fn row_background(samples: &[i32; 23], previous: i32) -> i32 {
    let mut best = -1;
    let mut votes = 0;
    for &candidate in samples.iter() {
        let value = candidate as u32;
        if red(value) < 144
            || green(value) < 150
            || blue(value) < 128
            || (previous >= 0 && color_distance(previous as u32, value) > 8)
        {
            continue;
        }
        let mut matches = 0;
        for &other in samples.iter() {
            if color_distance(candidate as u32, other as u32) <= 5 {
                matches += 1;
            }
        }
        if matches > votes {
            votes = matches;
            best = candidate;
        }
    }
    if votes >= 6 {
        best
    } else {
        -1
    }
}

/// 默认棋子（深蓝紫）的颜色区间。
fn is_pawn(pixel: u32) -> bool {
    let (r, g, b) = (red(pixel), green(pixel), blue(pixel));
    (30..=113).contains(&r)
        && (29..=112).contains(&g)
        && (51..=159).contains(&b)
        && b - g >= 6
        && b - r >= 6
        && (r - g).abs() <= 31
}

/// 和背景差得够多就是前景；只等比压暗（投影）的不算。
fn foreground(pixel: u32, background: u32) -> bool {
    if color_distance(pixel, background) < 7 {
        return false;
    }
    let ratio = (red(pixel) + green(pixel) + blue(pixel)) as f64
        / (red(background) + green(background) + blue(background)).max(1) as f64;
    if ratio >= 0.97 {
        return true;
    }
    (red(pixel) as f64 - ratio * red(background) as f64).abs() > 2.6
        || (green(pixel) as f64 - ratio * green(background) as f64).abs() > 2.6
        || (blue(pixel) as f64 - ratio * blue(background) as f64).abs() > 2.6
}

#[derive(Clone, Copy)]
struct Pawn {
    x: f64,
    foot_y: f64,
    cost: f64,
    scale: f64,
}

fn find_pawn(
    mask: &[bool],
    surface: &[bool],
    width: i32,
    height: i32,
    first: i32,
    last: i32,
) -> Option<Pawn> {
    let mut best: Option<Pawn> = None;
    for head in components(mask, width, first, last, 1) {
        if head.width() < 15
            || head.width() > 29
            || head.height() < 14
            || head.height() > 29
            || head.size < 180
            || head.left < 17
            || head.right > width - 18
        {
            continue;
        }
        let x = (head.left + head.right + 1) as f64 * 0.5;
        // 球半径 .945、球心高度 6.075，在游戏相机下的投影。
        let diameter = (head.width() + head.height()) as f64 * 0.5;
        let scale = if diameter >= 25.0 { diameter / 23.0 } else { 1.0 };
        let foot_y = foot_from(head.top, width, scale);
        if foot_y > (last - 24) as f64 || foot_y < height as f64 * 0.38 {
            continue;
        }
        let Some(support_rows) = standing(mask, surface, width, head.top, x, foot_y) else {
            continue;
        };
        let cost = (head.width() - 23).abs() as f64
            + (head.height() - 23).abs() as f64
            + (head.size - 380).abs() as f64 / 120.0
            - support_rows as f64 * 0.1;
        if best.map_or(true, |current| cost < current.cost) {
            best = Some(Pawn { x, foot_y, cost, scale });
        }
    }
    best
}

/// 棋子头部顶端 → 脚点的投影换算，和原版公式一致。
fn foot_from(head_top: i32, width: i32, scale: f64) -> f64 {
    (head_top as f64 + 0.25)
        + (6.075 * (2.0f64 / 3.0).sqrt() + 0.945) * width as f64 / model::SCREEN_WORLD_WIDTH * scale
}

/// 换皮肤兜底：完全不看颜色，只按「圆形头顶 + 站得住的底座」找棋子。
///
/// 默认皮肤的深蓝紫有专属色域，可以走 `find_pawn` 的快速路径；其它皮肤颜色任意，
/// 就只能靠轮廓：头顶那一行很窄，往下 4 行到半个身位、8 行到接近全宽，形成一段圆顶。
fn find_pawn_any_skin(
    surface: &[bool],
    width: i32,
    height: i32,
    first: i32,
    last: i32,
) -> Option<Pawn> {
    let mut best: Option<Pawn> = None;
    let mut y = first + 2;
    while y < last - 26 {
        let mut x = 18;
        while x < width - 18 {
            let index = (y * width + x) as usize;
            if !surface[index] || surface[index - width as usize] {
                x += 1;
                continue;
            }
            let (left, right) = run_bounds(surface, width, x, y);
            let top_width = right - left + 1;
            if top_width < 1 || top_width > 9 {
                x += 1;
                continue;
            }
            let cx = (left + right) as f64 * 0.5;
            let mut max_width = top_width;
            let mut max_row = 0;
            let mut mid_width = 0;
            let mut valid = true;
            for dy in 1..=12 {
                let (l, r) = run_bounds(surface, width, cx.round() as i32, y + dy);
                let w = r - l + 1;
                if w <= 0 || w > 34 {
                    valid = false;
                    break;
                }
                if dy <= 8 && (((l + r) as f64 * 0.5) - cx).abs() > 3.0 {
                    valid = false;
                    break;
                }
                if dy == 4 {
                    mid_width = w;
                }
                if w > max_width {
                    max_width = w;
                    max_row = dy;
                }
            }
            // 圆顶的判据：最宽处出现在下半段，且第 4 行已经到一半以上。
            if !valid || max_row < 7 || mid_width * 2 < max_width {
                x += 2;
                continue;
            }
            let scale = if max_width >= 25 { max_width as f64 / 23.0 } else { 1.0 };
            let foot_y = foot_from(y, width, scale);
            if foot_y > (last - 24) as f64 || foot_y < height as f64 * 0.38 {
                x += 2;
                continue;
            }
            if let Some(support_rows) = standing(surface, surface, width, y, cx, foot_y) {
                let cost = (max_width - 23).abs() as f64 - support_rows as f64 * 0.1;
                if best.map_or(true, |current| cost < current.cost) {
                    best = Some(Pawn { x: cx, foot_y, cost, scale });
                }
            }
            x += 2;
        }
        y += 1;
    }
    best
}

/// 从 (x, y) 向左右扩展出一段连续前景；超过 40 像素就截断（台面会宽得多，没必要数完）。
fn run_bounds(mask: &[bool], width: i32, x: i32, y: i32) -> (i32, i32) {
    if x < 0 || x >= width || y < 0 {
        return (x, x - 1);
    }
    let row = (y * width) as usize;
    if !mask[row + x as usize] {
        return (x, x - 1);
    }
    let mut left = x;
    while left > 0 && mask[row + (left - 1) as usize] && x - left < 40 {
        left -= 1;
    }
    let mut right = x;
    while right + 1 < width && mask[row + (right + 1) as usize] && right - x < 40 {
        right += 1;
    }
    (left, right)
}

/// 棋子「站得住」的三项检查：身体够长、脚下有台面、左右有支撑。
fn standing(
    body: &[bool],
    surface: &[bool],
    width: i32,
    head_top: i32,
    x: f64,
    foot_y: f64,
) -> Option<i32> {
    let center = x.round() as i32;
    let mut body_rows = 0;
    let mut y = head_top + 28;
    while (y as f64) <= foot_y + 3.0 {
        let mut count = 0;
        for px in center - 7..=center + 7 {
            if body[(y * width + px) as usize] {
                count += 1;
            }
        }
        if count >= 9 {
            body_rows += 1;
        }
        y += 1;
    }

    let (mut left_support, mut right_support) = (0, 0);
    let mut y = foot_y as i32 - 4;
    while (y as f64) <= foot_y + 10.0 {
        if surface[(y * width + center - 17) as usize] {
            left_support += 1;
        }
        if surface[(y * width + center + 17) as usize] {
            right_support += 1;
        }
        y += 1;
    }
    let support_rows = left_support.max(right_support);

    let mut under_foot = 0;
    let mut y = foot_y as i32 + 8;
    while (y as f64) <= foot_y + 12.0 {
        for px in center - 6..=center + 6 {
            if surface[(y * width + px) as usize] {
                under_foot += 1;
            }
        }
        y += 1;
    }

    if body_rows < 34 || under_foot < 10 {
        return None;
    }
    if support_rows < 9 && !narrow_support(surface, width, center, foot_y as i32) {
        return None;
    }
    Some(support_rows)
}

fn narrow_support(surface: &[bool], width: i32, x: i32, foot_y: i32) -> bool {
    let mut rows = 0;
    let mut y = foot_y + 13;
    while y <= foot_y + 23 {
        if surface[(y * width + x - 4) as usize] && surface[(y * width + x + 4) as usize] {
            rows += 1;
        }
        y += 1;
    }
    rows >= 8
}

#[derive(Clone, Copy)]
struct Component {
    left: i32,
    right: i32,
    top: i32,
    bottom: i32,
    size: i32,
}

impl Component {
    fn width(&self) -> i32 {
        self.right - self.left + 1
    }
    fn height(&self) -> i32 {
        self.bottom - self.top + 1
    }
}

/// 带 `bridge` 邻域膨胀的连通域（bridge=1 即 8 邻域）。
fn components(mask: &[bool], width: i32, first: i32, last: i32, bridge: i32) -> Vec<Component> {
    let mut visited = vec![false; mask.len()];
    let mut queue: Vec<i32> = Vec::with_capacity(mask.len());
    let mut result = Vec::new();
    for start in (first * width)..(last * width) {
        if !mask[start as usize] || visited[start as usize] {
            continue;
        }
        queue.clear();
        queue.push(start);
        visited[start as usize] = true;
        let mut component = Component {
            left: start % width,
            right: start % width,
            top: start / width,
            bottom: start / width,
            size: 0,
        };
        let mut index = 0;
        while index < queue.len() {
            let position = queue[index];
            index += 1;
            let x = position % width;
            let y = position / width;
            component.left = component.left.min(x);
            component.right = component.right.max(x);
            component.top = component.top.min(y);
            component.bottom = component.bottom.max(y);
            component.size += 1;
            let row_from = (y - bridge).max(first);
            let row_to = (y + bridge).min(last - 1);
            let col_from = (x - bridge).max(0);
            let col_to = (x + bridge).min(width - 1);
            for row in row_from..=row_to {
                for col in col_from..=col_to {
                    let next = row * width + col;
                    if mask[next as usize] && !visited[next as usize] {
                        visited[next as usize] = true;
                        queue.push(next);
                    }
                }
            }
        }
        if component.size > 80 {
            result.push(component);
        }
    }
    result
}
