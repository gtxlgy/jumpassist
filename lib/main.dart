import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'app.dart';
import 'core/overlay_bootstrap.dart';
import 'ui/glass/glass_shader.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await GlassShader.load();
  SystemChrome.setSystemUIOverlayStyle(
    const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: Brightness.light,
      systemNavigationBarColor: Colors.transparent,
    ),
  );
  runApp(const JumpAssistApp());
}

/// 无障碍服务启动的第二个入口。
///
/// 这里**不能**直接 `runApp`：服务可能只跑无浮窗连跳，此时没有 FlutterView，
/// `runApp` 会抛 StateError。先起控制器，等悬浮窗挂好视图再挂界面。
@pragma('vm:entry-point')
void overlayMain() {
  WidgetsFlutterBinding.ensureInitialized();
  // 面板要等视图挂好才 runApp，这里先并行编译着色器。
  GlassShader.load();
  OverlayHost.instance.start();
}
