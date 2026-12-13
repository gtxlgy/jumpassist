import 'dart:ui' as ui;

import 'package:flutter/foundation.dart';

/// 用 Impeller 片元着色器给玻璃做「真折射」。
///
/// `ui.ImageFilter.shader` 只支持 Impeller，且要求：
/// 第一个 uniform 是 vec2（引擎填纹理尺寸）、至少一个 sampler（引擎填滤镜输入）。
/// 所以这里只设置后面两个 uniform：圆角半径和折射宽度。
///
/// 任何一步失败（非 Impeller、着色器编译失败、资源缺失）都返回 null，
/// 调用方退回高斯模糊，界面不会因此崩掉。
class GlassShader {
  GlassShader._(this._program);

  final ui.FragmentProgram _program;

  static GlassShader? _instance;

  static bool get available => _instance != null;

  static Future<void> load() async {
    if (_instance != null) return;
    if (!ui.ImageFilter.isShaderFilterSupported) return;
    try {
      final ui.FragmentProgram program =
          await ui.FragmentProgram.fromAsset('shaders/liquid_glass.frag');
      _instance = GlassShader._(program);
    } catch (error) {
      debugPrint('液体玻璃着色器不可用，退回高斯模糊：$error');
    }
  }

  /// 圆角半径与折射宽度用设备像素（着色器跑在纹理坐标里）。
  static ui.ImageFilter? filter({
    required double radiusPx,
    required double bendPx,
    required double blurSigma,
  }) {
    final GlassShader? instance = _instance;
    if (instance == null || !ui.ImageFilter.isShaderFilterSupported) return null;
    try {
      final ui.FragmentShader shader = instance._program.fragmentShader();
      shader.setFloat(2, radiusPx);
      shader.setFloat(3, bendPx);
      final ui.ImageFilter refraction =
          ui.ImageFilter.shader(shader, filterQuality: ui.FilterQuality.medium);
      return ui.ImageFilter.compose(
        outer: refraction,
        inner: ui.ImageFilter.blur(sigmaX: blurSigma, sigmaY: blurSigma),
      );
    } catch (error) {
      return null;
    }
  }
}
