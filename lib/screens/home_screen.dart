import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../core/native_core.dart';
import '../core/service_bridge.dart';
import '../core/settings.dart';
import '../ui/glass/controls.dart';
import '../ui/glass/liquid_glass.dart';
import '../ui/tokens.dart';

/// 首页：一屏之内交代「能不能跑、怎么跑、怎么调」。
class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  final AppSettings _settings = AppSettings();
  final ServiceBridge _bridge = ServiceBridge.instance;

  ServiceStatus _status =
      const ServiceStatus(enabled: false, batteryOptimized: true, wechatForeground: false);
  NativeCore? _core;
  List<double> _curve = const <double>[];
  bool _checking = true;

  @override
  void initState() {
    super.initState();
    _core = NativeCore.load();
    _settings.addListener(_onSettings);
    _settings.load();
    _refresh();
    _rebuildCurve();
  }

  @override
  void dispose() {
    _settings.removeListener(_onSettings);
    _settings.dispose();
    super.dispose();
  }

  void _onSettings() {
    if (mounted) setState(() {});
    _rebuildCurve();
  }

  void _rebuildCurve() {
    final NativeCore? core = _core;
    if (core == null) return;
    final List<double> values = <double>[];
    for (int ms = 100; ms <= 1700; ms += 40) {
      values.add(core.distanceAt(ms, _settings.fps) * 12.2667);
    }
    setState(() => _curve = values);
  }

  Future<void> _refresh() async {
    setState(() => _checking = true);
    final ServiceStatus status = await _bridge.status();
    if (!mounted) return;
    setState(() {
      _status = status;
      _checking = false;
    });
  }

  Future<void> _togglePanel(bool value) => _settings.setShowPanel(value);

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    return GlassScaffold(
      child: RefreshIndicator(
        color: colors.accent,
        backgroundColor: colors.ink,
        onRefresh: _refresh,
        child: ListView(
          padding: const EdgeInsets.fromLTRB(
            HyperSpace.x5,
            HyperSpace.x3,
            HyperSpace.x5,
            HyperSpace.x10,
          ),
          children: <Widget>[
            _Header(colors: colors),
            const SizedBox(height: HyperSpace.x6),
            _ServiceCard(
              status: _status,
              checking: _checking,
              onAuthorize: () async {
                await _bridge.openAccessibilitySettings();
              },
              onBattery: _bridge.openBatterySettings,
              onRefresh: _refresh,
            ),
            const SizedBox(height: HyperSpace.x4),
            _ModesCard(
              settings: _settings,
              onPanelChanged: _togglePanel,
              autoMode: _settings.autoNoOverlay,
            ),
            const SizedBox(height: HyperSpace.x4),
            _CalibrationCard(
              settings: _settings,
              curve: _curve,
              nativeAvailable: _core != null,
            ),
            const SizedBox(height: HyperSpace.x4),
            const _StepsCard(),
            const SizedBox(height: HyperSpace.x6),
            _Footer(
              onLink: (String url) => _bridge.openUrl(url),
            ),
          ],
        ),
      ),
    );
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.colors});

  final HyperColors colors;

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.center,
      children: <Widget>[
        LiquidGlass(
          radius: HyperRadius.tile,
          blur: 18,
          padding: const EdgeInsets.all(10),
          tint: colors.accent,
          glow: colors.accent.withAlpha(70),
          child: SizedBox(
            width: 34,
            height: 34,
            child: CustomPaint(painter: _PawnPainter(colors.accent)),
          ),
        ),
        const SizedBox(width: HyperSpace.x4),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              Text(
                '跳一跳助手',
                style: HyperType.display.copyWith(color: colors.textPrimary, fontSize: 26),
              ),
              const SizedBox(height: 3),
              Text(
                '识别棋子脚点 · 下一块台面中心',
                style: HyperType.caption.copyWith(color: colors.textTertiary),
              ),
            ],
          ),
        ),
        const SizedBox(width: HyperSpace.x2),
        _Pill(text: 'v1.3', colors: colors),
      ],
    );
  }
}

