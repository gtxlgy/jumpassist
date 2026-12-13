import 'dart:async';

import 'package:flutter/foundation.dart';

import 'native_core.dart';
import 'service_bridge.dart';
import 'settings.dart';

enum AssistMode { idle, preview, single, continuous }

/// 识别 → 判稳 → 长按 → 等落地 的循环，语义与原版 `JumpService` 完全一致：
/// 400 ms 重试间隔、7 次上限、普通台面等 1.1 s、加分台等 2.7 s。
class JumpController extends ChangeNotifier {
  JumpController({
    ServiceBridge? bridge,
    AppSettings? settings,
    NativeCore? nativeCore,
  })  : _bridge = bridge ?? ServiceBridge.instance,
        _settings = settings ?? AppSettings(),
        _core = nativeCore ?? NativeCore.instance;

  static const int frameIntervalMs = 400;
  static const int settleMs = 1100;
  static const int bonusSettleMs = 2700;
  static const int maxAttempts = 7;

  final ServiceBridge _bridge;
  final AppSettings _settings;
  final NativeCore? _core;

  AssistMode _mode = AssistMode.idle;
  String _status = '进入游戏后可识别或跳跃';
  int _jumps = 0;
  JumpPlan? _plan;
  int _token = 0;
  int _attempts = 0;
  bool _autoMode = false;
  JumpPlan? _previous;
  JumpPlan? _lastJump;

  AssistMode get mode => _mode;
  String get status => _status;
  int get jumps => _jumps;
  JumpPlan? get plan => _plan;
  bool get running => _mode != AssistMode.idle;
  bool get autoMode => _autoMode;

  bool get _alive => _mode != AssistMode.idle;

  Future<void> start(AssistMode mode) async {
    if (_alive) return;
    if (_core == null) {
      _status = '未加载 Rust 核心（libjump_core.so），无法识别';
      notifyListeners();
      return;
    }
    _mode = mode;
    _autoMode = _settings.autoNoOverlay;
    _jumps = 0;
    _attempts = 0;
    _previous = null;
    _lastJump = null;
    _plan = null;
    _setStatus('正在识别棋子和台面');
    final int token = ++_token;
    unawaited(_run(token));
  }

  Future<void> stop([String message = '已停止']) async {
    if (!_alive && message.isEmpty) return;
    _token++;
    _mode = AssistMode.idle;
    _autoMode = false;
    _previous = null;
    _lastJump = null;
    // 空字符串表示「保留当前状态文案」：预览和失败提示都是先写文案再收尾。
    if (message.isNotEmpty) _status = message;
    notifyListeners();
  }

  /// 用户点了「识别」：只预览两点，不做长按。
  Future<void> preview() => start(AssistMode.preview);

  /// 微信进入/离开前台时由服务回调。
  Future<void> onForeground(bool active) async {
    if (!active) {
      if (_alive) await stop('微信已离开前台');
      return;
    }
    if (_settings.autoNoOverlay && !_alive) {
      await start(AssistMode.continuous);
    }
  }

  Future<void> _run(int token) async {
    while (_alive && _token == token) {
      final CapturedFrame? frame = await _bridge.capture();
      if (!_alive || _token != token) return;
      if (frame == null) {
        if (!await _wait(token, '无法截图')) return;
        continue;
      }

      final JumpPlan? plan = _core?.detect(
        frame.pixels,
        frame.width,
        frame.height,
        fps: _settings.fps,
        offsetMs: _settings.offsetMs,
      );
      if (!_alive || _token != token) return;

      if (plan == null) {
        _previous = null;
        if (!await _wait(token, '未识别到棋子或目标台面')) return;
        continue;
      }
      if (!plan.canJump) {
        _previous = null;
        if (!await _wait(token, '目标距离超出可跳范围')) return;
        continue;
      }
      final JumpPlan? last = _lastJump;
      if (last != null && plan.repeats(last)) {
        _previous = null;
        if (!await _wait(token, '跳跃后画面未更新')) return;
        continue;
      }
      final JumpPlan? previous = _previous;
      if (previous == null || !plan.agreesWith(previous, 3.5)) {
        _previous = plan;
        if (!await _wait(token, '画面未稳定')) return;
        continue;
      }

      _plan = plan;
      _attempts = 0;
      await _showMarkers(frame, plan);
      final String summary =
          '距离 ${plan.distance.toStringAsFixed(1)}  ·  长按 ${plan.durationMs} ms';

      if (_mode == AssistMode.preview) {
        _setStatus(summary);
        await stop('');
        return;
      }

      _setStatus('${_jumps == 0 ? '' : '已跳 $_jumps 次  ·  '}$summary');
      final bool sent = await _bridge.press(plan.durationMs);
      if (!_alive || _token != token) return;
      if (!sent) {
        await stop('系统未接受长按');
        return;
      }

      _jumps++;
      if (_mode == AssistMode.single) {
        await _clearMarkers();
        await stop('已长按 ${plan.durationMs} ms');
        return;
      }
      _lastJump = plan;
      _previous = null;
      _setStatus('已跳 $_jumps 次  ·  ${plan.bonus == 0 ? '等待落地' : '等待${plan.bonusLabel}加分'}');
      await _clearMarkers();
      await Future<void>.delayed(
        Duration(milliseconds: plan.bonus == 0 ? settleMs : bonusSettleMs),
      );
    }
  }

  Future<bool> _wait(int token, String reason) async {
    if (++_attempts >= maxAttempts) {
      if (_autoMode && _jumps == 0 && _mode == AssistMode.continuous) {
        _attempts = 0;
        await Future<void>.delayed(const Duration(milliseconds: 1200));
        return _alive && _token == token;
      }
      _setStatus('$reason，已停止');
      await stop('');
      return false;
    }
    await Future<void>.delayed(const Duration(milliseconds: frameIntervalMs));
    return _alive && _token == token;
  }

  Future<void> _showMarkers(CapturedFrame frame, JumpPlan plan) async {
    if (_autoMode) return;
    await _bridge.showMarkers(
      startX: plan.startX,
      startY: plan.startY,
      goalX: plan.goalX,
      goalY: plan.goalY,
      frameWidth: frame.width,
      frameHeight: frame.height,
    );
  }

  Future<void> _clearMarkers() async {
    if (_autoMode) return;
    await _bridge.clearMarkers();
  }

  void _setStatus(String message) {
    _status = message;
    notifyListeners();
  }
}
