import 'package:flutter/widgets.dart';

/// 间距：HyperOS 的 4pt 网格。
abstract final class HyperSpace {
  static const double x1 = 4;
  static const double x2 = 8;
  static const double x3 = 12;
  static const double x4 = 16;
  static const double x5 = 20;
  static const double x6 = 24;
  static const double x8 = 32;
  static const double x10 = 40;
}

/// 圆角：大圆角是 HyperOS 最显眼的轮廓特征。
abstract final class HyperRadius {
  static const double hero = 32;
  static const double card = 28;
  static const double tile = 18;
  static const double chip = 14;
  static const double pill = 999;
}

/// 动效：系统曲线偏「快进慢出」，几乎没有回弹。
abstract final class HyperMotion {
  static const Duration fast = Duration(milliseconds: 140);
  static const Duration base = Duration(milliseconds: 260);
  static const Duration slow = Duration(milliseconds: 420);
  static const Curve standard = Cubic(0.2, 0.0, 0.0, 1.0);
  static const Curve enter = Cubic(0.05, 0.7, 0.1, 1.0);
}

/// 一套 HyperOS 风格的色板。深色是玻璃质感的默认舞台，浅色跟随系统。
@immutable
class HyperColors {
  const HyperColors({
    required this.ink,
    required this.inkDeep,
    required this.textPrimary,
    required this.textSecondary,
    required this.textTertiary,
    required this.accent,
    required this.accentDeep,
    required this.warm,
    required this.danger,
    required this.ok,
    required this.glassTint,
    required this.glassHighlight,
    required this.glassBorder,
    required this.isDark,
  });

  final Color ink;
  final Color inkDeep;
  final Color textPrimary;
  final Color textSecondary;
  final Color textTertiary;
  final Color accent;
  final Color accentDeep;
  final Color warm;
  final Color danger;
  final Color ok;
  final Color glassTint;
  final Color glassHighlight;
  final Color glassBorder;
  final bool isDark;

  static const HyperColors dark = HyperColors(
    ink: Color(0xFF08110F),
    inkDeep: Color(0xFF040B09),
    textPrimary: Color(0xFFF3F8F6),
    textSecondary: Color(0xB8F3F8F6),
    textTertiary: Color(0x7AF3F8F6),
    accent: Color(0xFF19D3AE),
    accentDeep: Color(0xFF0B6B5B),
    warm: Color(0xFFFFB35C),
    danger: Color(0xFFFF6B5E),
    ok: Color(0xFF5BE08A),
    glassTint: Color(0xFFFFFFFF),
    glassHighlight: Color(0xFFFFFFFF),
    glassBorder: Color(0x33FFFFFF),
    isDark: true,
  );

  static const HyperColors light = HyperColors(
    ink: Color(0xFFF2F6F4),
    inkDeep: Color(0xFFE2EAE5),
    textPrimary: Color(0xFF0E1B18),
    textSecondary: Color(0x99101F1B),
    textTertiary: Color(0x66101F1B),
    accent: Color(0xFF0E9E83),
    accentDeep: Color(0xFF0A6B5A),
    warm: Color(0xFFC9781E),
    danger: Color(0xFFD2453A),
    ok: Color(0xFF1F9D57),
    glassTint: Color(0xFFFFFFFF),
    glassHighlight: Color(0xFFFFFFFF),
    glassBorder: Color(0x1F0E1B18),
    isDark: false,
  );

  /// 玻璃底色：深色模式用极淡的白，浅色模式用更实的白。
  Color get glassBase => isDark ? const Color(0x12FFFFFF) : const Color(0x8CFFFFFF);

  /// 强调色的低透明度衬底，用在图标底、标签底。
  Color get accentWash => accent.withAlpha(isDark ? 38 : 24);
}

/// 把色板放进树里，切换深浅色只需要换这一个节点。
class HyperScope extends InheritedWidget {
  const HyperScope({super.key, required this.colors, required super.child});

  final HyperColors colors;

  static HyperColors of(BuildContext context) {
    final scope = context.dependOnInheritedWidgetOfExactType<HyperScope>();
    return scope?.colors ?? HyperColors.dark;
  }

  @override
  bool updateShouldNotify(HyperScope oldWidget) => oldWidget.colors != colors;
}

/// 文案层级：字重和字号一起决定层级，不靠颜色堆叠。
abstract final class HyperType {
  static const TextStyle display = TextStyle(
    fontSize: 30,
    height: 1.15,
    fontWeight: FontWeight.w700,
    letterSpacing: -0.8,
  );
  static const TextStyle title = TextStyle(
    fontSize: 19,
    height: 1.3,
    fontWeight: FontWeight.w600,
    letterSpacing: -0.3,
  );
  static const TextStyle subtitle = TextStyle(
    fontSize: 15,
    height: 1.35,
    fontWeight: FontWeight.w600,
    letterSpacing: -0.1,
  );
  static const TextStyle body = TextStyle(
    fontSize: 14.5,
    height: 1.5,
    fontWeight: FontWeight.w400,
  );
  static const TextStyle caption = TextStyle(
    fontSize: 12.5,
    height: 1.4,
    fontWeight: FontWeight.w500,
  );
  static const TextStyle label = TextStyle(
    fontSize: 13,
    height: 1.2,
    fontWeight: FontWeight.w600,
    letterSpacing: 0.2,
  );
  static const TextStyle metric = TextStyle(
    fontSize: 22,
    height: 1.1,
    fontWeight: FontWeight.w700,
    letterSpacing: -0.6,
    fontFeatures: <FontFeature>[FontFeature.tabularFigures()],
  );
}
