import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'core/jump_controller.dart';
import 'core/settings.dart';
import 'screens/home_screen.dart';
import 'screens/overlay_screen.dart';
import 'ui/tokens.dart';

/// 首页：跟随系统深浅色，深色是默认的玻璃舞台。
class JumpAssistApp extends StatelessWidget {
  const JumpAssistApp({super.key});

  @override
  Widget build(BuildContext context) {
    final Brightness brightness = WidgetsBinding.instance.platformDispatcher.platformBrightness;
    final HyperColors colors = brightness == Brightness.dark ? HyperColors.dark : HyperColors.light;
    return HyperScope(
      colors: colors,
      child: MaterialApp(
        title: '跳一跳助手',
        debugShowCheckedModeBanner: false,
        theme: _theme(colors),
        home: const HomeScreen(),
      ),
    );
  }
}

/// 游戏内悬浮面板：透明窗口、固定深色，保证和游戏画面叠在一起时文字可读。
class JumpAssistOverlayApp extends StatelessWidget {
  const JumpAssistOverlayApp({
    super.key,
    required this.controller,
    required this.settings,
  });

  /// 由 [OverlayHost] 创建并共享：面板窗口只是「显示层」，识别循环在宿主里跑。
  final JumpController controller;
  final AppSettings settings;

  @override
  Widget build(BuildContext context) {
    const HyperColors colors = HyperColors.dark;
    return HyperScope(
      colors: colors,
      child: MaterialApp(
        debugShowCheckedModeBanner: false,
        theme: _theme(colors).copyWith(scaffoldBackgroundColor: Colors.transparent),
        home: OverlayScreen(controller: controller, settings: settings),
      ),
    );
  }
}

ThemeData _theme(HyperColors colors) {
  final ColorScheme scheme = ColorScheme.fromSeed(
    seedColor: colors.accent,
    brightness: colors.isDark ? Brightness.dark : Brightness.light,
  ).copyWith(surface: colors.ink, primary: colors.accent);
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: colors.ink,
    splashFactory: NoSplash.splashFactory,
    highlightColor: Colors.transparent,
    fontFamily: null,
    textTheme: const TextTheme().apply(
      bodyColor: colors.textPrimary,
      displayColor: colors.textPrimary,
    ),
    appBarTheme: const AppBarTheme(systemOverlayStyle: SystemUiOverlayStyle.light),
  );
}