/// 极简棋子图标：球 + 梯形身体，和游戏里那颗默认棋子同形。
class _PawnPainter extends CustomPainter {
  const _PawnPainter(this.color);

  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    final double w = size.width;
    final double h = size.height;
    final Paint fill = Paint()..color = color;
    canvas.drawCircle(Offset(w * 0.5, h * 0.3), w * 0.19, fill);
    final Path body = Path()
      ..moveTo(w * 0.38, h * 0.5)
      ..lineTo(w * 0.62, h * 0.5)
      ..lineTo(w * 0.7, h * 0.86)
      ..lineTo(w * 0.3, h * 0.86)
      ..close();
    canvas.drawPath(body, fill..color = color.withAlpha(210));
    canvas.drawRRect(
      RRect.fromRectAndRadius(
        Rect.fromLTWH(w * 0.26, h * 0.86, w * 0.48, h * 0.08),
        Radius.circular(h * 0.04),
      ),
      fill..color = color.withAlpha(160),
    );
  }

  @override
  bool shouldRepaint(_PawnPainter oldDelegate) => oldDelegate.color != color;
}

class _Pill extends StatelessWidget {
  const _Pill({required this.text, required this.colors, this.accent = false});

  final String text;
  final HyperColors colors;
  final bool accent;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(
        color: accent ? colors.accentWash : colors.glassBase,
        borderRadius: BorderRadius.circular(HyperRadius.pill),
        border: Border.all(color: colors.glassBorder, width: 1),
      ),
      child: Text(
        text,
        style: HyperType.caption.copyWith(
          color: accent ? colors.accent : colors.textSecondary,
          fontWeight: FontWeight.w600,
        ),
      ),
    );
  }
}

class _ServiceCard extends StatelessWidget {
  const _ServiceCard({
    required this.status,
    required this.checking,
    required this.onAuthorize,
    required this.onBattery,
    required this.onRefresh,
  });

