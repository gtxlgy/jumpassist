//! 与原 Java 实现逐项对照的输出程序：
//!
//! ```text
//! cargo run --release --example parity
//! ```
//!
//! 输出格式与 `.verify/java/local/jumpassist/Harness.java` 完全一致，直接 diff 即可。

use jump_core::bonus::Bonus;
use jump_core::detector::detect;
use jump_core::model::JumpModel;
use jump_core::testkit::{self, standard_scene};

fn main() {
    report("standard", &standard_scene().canvas);

    let mut bonus = standard_scene();
    bonus.canvas.paint_bonus(Bonus::WeChatPay, bonus.goal_x, bonus.goal_y, bonus.goal_radius, 100);
    report("bonus", &bonus.canvas);

    report("round", &testkit::zoomed_scene().canvas);
}

fn enum_name(bonus: Bonus) -> &'static str {
    match bonus {
        Bonus::Luban => "LUBAN",
        Bonus::WeChatPay => "WECHAT_PAY",
        Bonus::Pink => "PINK",
        Bonus::Cube => "CUBE",
        Bonus::Record => "RECORD",
    }
}

fn report(name: &str, canvas: &testkit::Canvas) {
    match detect(&canvas.pixels, canvas.width, canvas.height) {
        None => println!("{name} ok=0"),
        Some(detection) => {
            let distance = detection.distance();
            let duration = JumpModel::new(60).duration(distance, 0);
            println!(
                "{} ok=1 start={:.4},{:.4} goal={:.4},{:.4} scale={:.6} sig={} bonus={} distance={:.4} duration={}",
                name,
                detection.start_x,
                detection.start_y,
                detection.goal_x,
                detection.goal_y,
                detection.scale,
                detection.score_signature,
                detection.bonus.map(enum_name).unwrap_or("none"),
                distance,
                duration
            );
        }
    }
}
