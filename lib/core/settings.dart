import 'package:flutter/foundation.dart';

import 'service_bridge.dart';

/// 与原生侧 SharedPreferences 同名的键，保证旧版本设置能直接继承。
abstract final class SettingKeys {
  static const String showPanel = 'show_panel';
  static const String autoNoOverlay = 'auto_no_overlay';
  static const String fps = 'fps';
  static const String offset = 'offset';
}

class AppSettings extends ChangeNotifier {
  AppSettings({ServiceBridge? bridge}) : _bridge = bridge ?? ServiceBridge.instance;

  final ServiceBridge _bridge;

  bool _showPanel = true;
  bool _autoNoOverlay = false;
  int _fps = 60;
  int _offsetMs = 0;

  bool get showPanel => _showPanel;
  bool get autoNoOverlay => _autoNoOverlay;
  int get fps => _fps;
  int get offsetMs => _offsetMs;

  Future<void> load() async {
    final Map<Object?, Object?> values = await _bridge.loadSettings();
    _showPanel = values[SettingKeys.showPanel] as bool? ?? true;
    _autoNoOverlay = values[SettingKeys.autoNoOverlay] as bool? ?? false;
    _fps = (values[SettingKeys.fps] as num?)?.toInt() ?? 60;
    _offsetMs = (values[SettingKeys.offset] as num?)?.toInt() ?? 0;
    notifyListeners();
  }

  Future<void> setShowPanel(bool value) async {
    if (_showPanel == value) return;
    _showPanel = value;
    notifyListeners();
    await _bridge.saveSetting(SettingKeys.showPanel, value);
  }

  Future<void> setAutoNoOverlay(bool value) async {
    if (_autoNoOverlay == value) return;
    _autoNoOverlay = value;
    if (value) _showPanel = false;
    notifyListeners();
    await _bridge.saveSetting(SettingKeys.autoNoOverlay, value);
    if (value) await _bridge.saveSetting(SettingKeys.showPanel, false);
  }

  Future<void> setFps(int value) async {
    if (_fps == value) return;
    _fps = value;
    notifyListeners();
    await _bridge.saveSetting(SettingKeys.fps, value);
  }

  Future<void> setOffset(int value) async {
    final int clamped = value.clamp(-80, 80);
    if (_offsetMs == clamped) return;
    _offsetMs = clamped;
    notifyListeners();
    await _bridge.saveSetting(SettingKeys.offset, clamped);
  }

  /// 用户重新打开浮窗时，自动关掉「无浮窗连跳」，两者互斥。
  Future<void> enablePanel() async {
    if (_autoNoOverlay) await setAutoNoOverlay(false);
    if (!_showPanel) await setShowPanel(true);
  }
}
