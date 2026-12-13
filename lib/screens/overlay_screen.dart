import 'package:flutter/material.dart';

import '../core/jump_controller.dart';
import '../core/native_core.dart';
import '../core/service_bridge.dart';
import '../core/settings.dart';
import '../ui/glass/liquid_glass.dart';
import '../ui/tokens.dart';

/// 游戏内悬浮面板：跑在无障碍服务持有的 Flutter 引擎里，窗口只占屏幕底部一小块。
class OverlayScreen extends StatefulWidget {
  const OverlayScreen({super.key, required this.controller, required this.settings});

  /// 识别循环与设置都由 [OverlayHost] 持有，这里只做显示。
  final JumpController controller;
  final AppSettings settings;

  @override
  State<OverlayScreen> createState() => _OverlayScreenState();
}

class _OverlayScreenState extends State<OverlayScreen> {
  final ServiceBridge _bridge = ServiceBridge.instance;
  JumpController get _controller => widget.controller;

  @override
  void initState() {
    super.initState();
    _controller.addListener(_onChanged);
  }

  void _onChanged() {
    if (mounted) setState(() {});
  }

  @override
  void dispose() {
    _controller.removeListener(_onChanged);
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    final JumpPlan? plan = _controller.plan;
    final bool running = _controller.running;

    return Material(
      color: Colors.transparent,
      child: Align(
        alignment: Alignment.bottomCenter,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(12, 0, 12, 18),
          child: LiquidGlass(
            radius: HyperRadius.card,
            blur: 30,
            padding: const EdgeInsets.fromLTRB(14, 12, 14, 14),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: <Widget>[
                Row(
                  children: <Widget>[
                    Container(
                      width: 8,
                      height: 8,
                      decoration: BoxDecoration(
                        shape: BoxShape.circle,
                        color: running ? colors.accent : colors.textTertiary,
                        boxShadow: running
                            ? <BoxShadow>[
                                BoxShadow(color: colors.accent.withAlpha(160), blurRadius: 10),
                              ]
                            : null,
                      ),
                    ),
                    const SizedBox(width: HyperSpace.x2),
                    Expanded(
                      child: Text(
                        _controller.status,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: HyperType.caption.copyWith(color: colors.textPrimary),
                      ),
                    ),
                    GestureDetector(
                      onTap: () => _bridge.closePanel(),
                      behavior: HitTestBehavior.opaque,
                      child: Padding(
                        padding: const EdgeInsets.all(6),
                        child: Icon(Icons.close_rounded, size: 16, color: colors.textTertiary),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: HyperSpace.x2),
                Row(
                  children: <Widget>[
                    Expanded(
                      child: _Metric(
                        label: '距离',
                        value: plan == null ? '—' : plan.distance.toStringAsFixed(1),
                        colors: colors,
                      ),
                    ),
                    const SizedBox(width: HyperSpace.x2),
                    Expanded(
                      child: _Metric(
                        label: '长按',
                        value: plan == null ? '—' : '${plan.durationMs} ms',
                        colors: colors,
                      ),
                    ),
                    const SizedBox(width: HyperSpace.x2),
                    Expanded(
                      child: _Metric(
                        label: '已跳',
                        value: '${_controller.jumps}',
                        colors: colors,
                      ),
                    ),
                    if (plan != null && plan.bonus != 0) ...<Widget>[
                      const SizedBox(width: HyperSpace.x2),
                      Expanded(
                        child: _Metric(
                          label: '加分台',
                          value: plan.bonusLabel,
                          colors: colors,
                          accent: true,
                        ),
                      ),
                    ],
                  ],
                ),
                const SizedBox(height: HyperSpace.x3),
                Row(
                  children: <Widget>[
                    Expanded(
                      child: _PanelAction(
                        label: '识别',
                        enabled: !running,
                        onTap: _controller.preview,
                      ),
                    ),
                    const SizedBox(width: HyperSpace.x2),
                    Expanded(
                      child: _PanelAction(
                        label: '跳一次',
                        enabled: !running,
                        accent: true,
                        onTap: () => _controller.start(AssistMode.single),
                      ),
                    ),
                    const SizedBox(width: HyperSpace.x2),
                    Expanded(
                      child: _PanelAction(
                        label: '连跳',
                        enabled: !running,
                        accent: true,
                        onTap: () => _controller.start(AssistMode.continuous),
                      ),
                    ),
                    const SizedBox(width: HyperSpace.x2),
                    Expanded(
                      child: _PanelAction(
                        label: '停止',
                        enabled: running,
                        danger: true,
                        onTap: () => _controller.stop('已停止'),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _Metric extends StatelessWidget {
  const _Metric({
    required this.label,
    required this.value,
    required this.colors,
    this.accent = false,
  });

  final String label;
  final String value;
  final HyperColors colors;
  final bool accent;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
        decoration: BoxDecoration(
          color: colors.textTertiary.withAlpha(colors.isDark ? 24 : 18),
          borderRadius: BorderRadius.circular(HyperRadius.chip),
          border: Border.all(color: colors.glassBorder.withAlpha(40), width: 1),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            Text(
              label,
              style: HyperType.caption.copyWith(
                fontSize: 10.5,
                color: colors.textTertiary,
                height: 1.1,
              ),
            ),
            const SizedBox(height: 2),
            Text(
              value,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: HyperType.label.copyWith(
                color: accent ? colors.accent : colors.textPrimary,
                fontWeight: FontWeight.w700,
              ),
            ),
          ],
      ),
    );
  }
}

class _PanelAction extends StatefulWidget {
  const _PanelAction({
    required this.label,
    required this.onTap,
    required this.enabled,
    this.accent = false,
    this.danger = false,
  });

  final String label;
  final VoidCallback onTap;
  final bool enabled;
  final bool accent;
  final bool danger;

  @override
  State<_PanelAction> createState() => _PanelActionState();
}

class _PanelActionState extends State<_PanelAction> {
  bool _pressed = false;

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    final Color background = widget.accent
        ? colors.accent
        : widget.danger
            ? colors.danger.withAlpha(40)
            : colors.glassBase;
    final Color foreground = widget.accent
        ? const Color(0xFF04211B)
        : widget.danger
            ? colors.danger
            : colors.textPrimary;

    return AnimatedScale(
      scale: _pressed ? 0.95 : 1,
      duration: HyperMotion.fast,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTapDown: widget.enabled ? (_) => setState(() => _pressed = true) : null,
        onTapUp: widget.enabled ? (_) => setState(() => _pressed = false) : null,
        onTapCancel: widget.enabled ? () => setState(() => _pressed = false) : null,
        onTap: widget.enabled ? widget.onTap : null,
        child: AnimatedOpacity(
          opacity: widget.enabled ? 1 : 0.38,
          duration: HyperMotion.fast,
          child: Container(
            height: 46,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              color: background,
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: colors.glassBorder.withAlpha(60), width: 1),
            ),
            child: Text(
              widget.label,
              style: HyperType.label.copyWith(color: foreground, fontSize: 13.5),
            ),
          ),
        ),
      ),
    );
  }
}
