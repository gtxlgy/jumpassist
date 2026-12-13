import 'dart:ffi';
import 'dart:math' as math;
import 'dart:typed_data';

/// 一次识别的结果，字段与 Rust `ffi::ja_plan` 的 10 个槽位一一对应。
class JumpPlan {
  const JumpPlan({
    required this.startX,
    required this.startY,
    required this.goalX,
    required this.goalY,
    required this.distance,
    required this.durationMs,
    required this.bonus,
    required this.signature,
    required this.scale,
  });

  final double startX;
  final double startY;
  final double goalX;
  final double goalY;

  /// 世界距离。
  final double distance;

  /// 长按毫秒；<= 0 表示这一帧不可跳。
  final int durationMs;

  /// 0 = 普通台面，1..5 = 加分台（鲁班/微信支付/粉色礼盒/魔方/唱片机）。
  final int bonus;
  final int signature;
  final double scale;

  bool get canJump => durationMs > 0;

  String get bonusLabel => switch (bonus) {
        1 => '鲁班',
        2 => '微信支付',
        3 => '粉色礼盒',
        4 => '魔方',
        5 => '唱片机',
        _ => '',
      };

  /// 两帧是否落在同一个位置（画面稳定判定）。
  bool agreesWith(JumpPlan other, double tolerance) =>
      math.sqrt(math.pow(startX - other.startX, 2) + math.pow(startY - other.startY, 2)) <=
          tolerance &&
      math.sqrt(math.pow(goalX - other.goalX, 2) + math.pow(goalY - other.goalY, 2)) <= tolerance;

  /// 是否还是跳之前那帧画面（位置没变且分数没变）。
  bool repeats(JumpPlan other) => agreesWith(other, 6) && signature == other.signature;
}

typedef _AllocU32C = Pointer<Uint32> Function(Size);
typedef _AllocU32D = Pointer<Uint32> Function(int);
typedef _AllocF64C = Pointer<Double> Function(Size);
typedef _AllocF64D = Pointer<Double> Function(int);
typedef _FreeU32C = Void Function(Pointer<Uint32>, Size);
typedef _FreeU32D = void Function(Pointer<Uint32>, int);
typedef _PlanC = Int32 Function(
    Pointer<Uint32>, Int32, Int32, Int32, Int32, Pointer<Double>);
typedef _PlanD = int Function(
    Pointer<Uint32>, int, int, int, int, Pointer<Double>);
typedef _DurationC = Int32 Function(Double, Int32, Int32);
typedef _DurationD = int Function(double, int, int);
typedef _DistanceC = Double Function(Int32, Int32);
typedef _DistanceD = double Function(int, int);

/// `libjump_core.so` 的 Dart 侧封装。
///
/// 像素缓冲和输出缓冲都只分配一次，之后每帧复用，避免 1.2 MB 的内存抖动。
class NativeCore {
  NativeCore._(DynamicLibrary library)
      : _allocU32 = library.lookupFunction<_AllocU32C, _AllocU32D>('ja_alloc'),
        _allocF64 = library.lookupFunction<_AllocF64C, _AllocF64D>('ja_alloc_f64'),
        _freeU32 = library.lookupFunction<_FreeU32C, _FreeU32D>('ja_free'),
        _plan = library.lookupFunction<_PlanC, _PlanD>('ja_plan'),
        _duration = library.lookupFunction<_DurationC, _DurationD>('ja_duration'),
        _distance = library.lookupFunction<_DistanceC, _DistanceD>('ja_distance');

  final _AllocU32D _allocU32;
  final _AllocF64D _allocF64;
  final _FreeU32D _freeU32;
  final _PlanD _plan;
  final _DurationD _duration;
  final _DistanceD _distance;

  static NativeCore? _instance;

  /// 已加载的实例；未加载时返回 null（例如桌面端还没编译 Rust）。
  static NativeCore? get instance => _instance;

  static NativeCore? load() {
    if (_instance != null) return _instance;
    for (final String candidate in <String>[
      'libjump_core.so',
      'rust/target/release/libjump_core.so',
      'rust/target/debug/libjump_core.so',
    ]) {
      try {
        _instance = NativeCore._(DynamicLibrary.open(candidate));
        return _instance;
      } on ArgumentError {
        continue;
      }
    }
    return null;
  }

  Pointer<Uint32>? _pixelBuffer;
  int _pixelLength = 0;
  Pointer<Double>? _planBuffer;

  static const int _planSlots = 10;

  void _ensure(int length) {
    if (_pixelLength < length) {
      if (_pixelBuffer != null) _freeU32(_pixelBuffer!, _pixelLength);
      _pixelBuffer = _allocU32(length);
      _pixelLength = length;
    }
    _planBuffer ??= _allocF64(_planSlots);
  }

  /// 识别一帧 ARGB 像素，返回 null 表示这一帧不可用。
  JumpPlan? detect(
    Uint32List pixels,
    int width,
    int height, {
    required int fps,
    required int offsetMs,
  }) {
    final int length = width * height;
    if (pixels.length < length || length <= 0) return null;
    _ensure(length);
    _pixelBuffer!.asTypedList(length).setAll(0, pixels);
    final int ok = _plan(_pixelBuffer!, width, height, fps, offsetMs, _planBuffer!);
    if (ok != 1) return null;
    final Float64List values = _planBuffer!.asTypedList(_planSlots);
    return JumpPlan(
      startX: values[1],
      startY: values[2],
      goalX: values[3],
      goalY: values[4],
      distance: values[5],
      durationMs: values[6].round(),
      bonus: values[7].round(),
      signature: values[8].round(),
      scale: values[9],
    );
  }

  /// 反查长按时长；-1 表示超出范围。
  int durationFor(double worldDistance, {required int fps, required int offsetMs}) =>
      _duration(worldDistance, fps, offsetMs);

  /// 给定毫秒对应的世界距离（校准曲线）。
  double distanceAt(int milliseconds, int fps) => _distance(milliseconds, fps);
}