  final ServiceStatus status;
  final bool checking;
  final VoidCallback onAuthorize;
  final VoidCallback onBattery;
  final Future<void> Function() onRefresh;

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    final bool active = status.enabled;
    return LiquidGlass(
      radius: HyperRadius.hero,
      padding: const EdgeInsets.fromLTRB(20, 20, 20, 18),
      tint: active ? colors.accent : null,
      glow: active ? colors.accent.withAlpha(90) : const Color(0x00000000),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Row(
            children: <Widget>[
              _StatusDot(active: active, colors: colors),
              const SizedBox(width: HyperSpace.x3),
              Expanded(
                child: Text(
                  active ? '无障碍服务已启用' : '等待启用无障碍服务',
                  style: HyperType.title.copyWith(color: colors.textPrimary),
                ),
              ),
              _Pill(
                text: checking ? '检测中' : (active ? '已就绪' : '未授权'),
                colors: colors,
                accent: active,
              ),
            ],
          ),
          const SizedBox(height: HyperSpace.x2),
          Text(
            '微信全屏时接管识别与长按。截图只在本机内存里处理，应用没有联网权限。',
            style: HyperType.caption.copyWith(color: colors.textSecondary),
          ),
          const SizedBox(height: HyperSpace.x5),
          LiquidButton(
            label: active ? '重新打开无障碍设置' : '定位无障碍授权',
            icon: Icons.accessibility_new_rounded,
            style: LiquidButtonStyle.primary,
            height: 54,
            onPressed: onAuthorize,
          ),
          const SizedBox(height: HyperSpace.x2),
          Row(
            children: <Widget>[
              Expanded(
                child: LiquidButton(
                  label: status.batteryOptimized ? '已关闭电池优化' : '定位电池优化',
                  icon: Icons.battery_saver_outlined,
                  height: 46,
                  onPressed: onBattery,
                ),
              ),
              const SizedBox(width: HyperSpace.x2),
              Expanded(
                child: LiquidButton(
                  label: '刷新状态',
                  icon: Icons.refresh_rounded,
                  height: 46,
                  onPressed: () => onRefresh(),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _StatusDot extends StatelessWidget {
  const _StatusDot({required this.active, required this.colors});

  final bool active;
  final HyperColors colors;

  @override
  Widget build(BuildContext context) {
    final Color color = active ? colors.ok : colors.warm;
    return Container(
      width: 12,
      height: 12,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: color,
        boxShadow: <BoxShadow>[
          BoxShadow(color: color.withAlpha(160), blurRadius: 14, spreadRadius: 2),
        ],
      ),
    );
  }
}

class _ModesCard extends StatelessWidget {
  const _ModesCard({required this.settings, required this.onPanelChanged, required this.autoMode});

  final AppSettings settings;
  final Future<void> Function(bool) onPanelChanged;
  final bool autoMode;

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    return LiquidGlass(
      radius: HyperRadius.card,
      padding: const EdgeInsets.fromLTRB(20, 18, 20, 18),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Row(
            children: <Widget>[
              Text('运行方式', style: HyperType.title.copyWith(color: colors.textPrimary)),
              const Spacer(),
              Text('改动即时生效', style: HyperType.caption.copyWith(color: colors.textTertiary)),
            ],
          ),
          const SizedBox(height: HyperSpace.x4),
          _ToggleRow(
            icon: Icons.layers_rounded,
            title: '微信悬浮条',
            description: '游戏画面底部显示「识别 / 跳一次 / 连跳 / 停止」。',
            value: settings.showPanel && !autoMode,
            enabled: !autoMode,
            onChanged: onPanelChanged,
          ),
          Padding(
            padding: const EdgeInsets.symmetric(vertical: HyperSpace.x3),
            child: Divider(height: 1, thickness: 1, color: colors.glassBorder.withAlpha(30)),
          ),
          _ToggleRow(
            icon: Icons.blur_off_rounded,
            title: '无浮窗连跳',
            description: '回到微信自动开始，画面上没有任何悬浮条和标记。',
            value: autoMode,
            onChanged: (bool value) => settings.setAutoNoOverlay(value),
          ),
          const SizedBox(height: HyperSpace.x4),
          Container(
            padding: const EdgeInsets.all(HyperSpace.x3),
            decoration: BoxDecoration(
              color: colors.accentWash.withAlpha(18),
              borderRadius: BorderRadius.circular(HyperRadius.tile),
              border: Border.all(color: colors.glassBorder.withAlpha(26), width: 1),
            ),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                Icon(Icons.info_outline_rounded, size: 16, color: colors.accent),
                const SizedBox(width: HyperSpace.x2),
                Expanded(
                  child: Text(
                    autoMode ? '切出微信会自动暂停，回到本页可关闭该模式。' : '开启「无浮窗连跳」会同时隐藏悬浮条，两者互斥。',
                    style: HyperType.caption.copyWith(color: colors.textSecondary),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _ToggleRow extends StatelessWidget {
  const _ToggleRow({
    required this.icon,
    required this.title,
    required this.description,
    required this.value,
    required this.onChanged,
    this.enabled = true,
  });

  final IconData icon;
  final String title;
  final String description;
  final bool value;
  final ValueChanged<bool> onChanged;
  final bool enabled;

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    return Row(
      crossAxisAlignment: CrossAxisAlignment.center,
      children: <Widget>[
        Container(
          width: 40,
          height: 40,
          decoration: BoxDecoration(
            color: colors.accentWash,
            borderRadius: BorderRadius.circular(HyperRadius.chip),
          ),
          child: Icon(icon, size: 20, color: colors.accent),
        ),
        const SizedBox(width: HyperSpace.x3),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              Text(
                title,
                style: HyperType.subtitle.copyWith(
                  color: enabled ? colors.textPrimary : colors.textTertiary,
                ),
              ),
              const SizedBox(height: 2),
              Text(
                description,
                style: HyperType.caption.copyWith(color: colors.textTertiary),
              ),
            ],
          ),
        ),
        const SizedBox(width: HyperSpace.x2),
        LiquidToggle(
          value: value,
          onChanged: enabled ? onChanged : null,
        ),
      ],
    );
  }
}

class _CalibrationCard extends StatelessWidget {
  const _CalibrationCard({
    required this.settings,
    required this.curve,
    required this.nativeAvailable,
  });

  final AppSettings settings;
  final List<double> curve;
  final bool nativeAvailable;

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    const List<int> rates = <int>[30, 60, 90, 120];
    final int offset = settings.offsetMs;

    return LiquidGlass(
      radius: HyperRadius.card,
      padding: const EdgeInsets.fromLTRB(20, 18, 20, 16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Text('蓄力校准', style: HyperType.title.copyWith(color: colors.textPrimary)),
          const SizedBox(height: HyperSpace.x4),
          Text('游戏帧率', style: HyperType.label.copyWith(color: colors.textSecondary)),
          const SizedBox(height: HyperSpace.x2),
          LiquidSegmented<int>(
            values: rates,
            selected: settings.fps,
            onChanged: (int value) => settings.setFps(value),
            labelBuilder: (BuildContext context, int value, bool selected) => Text(
              '$value',
              style: HyperType.label.copyWith(
                color: selected ? const Color(0xFF04211B) : colors.textSecondary,
              ),
            ),
          ),
          const SizedBox(height: HyperSpace.x5),
          Row(
            children: <Widget>[
              Text('长按补偿', style: HyperType.label.copyWith(color: colors.textSecondary)),
              const Spacer(),
              _Pill(
                text: '${offset > 0 ? '+' : ''}$offset ms',
                colors: colors,
                accent: offset != 0,
              ),
              const SizedBox(width: HyperSpace.x2),
              GestureDetector(
                onTap: () => settings.setOffset(0),
                child: Text(
                  '重置',
                  style: HyperType.caption.copyWith(color: colors.accent),
                ),
              ),
            ],
          ),
          const SizedBox(height: HyperSpace.x1),
          LiquidSlider(
            value: offset.toDouble(),
            min: -80,
            max: 80,
            divisions: 160,
            onChanged: (double value) => settings.setOffset(value.round()),
          ),
          Text(
            '跳得偏短就加补偿，偏长就减。',
            style: HyperType.caption.copyWith(color: colors.textTertiary),
          ),
          const SizedBox(height: HyperSpace.x4),
          SizedBox(
            height: 92,
            child: curve.length < 2
                ? Center(
                    child: Text(
                      nativeAvailable ? '正在计算曲线…' : '未加载 Rust 核心（桌面预览模式）',
                      style: HyperType.caption.copyWith(color: colors.textTertiary),
                    ),
                  )
                : CustomPaint(
                    painter: _CurvePainter(values: curve, colors: colors),
                    child: const SizedBox.expand(),
                  ),
          ),
          const SizedBox(height: HyperSpace.x2),
          Row(
            children: <Widget>[
              Text(
                '${settings.fps} 帧 · 1 世界单位 ≈ 12.3 px',
                style: HyperType.caption.copyWith(color: colors.textTertiary),
              ),
              const Spacer(),
              Text(
                '0.1 s → 1.7 s',
                style: HyperType.caption.copyWith(color: colors.textTertiary),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

/// 长按时长 → 屏幕距离的曲线，数据直接来自 Rust。
class _CurvePainter extends CustomPainter {
  const _CurvePainter({required this.values, required this.colors});

  final List<double> values;
  final HyperColors colors;

  @override
  void paint(Canvas canvas, Size size) {
    final double maxValue = values.reduce(math.max);
    if (maxValue <= 0) return;
    final double stepX = size.width / (values.length - 1);
    final Path line = Path();
    for (int i = 0; i < values.length; i++) {
      final double x = i * stepX;
      final double y = size.height - (values[i] / maxValue) * (size.height - 8) - 4;
      if (i == 0) {
        line.moveTo(x, y);
      } else {
        line.lineTo(x, y);
      }
    }
    final Path area = Path.from(line)
      ..lineTo(size.width, size.height)
      ..lineTo(0, size.height)
      ..close();

    canvas.drawPath(
      area,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: <Color>[colors.accent.withAlpha(70), colors.accent.withAlpha(0)],
        ).createShader(Offset.zero & size),
    );
    canvas.drawPath(
      line,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.4
        ..strokeCap = StrokeCap.round
        ..color = colors.accent,
    );
  }

  @override
  bool shouldRepaint(_CurvePainter oldDelegate) =>
      oldDelegate.values != values || oldDelegate.colors != colors;
}

class _StepsCard extends StatelessWidget {
  const _StepsCard();

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    const List<(String, String)> steps = <(String, String)>[
      ('授权', '在无障碍设置里启用「跳一跳助手」，系统有「受限设置」时先在应用信息页放行。'),
      ('进游戏', '微信「跳一跳」单人模式，使用默认棋子皮肤，等棋子停稳在台面上。'),
      ('开始', '悬浮条点「识别」确认两点，再点「跳一次」试跳或「连跳」连续跑。'),
    ];
    return LiquidGlass(
      radius: HyperRadius.card,
      padding: const EdgeInsets.fromLTRB(20, 18, 20, 18),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Text('三步开始', style: HyperType.title.copyWith(color: colors.textPrimary)),
          const SizedBox(height: HyperSpace.x3),
          for (int i = 0; i < steps.length; i++) ...<Widget>[
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                Container(
                  width: 24,
                  height: 24,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: colors.accentWash,
                    border: Border.all(color: colors.accent.withAlpha(90), width: 1),
                  ),
                  child: Text(
                    '${i + 1}',
                    style: HyperType.caption.copyWith(
                      color: colors.accent,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
                const SizedBox(width: HyperSpace.x3),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                      Text(steps[i].$1,
                          style: HyperType.subtitle.copyWith(color: colors.textPrimary)),
                      const SizedBox(height: 2),
                      Text(steps[i].$2,
                          style: HyperType.caption.copyWith(color: colors.textSecondary)),
                    ],
                  ),
                ),
              ],
            ),
            if (i != steps.length - 1)
              Padding(
                padding: const EdgeInsets.fromLTRB(11, 6, 0, 6),
                child: Container(
                  width: 1,
                  height: 16,
                  color: colors.glassBorder.withAlpha(60),
                ),
              ),
          ],
        ],
      ),
    );
  }
}

class _Footer extends StatelessWidget {
  const _Footer({required this.onLink});

  final void Function(String url) onLink;

  @override
  Widget build(BuildContext context) {
    final HyperColors colors = HyperScope.of(context);
    return Column(
      children: <Widget>[
        Wrap(
          alignment: WrapAlignment.center,
          spacing: HyperSpace.x2,
          runSpacing: HyperSpace.x2,
          children: <Widget>[
            _FooterChip(
              label: '意见反馈',
              onTap: () => onLink('mailto:1727117403@qq.com'),
              colors: colors,
            ),
            _FooterChip(label: '个人博客', onTap: () => onLink('https://xingheye.icu'), colors: colors),
            _FooterChip(label: '赞赏通道', onTap: () => _showAppreciation(context), colors: colors),
          ],
        ),
        const SizedBox(height: HyperSpace.x4),
        Text(
          '开发者：星和夜、GPT-6.1sol',
          style: HyperType.caption.copyWith(color: colors.textTertiary),
        ),
        const SizedBox(height: 4),
        Text(
          '允许二创，禁止商用',
          style: HyperType.caption.copyWith(color: colors.textTertiary.withAlpha(120)),
        ),
      ],
    );
  }

  void _showAppreciation(BuildContext context) {
    showDialog<void>(
      context: context,
      barrierColor: Colors.black.withAlpha(160),
      builder: (BuildContext context) => Dialog(
        backgroundColor: Colors.transparent,
        insetPadding: const EdgeInsets.all(HyperSpace.x6),
        child: LiquidGlass(
          radius: HyperRadius.card,
          padding: const EdgeInsets.all(HyperSpace.x5),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              Text(
                '赞赏通道',
                style: HyperType.title.copyWith(color: HyperScope.of(context).textPrimary),
              ),
              const SizedBox(height: HyperSpace.x4),
              ClipRRect(
                borderRadius: BorderRadius.circular(HyperRadius.tile),
                child: Image.asset(
                  'assets/appreciation.png',
                  height: 220,
                  fit: BoxFit.contain,
                  errorBuilder: (BuildContext context, Object error, StackTrace? stack) => Container(
                    height: 220,
                    width: 220,
                    alignment: Alignment.center,
                    decoration: BoxDecoration(
                      color: HyperScope.of(context).glassBase,
                      borderRadius: BorderRadius.circular(HyperRadius.tile),
                      border: Border.all(
                        color: HyperScope.of(context).glassBorder,
                        width: 1,
                      ),
                    ),
                    child: Padding(
                      padding: const EdgeInsets.all(HyperSpace.x4),
                      child: Text(
                        '赞赏二维码未随源码提供。\n把图片放到 assets/appreciation.png 即可显示。',
                        textAlign: TextAlign.center,
                        style: HyperType.caption.copyWith(
                          color: HyperScope.of(context).textTertiary,
                        ),
                      ),
                    ),
                  ),
                ),
              ),
              const SizedBox(height: HyperSpace.x4),
              LiquidButton(
                label: '关闭',
                height: 46,
                onPressed: () => Navigator.of(context).pop(),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _FooterChip extends StatelessWidget {
  const _FooterChip({required this.label, required this.onTap, required this.colors});

  final String label;
  final VoidCallback onTap;
  final HyperColors colors;

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
        decoration: BoxDecoration(
          color: colors.glassBase,
          borderRadius: BorderRadius.circular(HyperRadius.pill),
          border: Border.all(color: colors.glassBorder, width: 1),
        ),
        child: Text(label, style: HyperType.caption.copyWith(color: colors.textSecondary)),
      ),
    );
  }
}
