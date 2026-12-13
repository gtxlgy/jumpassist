//! 加分台分类：原版 `BonusPlatform.java` 的移植。
//!
//! 五类特殊方块（鲁班、微信支付、粉色礼盒、魔方、唱片机）落在上面会加分，
//! 但加分要等落地约 2 秒才结算，所以识别出来之后要换一个更长的等待时间。
//! 判定方式是「投影顶面 + 侧面上的一组固定相对坐标取样比色」。

use crate::frame::color_distance;

/// 取样点相对台面中心的偏移（万分之一半径为单位）与期望颜色。
pub type Sample = (i32, i32, u32);

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Bonus {
    Luban,
    WeChatPay,
    Pink,
    Cube,
    Record,
}

impl Bonus {
    pub const ALL: [Bonus; 5] = [
        Bonus::Luban,
        Bonus::WeChatPay,
        Bonus::Pink,
        Bonus::Cube,
        Bonus::Record,
    ];

    pub fn label(self) -> &'static str {
        match self {
            Bonus::Luban => "鲁班",
            Bonus::WeChatPay => "微信支付",
            Bonus::Pink => "粉色礼盒",
            Bonus::Cube => "魔方",
            Bonus::Record => "唱片机",
        }
    }

    /// FFI / 平台层用的稳定编号，0 表示没有加分台。
    pub fn code(self) -> i32 {
        match self {
            Bonus::Luban => 1,
            Bonus::WeChatPay => 2,
            Bonus::Pink => 3,
            Bonus::Cube => 4,
            Bonus::Record => 5,
        }
    }

    pub fn from_code(code: i32) -> Option<Bonus> {
        Bonus::ALL.iter().copied().find(|bonus| bonus.code() == code)
    }

    fn base_count(self) -> usize {
        match self {
            Bonus::Luban => 5,
            Bonus::WeChatPay => 6,
            Bonus::Pink => 5,
            Bonus::Cube => 5,
            Bonus::Record => 6,
        }
    }

    fn min_accent(self) -> usize {
        match self {
            Bonus::Luban | Bonus::WeChatPay | Bonus::Cube | Bonus::Record => 2,
            Bonus::Pink => 3,
        }
    }

    /// 取样表（自检与测试用）。
    pub fn samples_for_test(self) -> &'static [Sample] {
        self.samples()
    }

    fn samples(self) -> &'static [Sample] {
        match self {
            Bonus::Luban => &[
                (-61, -7, 0xe25b62),
                (-20, -23, 0xe25b62),
                (15, 20, 0xe25b62),
                (38, 1, 0xe25b62),
                (-23, 86, 0x592c26),
                (6, -6, 0xf3d36c),
                (21, -15, 0xf5d368),
                (46, 75, 0x6382ae),
                (30, 100, 0xf2e0ca),
                (-54, 49, 0x412812),
            ],
            Bonus::WeChatPay => &[
                (-56, -5, 0xe0e0e0),
                (0, -26, 0xe0e0e0),
                (23, 5, 0xe0e0e0),
                (-17, 20, 0xe0e0e0),
                (38, 61, 0x7b7b7b),
                (66, 43, 0x7a7a7a),
                (-64, 27, 0x6eb37c),
                (-56, 32, 0x6bb57a),
                (-48, 48, 0x6eb27f),
                (27, 52, 0x51aa3c),
            ],
            Bonus::Pink => &[
                (-59, -2, 0xf79ba6),
                (-25, -13, 0xf3aeb3),
                (11, -21, 0xf4adb3),
                (39, 4, 0xf3aeb3),
                (0, 24, 0xf5aeb4),
                (-74, 44, 0xc4878c),
                (-44, 66, 0xb6757b),
                (26, 71, 0xe7a1a3),
                (53, 58, 0xe29a9d),
                (78, 25, 0xdb8a91),
            ],
            Bonus::Cube => &[
                (-1, -39, 0x779bf1),
                (-35, -18, 0x779bf1),
                (-69, -1, 0x779bf3),
                (36, -19, 0x779bf1),
                (1, 37, 0x779bf1),
                (-81, 31, 0xc6a035),
                (-81, 49, 0xbe742d),
                (-52, 85, 0xc6a033),
                (62, 40, 0xe17166),
                (74, 69, 0xe9b842),
            ],
            Bonus::Record => &[
                (-34, -24, 0x767676),
                (-1, -38, 0x767676),
                (32, -21, 0x75757d),
                (2, 18, 0x767676),
                (-34, -2, 0x73767b),
                (42, 65, 0x746e62),
                (-6, -18, 0xce8678),
                (-2, -5, 0xe7d4b4),
                (8, -9, 0xe6d2af),
                (-62, 46, 0x4f463d),
            ],
        }
    }

    /// 在台面中心 (x, y)、半径 radius 上试全部五个模板，取代价最小且过门槛的那一个。
    pub fn match_platform(
        pixels: &[u32],
        width: i32,
        height: i32,
        x: i32,
        y: i32,
        radius: i32,
    ) -> Option<Bonus> {
        if radius < 30 {
            return None;
        }
        let mut best: Option<Bonus> = None;
        let mut best_cost = i32::MAX;
        let tolerance = (radius / 12).max(2);
        for bonus in Bonus::ALL {
            for scale in [88, 100, 112] {
                let unit = radius as f64 * scale as f64 / 10000.0;
                let mut dy = -tolerance;
                while dy <= tolerance {
                    let mut dx = -tolerance;
                    while dx <= tolerance {
                        let cost = bonus.cost(pixels, width, height, x + dx, y + dy, unit);
                        if cost < best_cost {
                            best_cost = cost;
                            best = Some(bonus);
                        }
                        dx += tolerance;
                    }
                    dy += tolerance;
                }
            }
        }
        best
    }

    fn cost(&self, pixels: &[u32], width: i32, height: i32, x: i32, y: i32, unit: f64) -> i32 {
        let (base_count, min_accent) = (self.base_count(), self.min_accent());
        let mut base = 0;
        let mut accents = 0;
        let mut sum = 0;
        for (index, sample) in self.samples().iter().enumerate() {
            let px = x + (sample.0 as f64 * unit).round() as i32;
            let py = y + (sample.1 as f64 * unit).round() as i32;
            if px < 0 || px >= width || py < 0 || py >= height {
                return i32::MAX;
            }
            let difference = color_distance(pixels[(py * width + px) as usize], sample.2);
            sum += difference.min(65);
            if difference <= 29 {
                if index < base_count {
                    base += 1;
                } else {
                    accents += 1;
                }
            }
        }
        if base >= base_count - 1 && accents >= min_accent && base + accents >= 7 {
            sum
        } else {
            i32::MAX
        }
    }
}
