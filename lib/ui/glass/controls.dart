import 'package:flutter/material.dart';

import '../tokens.dart';

enum LiquidButtonStyle { primary, neutral, danger, ghost }

/// 玻璃按钮：按下缩放 0.965 + 轻微亮度变化，和 HyperOS 的按压反馈一致。
class LiquidButton extends StatefulWidget {
  const LiquidButton({
    super.key,
    required this.label,
    this.icon,
    this.onPressed,
    this.style = LiquidButtonStyle.neutral,
    this.height = 52,
    this.expand = true,
  });

  final String label;
  final IconData? icon;
  final VoidCallback? onPressed;
  final LiquidButtonStyle style;
  final double height;
  final bool expand;

  @override
  State<LiquidButton> createState() => _LiquidButtonState();
}

class _LiquidButtonState extends State<LiquidButton> {
  bool _pressed = false;

  void _setPressed(bool value) {
    if (_pressed != value) setState(() => _pressed = value);
  }

  @override
  Widget build(BuildContext context) {
    final colors = HyperScope.of(context);
    final enabled = widget.onPressed != null;

    final (List<Color> gradient, Color foreground, Color? border) = switch (widget.style) {
      LiquidButtonStyle.primary => (
          <Color>[colors.accent, colors.accentDeep],
          colors.isDark ? const Color(0xFF04211B) : Colors.white,
          null,
        ),
      LiquidButtonStyle.neutral => (
          <Color>[
            colors.glassTint.withAlpha(colors.isDark ? 26 : 150),
            colors.glassTint.withAlpha(colors.isDark ? 10 : 110),
          ],
          colors.textPrimary,
          colors.glassBorder,
        ),
      LiquidButtonStyle.danger => (
          <Color>[colors.danger.withAlpha(44), colors.danger.withAlpha(20)],
          colors.danger,
          colors.danger.withAlpha(70),
        ),
      LiquidButtonStyle.ghost => (
          <Color>[Colors.transparent, Colors.transparent],
          colors.textSecondary,
          null,
        ),
    };

    return AnimatedScale(
      scale: _pressed ? 0.965 : 1,
      duration: HyperMotion.fast,
      curve: HyperMotion.standard,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTapDown: enabled ? (_) => _setPressed(true) : null,
        onTapUp: enabled ? (_) => _setPressed(false) : null,
        onTapCancel: enabled ? () => _setPressed(false) : null,
        onTap: widget.onPressed,
        child: AnimatedOpacity(
          opacity: enabled ? 1 : 0.42,
          duration: HyperMotion.fast,
          child: AnimatedContainer(
            duration: HyperMotion.fast,
            height: widget.height,
            width: widget.expand ? double.infinity : null,
            padding: const EdgeInsets.symmetric(horizontal: HyperSpace.x5),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(widget.height / 2),
              gradient: LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: gradient,
              ),
              border: border == null ? null : Border.all(color: border, width: 1),
              boxShadow: widget.style == LiquidButtonStyle.primary
                  ? <BoxShadow>[
                      BoxShadow(
                        color: colors.accent.withAlpha(_pressed ? 46 : 84),
                        blurRadius: _pressed ? 18 : 30,
                        spreadRadius: -8,
                        offset: const Offset(0, 10),
                      ),
                    ]
                  : null,
            ),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              mainAxisSize: MainAxisSize.min,
              children: <Widget>[
                if (widget.icon != null) ...<Widget>[
                  Icon(widget.icon, size: 18, color: foreground),
                  const SizedBox(width: HyperSpace.x2),
                ],
                widget.expand
                    ? Flexible(
                        child: Text(
                          widget.label,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: HyperType.subtitle.copyWith(color: foreground),
                        ),
                      )
                    : Text(
                        widget.label,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: HyperType.subtitle.copyWith(color: foreground),
                      ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// HyperOS 开关：胶囊轨道 + 会随状态变色的圆形滑块。
class LiquidToggle extends StatelessWidget {
  const LiquidToggle({
    super.key,
    required this.value,
    this.onChanged,
    this.width = 50,
    this.height = 30,
  });

  final bool value;
  final ValueChanged<bool>? onChanged;
  final double width;
  final double height;

  @override
  Widget build(BuildContext context) {
    final colors = HyperScope.of(context);
    final enabled = onChanged != null;
    final thumb = height - 6;
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: enabled ? () => onChanged!(!value) : null,
      child: AnimatedOpacity(
        opacity: enabled ? 1 : 0.4,
        duration: HyperMotion.fast,
        child: AnimatedContainer(
          duration: HyperMotion.base,
          curve: HyperMotion.standard,
          width: width,
          height: height,
          padding: const EdgeInsets.all(3),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(height / 2),
            color: value ? colors.accent : colors.textTertiary.withAlpha(48),
            boxShadow: value
                ? <BoxShadow>[
                    BoxShadow(color: colors.accent.withAlpha(70), blurRadius: 16, spreadRadius: -4),
                  ]
                : null,
          ),
          child: AnimatedAlign(
            duration: HyperMotion.base,
            curve: HyperMotion.standard,
            alignment: value ? Alignment.centerRight : Alignment.centerLeft,
            child: Container(
              width: thumb,
              height: thumb,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: value ? colors.ink : colors.textPrimary,
                boxShadow: <BoxShadow>[
                  BoxShadow(color: Colors.black.withAlpha(40), blurRadius: 6, offset: const Offset(0, 2)),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// 玻璃滑杆：粗轨道 + 渐变填充 + 大滑块，数值精度按 `divisions` 吸附。
class LiquidSlider extends StatelessWidget {
  const LiquidSlider({
    super.key,
    required this.value,
    required this.onChanged,
    this.min = 0,
    this.max = 1,
    this.divisions,
  });

  final double value;
  final ValueChanged<double>? onChanged;
  final double min;
  final double max;
  final int? divisions;

  static const double _trackHeight = 16;
  static const double _thumbSize = 28;

  void _emit(double localX, double width) {
    final usable = width - _thumbSize;
    if (usable <= 0) return;
    final t = ((localX - _thumbSize / 2) / usable).clamp(0.0, 1.0);
    var next = min + t * (max - min);
    if (divisions != null) {
      final step = (max - min) / divisions!;
      next = (next / step).round() * step;
    }
    onChanged?.call(next.clamp(min, max));
  }

  @override
  Widget build(BuildContext context) {
    final colors = HyperScope.of(context);
    final enabled = onChanged != null;
    final t = max > min ? ((value - min) / (max - min)).clamp(0.0, 1.0) : 0.0;

    return LayoutBuilder(
      builder: (BuildContext context, BoxConstraints constraints) {
        final width = constraints.maxWidth;
        final filled = _thumbSize / 2 + t * (width - _thumbSize);
        return GestureDetector(
          behavior: HitTestBehavior.opaque,
          onTapDown: enabled ? (d) => _emit(d.localPosition.dx, width) : null,
          onHorizontalDragStart: enabled ? (d) => _emit(d.localPosition.dx, width) : null,
          onHorizontalDragUpdate: enabled ? (d) => _emit(d.localPosition.dx, width) : null,
          child: SizedBox(
            height: 44,
            child: Stack(
              alignment: Alignment.centerLeft,
              children: <Widget>[
                Positioned(
                  left: 0,
                  right: 0,
                  child: Container(
                    height: _trackHeight,
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(_trackHeight / 2),
                      color: colors.textTertiary.withAlpha(colors.isDark ? 40 : 32),
                      border: Border.all(color: colors.glassBorder, width: 1),
                    ),
                  ),
                ),
                Positioned(
                  left: 0,
                  width: filled,
                  child: AnimatedContainer(
                    duration: HyperMotion.fast,
                    height: _trackHeight,
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(_trackHeight / 2),
                      gradient: LinearGradient(
                        colors: <Color>[colors.accentDeep, colors.accent],
                      ),
                    ),
                  ),
                ),
                AnimatedPositioned(
                  duration: HyperMotion.fast,
                  curve: HyperMotion.standard,
                  left: (filled - _thumbSize / 2).clamp(0.0, width - _thumbSize),
                  child: Container(
                    width: _thumbSize,
                    height: _thumbSize,
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      color: colors.isDark ? const Color(0xFFF3F8F6) : Colors.white,
                      boxShadow: <BoxShadow>[
                        BoxShadow(color: Colors.black.withAlpha(70), blurRadius: 12, offset: const Offset(0, 4)),
                        BoxShadow(color: colors.accent.withAlpha(enabled ? 90 : 0), blurRadius: 14, spreadRadius: 1),
                      ],
                    ),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }
}

/// 分段选择器：滑块在选项之间平移，符合 HyperOS 控制中心的分段控件。
class LiquidSegmented<T> extends StatelessWidget {
  const LiquidSegmented({
    super.key,
    required this.values,
    required this.selected,
    required this.labelBuilder,
    required this.onChanged,
    this.height = 44,
  });

  final List<T> values;
  final T selected;
  final Widget Function(BuildContext context, T value, bool selected) labelBuilder;
  final ValueChanged<T>? onChanged;
  final double height;

  @override
  Widget build(BuildContext context) {
    final colors = HyperScope.of(context);
    final index = values.indexOf(selected);
    final alignment = values.length <= 1 ? 0.0 : -1 + 2 * index / (values.length - 1);

    return LayoutBuilder(
      builder: (BuildContext context, BoxConstraints constraints) {
        final itemWidth = constraints.maxWidth / values.length;
        return SizedBox(
          height: height,
          child: Stack(
            children: <Widget>[
              Container(
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(height / 2),
                  color: colors.textTertiary.withAlpha(colors.isDark ? 34 : 26),
                  border: Border.all(color: colors.glassBorder, width: 1),
                ),
              ),
              AnimatedAlign(
                duration: HyperMotion.base,
                curve: HyperMotion.standard,
                alignment: Alignment(alignment, 0),
                child: Container(
                  width: itemWidth - 6,
                  height: height - 8,
                  margin: const EdgeInsets.symmetric(horizontal: 3),
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(height / 2),
                    gradient: LinearGradient(
                      begin: Alignment.topCenter,
                      end: Alignment.bottomCenter,
                      colors: <Color>[colors.accent, colors.accentDeep],
                    ),
                    boxShadow: <BoxShadow>[
                      BoxShadow(color: colors.accent.withAlpha(90), blurRadius: 18, spreadRadius: -6),
                    ],
                  ),
                ),
              ),
              Row(
                children: <Widget>[
                  for (final value in values)
                    Expanded(
                      child: GestureDetector(
                        behavior: HitTestBehavior.opaque,
                        onTap: onChanged == null ? null : () => onChanged!(value),
                        child: Center(
                          child: labelBuilder(context, value, value == selected),
                        ),
                      ),
                    ),
                ],
              ),
            ],
          ),
        );
      },
    );
  }
}
