import 'package:flutter/widgets.dart';

import '../app.dart';
import 'jump_controller.dart';
import 'native_core.dart';
import 'service_bridge.dart';
import 'settings.dart';

/// 无障碍服务里那个 Flutter 引擎的「无界面启动器」。
///
/// 服务可能只是要跑「无浮窗连跳」，这时根本没有视图，`runApp` 会直接抛
/// `StateError: The app requested a view...`。所以这里先只把控制器和通道跑起来，
/// 等服务的悬浮窗把 FlutterView 挂好、发来 `panel.attach` 之后才真正 `runApp`。
class OverlayHost {
  OverlayHost._();

  static final OverlayHost instance = OverlayHost._();

  final AppSettings settings = AppSettings();
  late final JumpController controller = JumpController(
    settings: settings,
    nativeCore: NativeCore.load(),
  );

  bool _mounted = false;

  Future<void> start() async {
    ServiceBridge.instance.listen(
      onForeground: controller.onForeground,
      onPanelAttached: _mount,
    );
    await settings.load();
    // 引擎可能比「微信已在前台」晚一步起来，主动补一次状态。
    final ServiceStatus status = await ServiceBridge.instance.status();
    if (status.wechatForeground && settings.autoNoOverlay) {
      await controller.onForeground(true);
    }
  }

  void _mount() {
    if (_mounted) return;
    _mounted = true;
    runApp(JumpAssistOverlayApp(controller: controller, settings: settings));
  }
}
