//! 合成画面上的端到端测试：识别链路、蓄力反查、加分台分类。

use jump_core::bonus::Bonus;
use jump_core::detector::detect;
use jump_core::model::{self, JumpModel};
use jump_core::testkit::{self, Canvas, COOL_FACE, PAWN_COLOR, WARM_FACE};

#[test]
fn finds_pawn_and_next_platform() {
    let scene = testkit::standard_scene();
    let frame = &scene.canvas;
    let detection =
        detect(&frame.pixels, frame.width, frame.height).expect("标准场景应当识别成功");

    assert!(
        (detection.start_x - scene.pawn_x as f64).abs() < 2.0,
        "起点 x 偏差过大: {}",
        detection.start_x
    );
    assert!(
        (detection.start_y - 390.7).abs() < 2.0,
        "脚点 y 偏差过大: {}",
        detection.start_y
    );
    assert!(
        (detection.goal_x - scene.goal_x as f64).abs() < 3.0,
        "落点 x 偏差过大: {} (期望 {})",
        detection.goal_x,
        scene.goal_x
    );
    assert!(
        (detection.goal_y - scene.goal_y as f64).abs() < 3.0,
        "落点 y 偏差过大: {} (期望 {})",
        detection.goal_y,
        scene.goal_y
    );
    assert!((detection.scale - 1.0).abs() < 1e-9);
    assert!(detection.bonus.is_none(), "普通台面不应判成加分台");

    let distance = detection.distance();
    // 屏幕上是 (120, -69) 像素，等距还原后约 13.8 世界单位。
    assert!((distance - 13.85).abs() < 0.4, "距离不合理: {distance}");

    let model = JumpModel::new(60);
    let duration = model.duration(distance, 0);
    assert!(duration > 400 && duration < 700, "长按时长不合理: {duration}");
}

#[test]
fn rejects_frames_without_a_pawn() {
    let mut canvas = Canvas::wallpaper(414, 736);
    canvas.rhombus(207, 430, 120, WARM_FACE);
    canvas.rhombus(327, 322, 60, COOL_FACE);
    assert!(detect(&canvas.pixels, canvas.width, canvas.height).is_none());
}

#[test]
fn rejects_non_414_width() {
    let mut canvas = Canvas::wallpaper(360, 640);
    canvas.rhombus(180, 380, 100, WARM_FACE);
    canvas.pawn(180, 280, PAWN_COLOR);
    assert!(detect(&canvas.pixels, canvas.width, canvas.height).is_none());
}

#[test]
fn classifies_bonus_platform() {
    let mut scene = testkit::standard_scene();
    scene.canvas.paint_bonus(
        Bonus::WeChatPay,
        scene.goal_x,
        scene.goal_y,
        scene.goal_radius,
        100,
    );
    let frame = &scene.canvas;
    let detection = detect(&frame.pixels, frame.width, frame.height).expect("带图标的台面仍应识别");
    assert_eq!(detection.bonus, Some(Bonus::WeChatPay));
}

#[test]
fn plain_platform_is_not_bonus() {
    let scene = testkit::standard_scene();
    let frame = &scene.canvas;
    let match_result =
        Bonus::match_platform(&frame.pixels, frame.width, frame.height, 327, 322, 60);
    assert!(match_result.is_none(), "素色台面被误判成 {match_result:?}");
}

#[test]
fn round_platform_is_detected() {
    let scene = testkit::zoomed_scene();
    let frame = &scene.canvas;
    let detection = detect(&frame.pixels, frame.width, frame.height).expect("圆形台面应当识别成功");
    assert!(detection.bonus.is_none(), "圆形台面不该做加分判定");
    assert!(
        (detection.goal_x - scene.goal_x as f64).abs() < 4.0,
        "落点 x 偏差过大: {}",
        detection.goal_x
    );
    assert!(
        (detection.goal_y - scene.goal_y as f64).abs() < 4.0,
        "落点 y 偏差过大: {}",
        detection.goal_y
    );
}

#[test]
fn model_inverts_back_to_the_same_press() {
    for fps in [30, 60, 90, 120] {
        let model = JumpModel::new(fps);
        for milliseconds in [160, 280, 420, 600, 760, 900, 1250, 1800] {
            let distance = model::distance_at(milliseconds, fps);
            let back = model.duration(distance, 0);
            assert!(
                (back - milliseconds).abs() <= 4,
                "{fps}fps {milliseconds}ms 反查成 {back}ms"
            );
        }
    }
}

#[test]
fn near_targets_are_refused() {
    let model = JumpModel::new(60);
    assert_eq!(model.duration(1.0, 0), -1);
    assert_eq!(model.duration(f64::NAN, 0), -1);
    assert_eq!(model.duration(1000.0, 0), -1);
}

#[test]
fn offset_is_applied_and_clamped() {
    let model = JumpModel::new(60);
    let distance = model::distance_at(600, 60);
    let base = model.duration(distance, 0);
    assert_eq!(model.duration(distance, 40), base + 40);
    assert_eq!(model.duration(distance, -2000), 85);
}

#[test]
fn detects_pawn_with_other_skins() {
    // 深红和亮绿都不在默认棋子的色域里，只能靠轮廓兜底识别。
    for color in [0xc23b2e_u32, 0x2fa36b_u32] {
        let scene = testkit::standard_scene_with(color);
        let frame = &scene.canvas;
        let detection = detect(&frame.pixels, frame.width, frame.height)
            .unwrap_or_else(|| panic!("颜色 {color:06x} 的棋子未被识别"));
        assert!(
            (detection.start_x - scene.pawn_x as f64).abs() < 4.0,
            "颜色 {color:06x} 起点 x 偏差过大: {}",
            detection.start_x
        );
        assert!(
            (detection.goal_x - scene.goal_x as f64).abs() < 3.0,
            "颜色 {color:06x} 落点 x 偏差过大: {}",
            detection.goal_x
        );
    }
}
