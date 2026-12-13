// 端到端自检：Dart ↔ FFI ↔ Rust，不依赖 Flutter 运行时。
//
//   dart run tool/ffi_check.dart /tmp/frame.bin

import 'dart:io';
import 'dart:typed_data';

import 'package:jumpassist/core/native_core.dart';

void main(List<String> args) {
  final String path = args.isEmpty ? '/tmp/frame.bin' : args.first;
  final File file = File(path);
  if (!file.existsSync()) {
    stderr.writeln('找不到 $path，先跑 cargo run --release --example dump_frame');
    exit(2);
  }

  final NativeCore? core = NativeCore.load();
  if (core == null) {
    stderr.writeln('加载 libjump_core.so 失败');
    exit(3);
  }

  final Uint8List bytes = file.readAsBytesSync();
  const int width = 414;
  final int height = bytes.length ~/ 4 ~/ width;
  final Uint32List pixels = bytes.buffer.asUint32List(0, width * height);

  final JumpPlan? plan = core.detect(
    pixels,
    width,
    height,
    fps: 60,
    offsetMs: 0,
  );
  if (plan == null) {
    stderr.writeln('识别失败');
    exit(4);
  }

  stdout.writeln(
    'start=(${plan.startX.toStringAsFixed(2)}, ${plan.startY.toStringAsFixed(2)}) '
    'goal=(${plan.goalX.toStringAsFixed(2)}, ${plan.goalY.toStringAsFixed(2)}) '
    'distance=${plan.distance.toStringAsFixed(4)} '
    'duration=${plan.durationMs}ms '
    'bonus=${plan.bonus} '
    'signature=${plan.signature}',
  );
  stdout.writeln('durationFor(13.85, 60fps) = ${core.durationFor(13.85, fps: 60, offsetMs: 0)}');
  stdout.writeln('distanceAt(600ms, 60fps)   = ${core.distanceAt(600, 60).toStringAsFixed(4)}');

  const int expectedDuration = 507;
  if (plan.durationMs != expectedDuration) {
    stderr.writeln('与 Java 基准不一致：期望 $expectedDuration ms');
    exit(5);
  }
  stdout.writeln('OK');
}
