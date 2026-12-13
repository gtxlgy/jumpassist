import 'dart:ui' as ui;

import 'package:flutter/material.dart';

import '../tokens.dart';
import 'glass_shader.dart';

/// kyant「Liquid Glass」的 Flutter 复刻：背景模糊 + 双向渐变底色 + 方向性描边 + 顶部反光。
///
/// 参数顺序与 `com.kwant.backdrop` 的 `LiquidGlass` 对齐（模糊半径、着色、描边强度），
/// 只是把 Compose 的 `RenderEffect` 换成了 Flutter 的 `BackdropFilter`。
class LiquidGlass extends StatelessWidget {
  const LiquidGlass({
    super.key,
    required this.child,
    this.radius = HyperRadius.card,
    this.blur = 26,
    this.padding = EdgeInsets.zero,
    this.strength = 1,
    this.tint,
    this.glow,
    this.showBorder = true,
    this.showHighlight = true,
  });

  final Widget child;
  final double radius;
  final double blur;
  final EdgeInsetsGeometry padding;
  final double strength;

  /// 着色玻璃（主色卡片、危险操作）用；为空时是中性玻璃。
  final Color? tint;
  final Color? glow;
  final bool showBorder;
  final bool showHighlight;

  @override
  Widget build(BuildContext context) {
    final colors = HyperScope.of(context);
    final borderRadius = BorderRadius.circular(radius);
    final base = tint == null ? colors.glassBase : Color.alphaBlend(colors.glassBase, tint!.withAlpha(46));
    // 有 Impeller 就走「模糊 + 折射」的着色器：玻璃边缘真的会把背景折一下。
    final double dpr = MediaQuery.devicePixelRatioOf(context);
    final ui.ImageFilter filter = GlassShader.filter(
          radiusPx: radius * dpr,
          bendPx: blur * 0.55 * dpr,
          blurSigma: blur,
        ) ??
        ui.ImageFilter.blur(sigmaX: blur, sigmaY: blur);

    return DecoratedBox(
      decoration: BoxDecoration(
        borderRadius: borderRadius,
        boxShadow: <BoxShadow>[
          if (glow != null)
            BoxShadow(color: glow!.withAlpha(64), blurRadius: 42, spreadRadius: -10, offset: const Offset(0, 16)),
          BoxShadow(color: Colors.black.withAlpha(colors.isDark ? 90 : 18), blurRadius: 26, spreadRadius: -14, offset: const Offset(0, 10)),
        ],
      ),
      child: ClipRRect(
        borderRadius: borderRadius,
        child: BackdropFilter(
          filter: filter,
          child: CustomPaint(
            painter: _GlassPainter(
              radius: radius,
              fill: base,
              tint: tint ?? colors.glassTint,
              highlight: colors.glassHighlight,
              showBorder: showBorder,
              showHighlight: showHighlight,
              strength: strength,
              isDark: colors.isDark,
            ),
            child: Padding(padding: padding, child: child),
          ),
        ),
      ),
    );
  }
}

class _GlassPainter extends CustomPainter {
  const _GlassPainter({
    required this.radius,
    required this.fill,
    required this.tint,
    required this.highlight,
    required this.showBorder,
    required this.showHighlight,
    required this.strength,
    required this.isDark,
  });

  final double radius;
  final Color fill;
  final Color tint;
  final Color highlight;
  final bool showBorder;
  final bool showHighlight;
  final double strength;
  final bool isDark;

  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    final rrect = RRect.fromRectAndRadius(rect, Radius.circular(radius));

    // 1. 底色：左上略亮、右下略暗，玻璃才有厚度。
    final body = Paint()
      ..shader = LinearGradient(
        begin: Alignment.topLeft,
        end: Alignment.bottomRight,
        colors: <Color>[
          fill,
          Color.alphaBlend(tint.withAlpha((26 * strength).round()), fill),
        ],
      ).createShader(rect);
    canvas.drawRRect(rrect, body);

    // 2. 顶部反光：真实玻璃的镜面反射集中在靠上的一段。
    if (showHighlight) {
      final shine = Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: <Color>[
            highlight.withAlpha(isDark ? 26 : 90),
            highlight.withAlpha(0),
          ],
          stops: const <double>[0, 0.62],
        ).createShader(rect);
      canvas.drawRRect(rrect, shine);
    }

    // 3. 描边：左上最亮、右下回亮，模拟光线绕过玻璃边缘的折射。
    if (showBorder) {
      final stroke = Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1
        ..shader = LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[
            highlight.withAlpha(isDark ? 110 : 200),
            highlight.withAlpha(isDark ? 18 : 60),
            highlight.withAlpha(isDark ? 64 : 140),
          ],
          stops: const <double>[0, 0.55, 1],
        ).createShader(rect);
      canvas.drawRRect(rrect.deflate(0.5), stroke);
    }
  }

  @override
  bool shouldRepaint(_GlassPainter oldDelegate) =>
      oldDelegate.fill != fill ||
      oldDelegate.tint != tint ||
      oldDelegate.radius != radius ||
      oldDelegate.isDark != isDark;
}

/// 页面背景：深色渐变 + 两团环境光。玻璃面板需要「背后有东西」才显得通透。
class GlassScaffold extends StatelessWidget {
  const GlassScaffold({super.key, required this.child, this.bottomPadding = 0});

  final Widget child;
  final double bottomPadding;

  @override
  Widget build(BuildContext context) {
    final colors = HyperScope.of(context);
    return Scaffold(
      backgroundColor: colors.ink,
      body: Stack(
        children: <Widget>[
          Positioned.fill(
            child: CustomPaint(painter: _AmbientPainter(colors)),
          ),
          Positioned.fill(
            child: SafeArea(
              bottom: false,
              child: Padding(
                padding: EdgeInsets.only(bottom: bottomPadding),
                child: child,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _AmbientPainter extends CustomPainter {
  const _AmbientPainter(this.colors);

  final HyperColors colors;

  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    canvas.drawRect(
      rect,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomCenter,
          colors: <Color>[colors.ink, colors.inkDeep],
        ).createShader(rect),
    );

    void halo(Offset center, double radius, Color color, double opacity) {
      final paint = Paint()
        ..shader = RadialGradient(
          colors: <Color>[color.withAlpha((255 * opacity).round()), color.withAlpha(0)],
        ).createShader(Rect.fromCircle(center: center, radius: radius));
      canvas.drawCircle(center, radius, paint);
    }

    halo(Offset(size.width * 0.9, size.height * 0.04), size.width * 0.72,
        colors.accent, colors.isDark ? 0.16 : 0.10);
    halo(Offset(size.width * 0.02, size.height * 0.72), size.width * 0.85,
        colors.warm, colors.isDark ? 0.09 : 0.07);
    halo(Offset(size.width * 0.5, size.height * 1.02), size.width * 0.9,
        colors.accentDeep, colors.isDark ? 0.20 : 0.08);
  }

  @override
  bool shouldRepaint(_AmbientPainter oldDelegate) => oldDelegate.colors != colors;
}
