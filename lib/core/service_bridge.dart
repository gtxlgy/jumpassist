import 'dart:typed_data';

import 'package:flutter/services.dart';

/// 原生侧（Kotlin）暴露的通道。首页引擎和无障碍服务引擎各注册自己那一半方法。
class ServiceBridge {
  ServiceBridge._();

  static final ServiceBridge instance = ServiceBridge._();

  static const MethodChannel _channel = MethodChannel('com.gtxlgy.jumpassist/bridge');

  /// 服务是否已启用 + 是否已关闭电池优化。
  Future<ServiceStatus> status() async {
    try {
      final Map<Object?, Object?>? map =
          await _channel.invokeMethod<Map<Object?, Object?>>('service.status');
      return ServiceStatus(
        enabled: map?['enabled'] == true,
        batteryOptimized: map?['batteryOptimized'] == true,
        wechatForeground: map?['wechatForeground'] == true,
      );
    } on MissingPluginException {
      return const ServiceStatus(enabled: false, batteryOptimized: true, wechatForeground: false);
    }
  }

  Future<void> openAccessibilitySettings() =>
      _channel.invokeMethod<void>('service.openAccessibility');

  Future<void> openBatterySettings() => _channel.invokeMethod<void>('service.openBattery');

  Future<Map<Object?, Object?>> loadSettings() async {
    try {
      return await _channel.invokeMethod<Map<Object?, Object?>>('settings.load') ??
          <Object?, Object?>{};
    } on MissingPluginException {
      return <Object?, Object?>{};
    }
  }

  Future<void> saveSetting(String key, Object value) =>
      _channel.invokeMethod<void>('settings.save', <String, Object>{'key': key, 'value': value});

  /// 向无障碍服务要一帧画面（已缩放到 414 宽）。
  Future<CapturedFrame?> capture() async {
    try {
      final Map<Object?, Object?>? map =
          await _channel.invokeMethod<Map<Object?, Object?>>('vision.capture');
      if (map == null) return null;
      final Object? pixels = map['pixels'];
      if (pixels is! Int32List) return null;
      return CapturedFrame(
        width: (map['width'] as num).toInt(),
        height: (map['height'] as num).toInt(),
        pixels: pixels.buffer.asUint32List(pixels.offsetInBytes, pixels.length),
      );
    } on MissingPluginException {
      return null;
    } on PlatformException {
      return null;
    }
  }

  /// 派发一次长按；返回是否被系统接受。
  Future<bool> press(int milliseconds) async {
    try {
      return await _channel.invokeMethod<bool>('input.press', <String, Object>{
            'duration': milliseconds,
          }) ??
          false;
    } on MissingPluginException {
      return false;
    } on PlatformException {
      return false;
    }
  }

  Future<void> showMarkers({
    required double startX,
    required double startY,
    required double goalX,
    required double goalY,
    required int frameWidth,
    required int frameHeight,
  }) =>
      _channel.invokeMethod<void>('overlay.markers', <String, Object>{
        'startX': startX,
        'startY': startY,
        'goalX': goalX,
        'goalY': goalY,
        'frameWidth': frameWidth,
        'frameHeight': frameHeight,
      });

  Future<void> clearMarkers() => _channel.invokeMethod<void>('overlay.clearMarkers');

  Future<void> closePanel() => _channel.invokeMethod<void>('overlay.close');

  Future<void> openUrl(String url) =>
      _channel.invokeMethod<void>('app.openUrl', <String, Object>{'url': url});

  /// 注册来自服务的主动通知：
  /// - `foreground`：微信进入/离开前台；
  /// - `panel.attach`：悬浮窗里的 FlutterView 已挂好，可以 `runApp` 了
  ///   （无视图时 `runApp` 会抛 StateError，所以必须等这一声）。
  void listen({
    required void Function(bool wechatForeground) onForeground,
    void Function()? onPanelAttached,
  }) {
    _channel.setMethodCallHandler((MethodCall call) async {
      switch (call.method) {
        case 'foreground':
          onForeground(call.arguments == true);
        case 'panel.attach':
          onPanelAttached?.call();
      }
      return null;
    });
  }
}

class ServiceStatus {
  const ServiceStatus({
    required this.enabled,
    required this.batteryOptimized,
    required this.wechatForeground,
  });

  final bool enabled;
  final bool batteryOptimized;
  final bool wechatForeground;
}

class CapturedFrame {
  const CapturedFrame({required this.width, required this.height, required this.pixels});

  final int width;
  final int height;
  final Uint32List pixels;
}
