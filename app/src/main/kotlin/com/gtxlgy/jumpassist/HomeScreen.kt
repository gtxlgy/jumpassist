package com.gtxlgy.jumpassist

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.backdrops.layerBackdrop

private val CardShape = RoundedCornerShape(28.dp)
private val HeroShape = RoundedCornerShape(32.dp)
private val PillShape = RoundedCornerShape(999.dp)

/** 首页：Compose 实现，玻璃直接用 kyant 的 drawBackdrop。 */
@Composable
fun HomeScreen(activity: MainActivity) {
    val backdrop = rememberLayerBackdrop()
    var enabled by remember { mutableStateOf(Settings.isAccessibilityEnabled(activity)) }
    var batteryOk by remember { mutableStateOf(activity.isBatteryOptimized()) }
    var showPanel by remember { mutableStateOf(Settings.showPanel(activity)) }
    var auto by remember { mutableStateOf(Settings.autoNoOverlay(activity)) }
    var fps by remember { mutableIntStateOf(Settings.fps(activity)) }
    var offset by remember { mutableFloatStateOf(Settings.offset(activity).toFloat()) }

    Box(Modifier.fillMaxSize()) {
        AmbientBackground(Modifier.fillMaxSize().layerBackdrop(backdrop))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 40.dp),
        ) {
            Header()
            Spacer(Modifier.height(24.dp))

            GlassCard(backdrop, HeroShape, glow = Theme.Accent.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(if (enabled) Theme.Ok else Theme.Warm, CircleShape),
                    )
                    Spacer(Modifier.width(12.dp))
                    BasicText(
                        if (enabled) "无障碍服务已启用" else "等待启用无障碍服务",
                        style = TextStyle(color = Theme.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    Pill(if (enabled) "已就绪" else "未授权", accent = enabled)
                }
                Spacer(Modifier.height(8.dp))
                Body("微信全屏时接管识别与长按。截图只在本机内存里处理，应用没有联网权限。")
                Spacer(Modifier.height(18.dp))
                PrimaryButton("定位无障碍授权") {
                    activity.openAccessibilitySettings()
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    GhostButton(if (batteryOk) "已关闭电池优化" else "定位电池优化", Modifier.weight(1f)) {
                        activity.openBatterySettings()
                    }
                    Spacer(Modifier.width(8.dp))
                    GhostButton("刷新状态", Modifier.weight(1f)) {
                        enabled = Settings.isAccessibilityEnabled(activity)
                        batteryOk = activity.isBatteryOptimized()
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            GlassCard(backdrop) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText("运行方式", style = TextStyle(color = Theme.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                    BasicText("改动即时生效", style = TextStyle(color = Theme.Text3, fontSize = 12.5.sp))
                }
                Spacer(Modifier.height(16.dp))
                ToggleRow("微信悬浮条", "游戏画面底部显示「识别 / 跳一次 / 连跳 / 停止」。", showPanel, enabled = !auto) {
                    showPanel = it
                    Settings.setShowPanel(activity, it)
                    if (it) {
                        auto = false
                        Settings.setAutoNoOverlay(activity, false)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.GlassBorder.copy(alpha = 0.3f)))
                Spacer(Modifier.height(12.dp))
                ToggleRow("无浮窗连跳", "回到微信自动开始，画面上没有任何悬浮条和标记。", auto) {
                    auto = it
                    Settings.setAutoNoOverlay(activity, it)
                    if (it) {
                        showPanel = false
                        Settings.setShowPanel(activity, false)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Theme.AccentWash.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .border(1.dp, Theme.GlassBorder.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                        .padding(12.dp),
                ) {
                    Body(
                        if (auto) "切出微信会自动暂停，回到本页可关闭该模式。"
                        else "开启「无浮窗连跳」会同时隐藏悬浮条，两者互斥。",
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            GlassCard(backdrop) {
                BasicText("蓄力校准", style = TextStyle(color = Theme.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(16.dp))
                BasicText("游戏帧率", style = TextStyle(color = Theme.Text2, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(8.dp))
                val rates = listOf(30, 60, 90, 120)
                Segmented(
                    items = rates.map { it.toString() },
                    selected = rates.indexOf(fps).coerceAtLeast(1),
                    onSelect = {
                        fps = rates[it]
                        Settings.setFps(activity, fps)
                    },
                )
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText("长按补偿", style = TextStyle(color = Theme.Text2, fontSize = 13.sp, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                    Pill((if (offset > 0) "+" else "") + "${offset.toInt()} ms", accent = offset != 0f)
                    Spacer(Modifier.width(8.dp))
                    BasicText(
                        "重置",
                        style = TextStyle(color = Theme.Accent, fontSize = 12.5.sp),
                        modifier = Modifier.clickable {
                            offset = 0f
                            Settings.setOffset(activity, 0)
                        }.padding(vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                GlassSlider(offset, -80f, 80f) {
                    offset = it
                    Settings.setOffset(activity, it.toInt())
                }
                BasicText("跳得偏短就加补偿，偏长就减。", style = TextStyle(color = Theme.Text3, fontSize = 12.sp))
                Spacer(Modifier.height(14.dp))
                Curve(fps)
                Spacer(Modifier.height(6.dp))
                BasicText(
                    "$fps 帧 · 1 世界单位 ≈ 12.3 px　　·　　0.1 s → 1.7 s",
                    style = TextStyle(color = Theme.Text3, fontSize = 12.sp),
                )
            }

            Spacer(Modifier.height(16.dp))
            GlassCard(backdrop) {
                BasicText("三步开始", style = TextStyle(color = Theme.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold))
                Step(1, "授权", "在无障碍设置里启用「跳一跳助手」，系统提示「受限设置」时先在应用信息页放行。")
                Step(2, "进游戏", "微信「跳一跳」单人模式，使用默认棋子皮肤，等棋子停稳在台面上。")
                Step(3, "开始", "悬浮条点「识别」确认两点，再点「跳一次」试跳或「连跳」连续跑。")
            }

            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FooterChip("意见反馈", Modifier.weight(1f)) { activity.openLink("mailto:1727117403@qq.com") }
                FooterChip("个人博客", Modifier.weight(1f)) { activity.openLink("https://xingheye.icu") }
                FooterChip("赞赏通道", Modifier.weight(1f)) { activity.openLink("https://xingheye.icu") }
            }
            Spacer(Modifier.height(16.dp))
            BasicText(
                "开发者：星和夜、GPT-6.1sol\n允许二创，禁止商用",
                style = TextStyle(color = Theme.Text3, fontSize = 12.sp, lineHeight = 20.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---------------- 玻璃卡片 ----------------

@Composable
fun GlassCard(
    backdrop: Backdrop,
    shape: RoundedCornerShape = CardShape,
    glow: Color = Color.Transparent,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(4.dp.toPx())
                    lens(10.dp.toPx(), 18.dp.toPx())
                },
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.24f)),
                ),
                shape,
            )
            .then(
                if (glow == Color.Transparent) Modifier
                else Modifier.background(Brush.verticalGradient(listOf(glow, Color.Transparent)), shape),
            )
            .padding(20.dp),
        content = content,
    )
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(52.dp)
                .background(Theme.AccentWash, RoundedCornerShape(16.dp))
                .border(1.dp, Theme.Accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(26.dp)) {
                drawCircle(Theme.Accent, radius = size.width * 0.19f, center = Offset(size.width * 0.5f, size.height * 0.3f))
                val path = Path().apply {
                    moveTo(size.width * 0.38f, size.height * 0.5f)
                    lineTo(size.width * 0.62f, size.height * 0.5f)
                    lineTo(size.width * 0.7f, size.height * 0.86f)
                    lineTo(size.width * 0.3f, size.height * 0.86f)
                    close()
                }
                drawPath(path, Theme.Accent.copy(alpha = 0.86f))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            BasicText("跳一跳助手", style = TextStyle(color = Theme.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp))
            BasicText("识别棋子脚点 · 下一块台面中心", style = TextStyle(color = Theme.Text3, fontSize = 12.5.sp), modifier = Modifier.padding(top = 4.dp))
        }
        Pill("v2.2", accent = false)
    }
}

@Composable
private fun Body(text: String) {
    BasicText(text, style = TextStyle(color = Theme.Text2, fontSize = 12.5.sp, lineHeight = 19.sp))
}

@Composable
private fun Pill(text: String, accent: Boolean) {
    Box(
        Modifier
            .background(if (accent) Theme.AccentWash else Color.White.copy(alpha = 0.08f), PillShape)
            .border(1.dp, if (accent) Theme.Accent.copy(alpha = 0.4f) else Theme.GlassBorder, PillShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        BasicText(
            text,
            style = TextStyle(
                color = if (accent) Theme.Accent else Theme.Text2,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFF2CE3BE), Color(0xFF0EA98D))), PillShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = TextStyle(color = Color(0xFF04211B), fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun GhostButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(46.dp)
            .background(Color.White.copy(alpha = 0.08f), PillShape)
            .border(1.dp, Theme.GlassBorder, PillShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = TextStyle(color = Theme.Text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun ToggleRow(title: String, detail: String, checked: Boolean, enabled: Boolean = true, onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(
                title,
                style = TextStyle(
                    color = if (enabled) Theme.Text else Theme.Text3,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            BasicText(detail, style = TextStyle(color = Theme.Text3, fontSize = 12.sp, lineHeight = 17.sp), modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        GlassToggle(checked, enabled) { onToggle(it) }
    }
}

@Composable
private fun GlassToggle(checked: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val progress by animateFloatAsState(if (checked) 1f else 0f, label = "toggle")
    Canvas(
        Modifier
            .size(50.dp, 30.dp)
            .clickable(enabled = enabled) { onToggle(!checked) },
    ) {
        val radius = size.height / 2f
        drawRoundRect(
            color = Theme.Accent.copy(alpha = 0.18f + 0.82f * progress).takeIf { enabled } ?: Color.White.copy(alpha = 0.12f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
            size = size,
        )
        val thumb = size.height - 6.dp.toPx()
        drawCircle(
            color = if (progress > 0.5f) Theme.Ink else Theme.Text,
            radius = thumb / 2f,
            center = Offset(3.dp.toPx() + thumb / 2f + (size.width - thumb - 6.dp.toPx()) * progress, size.height / 2f),
        )
    }
}

@Composable
private fun Segmented(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(Color.White.copy(alpha = 0.10f), PillShape)
            .border(1.dp, Theme.GlassBorder, PillShape)
            .padding(4.dp),
    ) {
        items.forEachIndexed { index, label ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(
                        if (index == selected) Brush.verticalGradient(listOf(Color(0xFF2CE3BE), Color(0xFF0EA98D)))
                        else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)),
                        PillShape,
                    )
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    label,
                    style = TextStyle(
                        color = if (index == selected) Color(0xFF04211B) else Theme.Text2,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun GlassSlider(value: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(min, max) {
                detectTapGestures { offset ->
                    val thumb = 28.dp.toPx()
                    val usable = size.width - thumb
                    val f = ((offset.x - thumb / 2f) / usable).coerceIn(0f, 1f)
                    onChange(min + f * (max - min))
                }
            }
            .pointerInput(min, max) {
                detectHorizontalDragGestures { change, _ ->
                    val thumb = 28.dp.toPx()
                    val usable = size.width - thumb
                    val f = ((change.position.x - thumb / 2f) / usable).coerceIn(0f, 1f)
                    onChange(min + f * (max - min))
                }
            },
    ) {
        val trackHeight = 16.dp.toPx()
        val top = (size.height - trackHeight) / 2f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(0f, top),
            size = Size(size.width, trackHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackHeight / 2f),
        )
        val thumb = 28.dp.toPx()
        val centre = thumb / 2f + (size.width - thumb) * fraction
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Theme.AccentDeep, Theme.Accent), endX = size.width),
            topLeft = Offset(0f, top),
            size = Size(centre.coerceAtLeast(trackHeight / 2f), trackHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackHeight / 2f),
        )
        drawCircle(Color(0xFFF3F8F6), radius = thumb / 2f, center = Offset(centre, size.height / 2f))
        drawCircle(Theme.Accent.copy(alpha = 0.35f), radius = thumb / 2f + 2.dp.toPx(), center = Offset(centre, size.height / 2f), style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun Curve(fps: Int) {
    val values = remember(fps) {
        FloatArray(41) { index ->
            runCatching { (RustCore.distanceAt(100 + index * 40, fps) * 12.2667).toFloat() }.getOrDefault(0f)
        }
    }
    Canvas(Modifier.fillMaxWidth().height(92.dp)) {
        val max = (values.maxOrNull() ?: 1f).coerceAtLeast(0.001f)
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - (value / max) * (size.height - 8.dp.toPx()) - 4.dp.toPx()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val area = Path().apply {
            addPath(path)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(
            area,
            Brush.verticalGradient(listOf(Theme.Accent.copy(alpha = 0.28f), Theme.Accent.copy(alpha = 0f))),
        )
        drawPath(path, Theme.Accent, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Step(index: Int, title: String, detail: String) {
    Row(Modifier.padding(top = 12.dp)) {
        Box(
            Modifier
                .size(24.dp)
                .background(Theme.AccentWash, CircleShape)
                .border(1.dp, Theme.Accent.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BasicText("$index", style = TextStyle(color = Theme.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            BasicText(title, style = TextStyle(color = Theme.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            BasicText(detail, style = TextStyle(color = Theme.Text2, fontSize = 12.5.sp, lineHeight = 18.sp), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun FooterChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(38.dp)
            .background(Color.White.copy(alpha = 0.08f), PillShape)
            .border(1.dp, Theme.GlassBorder, PillShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = TextStyle(color = Theme.Text2, fontSize = 12.sp))
    }
}

/** 背景：深色渐变 + 三团环境光。 */
@Composable
private fun AmbientBackground(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Brush.linearGradient(listOf(Theme.Ink, Theme.InkDeep), start = Offset.Zero, end = Offset(0f, size.height)))
        fun halo(center: Offset, radius: Float, color: Color, alpha: Float) {
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center = center, radius = radius),
                radius = radius,
                center = center,
            )
        }
        halo(Offset(size.width * 0.9f, size.height * 0.04f), size.width * 0.72f, Theme.Accent, 0.20f)
        halo(Offset(size.width * 0.02f, size.height * 0.72f), size.width * 0.85f, Theme.Warm, 0.12f)
        halo(Offset(size.width * 0.5f, size.height * 1.02f), size.width * 0.9f, Theme.AccentDeep, 0.28f)
    }
}
