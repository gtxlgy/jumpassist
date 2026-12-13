//! 把合成画面导出成裸 ARGB 数据，供 `tool/ffi_check.dart` 做端到端 FFI 自检。
//!
//! ```text
//! cargo run --release --example dump_frame -- /tmp/frame.bin
//! ```

use std::env;
use std::fs::File;
use std::io::Write;

use jump_core::testkit;

fn main() {
    let path = env::args().nth(1).unwrap_or_else(|| "/tmp/frame.bin".to_string());
    let scene = testkit::standard_scene();
    let mut bytes = Vec::with_capacity(scene.canvas.pixels.len() * 4);
    for pixel in &scene.canvas.pixels {
        bytes.extend_from_slice(&pixel.to_le_bytes());
    }
    let mut file = File::create(&path).expect("无法写入文件");
    file.write_all(&bytes).expect("无法写入帧数据");
    println!(
        "{} {}x{} -> {}",
        path,
        scene.canvas.width,
        scene.canvas.height,
        bytes.len()
    );
}
