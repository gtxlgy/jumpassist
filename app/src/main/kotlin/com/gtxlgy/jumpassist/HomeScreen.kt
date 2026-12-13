package com.gtxlgy.jumpassist

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val CardShape = RoundedCornerShape(28.dp)
private val HeroShape = RoundedCornerShape(32.dp)
private val PillShape = RoundedCornerShape(999.dp)

/** 首页：Miuix 组件 + kyant 玻璃。 */
@Composable
fun HomeScreen(activity: MainActivity) {
    MiuixTheme {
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
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header()

                GlassCard(backdrop, HeroShape) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(if (enabled) Theme.Ok else Theme.Warm, CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (enabled) "无障碍服务已启用" else "等待启用无障碍服务",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Theme.Text,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "微信全屏时接管识别与长按。截图只在本机内存里处理，应用没有联网权限。",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = Theme.Text2,
                    )
                    Spacer(Modifier.height(14.dp))
                    TextButton(
                        "定位无障碍授权",
                        onClick = { activity.openAccessibilitySettings() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            if (batteryOk) "已关闭电池优化" else "定位电池优化",
                            onClick = { activity.openBatterySettings() },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            "刷新状态",
                            onClick = {
                                enabled = Settings.isAccessibilityEnabled(activity)
                                batteryOk = activity.isBatteryOptimized()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                GlassCard(backdrop) {
                    SmallTitle("运行方式")
                    ToggleRow("微信悬浮条", "游戏画面底部显示「识别 / 跳一次 / 连跳 / 停止」。", showPanel, !auto) {
                        showPanel = it
                        Settings.setShowPanel(activity, it)
                        if (it) {
                            auto = false
                            Settings.setAutoNoOverlay(activity, false)
                        }
                    }
                    ToggleRow("无浮窗连跳", "回到微信自动开始，画面上没有任何悬浮条和标记。", auto) {
                        auto = it
                        Settings.setAutoNoOverlay(activity, it)
                        if (it) {
                            showPanel = false
                            Settings.setShowPanel(activity, false)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (auto) "切出微信会自动暂停，回到本页可关闭该模式。"
                        else "开启「无浮窗连跳」会同时隐藏悬浮条，两者互斥。",
                        fontSize = 12.sp,
                        color = Theme.Text3,
                    )
                }

                GlassCard(backdrop) {
                    SmallTitle("蓄力校准")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("游戏帧率", fontSize = 13.sp, color = Theme.Text2, modifier = Modifier.weight(1f))
                        val rates = listOf(30, 60, 90, 120)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rates.forEach { rate ->
                                val active = rate == fps
                                Box(
                                    Modifier
                                        .background(
                                            if (active) Theme.AccentWash else Color.White.copy(alpha = 0.06f),
                                            PillShape,
                                        )
                                        .border(
                                            1.dp,
                                            if (active) Theme.Accent.copy(alpha = 0.5f) else Theme.GlassBorder,
                                            PillShape,
                                        )
                                        .clickable {
                                            fps = rate
                                            Settings.setFps(activity, rate)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        "$rate",
                                        fontSize = 12.sp,
                                        color = if (active) Theme.Accent else Theme.Text2,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("长按补偿", fontSize = 13.sp, color = Theme.Text2, modifier = Modifier.weight(1f))
                        Text(
                            (if (offset > 0) "+" else "") + "${offset.toInt()} ms",
                            fontSize = 13.sp,
                            color = if (offset == 0f) Theme.Text2 else Theme.Accent,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "重置",
                            fontSize = 12.5.sp,
                            color = Theme.Accent,
                            modifier = Modifier
                                .clickable {
                                    offset = 0f
                                    Settings.setOffset(activity, 0)
                                }
                                .padding(vertical = 4.dp),
                        )
                    }
                    Slider(
                        value = offset,
                        onValueChange = {
                            offset = it
                            Settings.setOffset(activity, it.toInt())
                        },
                        valueRange = -80f..80f,
                    )
                    Text("跳得偏短就加补偿，偏长就减。", fontSize = 12.sp, color = Theme.Text3)
                    Spacer(Modifier.height(10.dp))
                    Curve(fps)
                }

                GlassCard(backdrop) {
                    SmallTitle("三步开始")
                    Step(1, "授权", "在无障碍设置里启用「跳一跳助手」，系统提示「受限设置」时先在应用信息页放行。")
                    Step(2, "进游戏", "微信「跳一跳」单人模式，使用默认棋子皮肤，等棋子停稳在台面上。")
                    Step(3, "开始", "悬浮条点「识别」确认两点，再点「跳一次」试跳或「连跳」连续跑。")
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("意见反馈", { activity.openLink("mailto:1727117403@qq.com") }, Modifier.weight(1f))
                    TextButton("个人博客", { activity.openLink("https://xingheye.icu") }, Modifier.weight(1f))
                    TextButton("赞赏通道", { activity.openLink("https://xingheye.icu") }, Modifier.weight(1f))
                }
                Text(
                    "开发者：星和夜、GPT-6.1sol　·　允许二创，禁止商用",
                    fontSize = 12.sp,
                    color = Theme.Text3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ---------------- 玻璃容器 ----------------

@Composable
private fun GlassCard(
    backdrop: Backdrop,
    shape: RoundedCornerShape = CardShape,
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
                    listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.22f)),
                ),
                shape,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content,
    )
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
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
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("跳一跳助手", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Theme.Text)
            Text("识别棋子脚点 · 下一块台面中心", fontSize = 12.sp, color = Theme.Text3, modifier = Modifier.padding(top = 2.dp))
        }
        Box(
            Modifier
                .background(Color.White.copy(alpha = 0.08f), PillShape)
                .border(1.dp, Theme.GlassBorder, PillShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text("v2.4", fontSize = 12.sp, color = Theme.Text2, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean = true,
    onToggle: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) Theme.Text else Theme.Text3,
            )
            Text(detail, fontSize = 12.sp, lineHeight = 17.sp, color = Theme.Text3, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onToggle, enabled = enabled)
    }
}

@Composable
private fun Step(index: Int, title: String, detail: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Box(
            Modifier
                .size(22.dp)
                .background(Theme.AccentWash, CircleShape)
                .border(1.dp, Theme.Accent.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$index", fontSize = 11.sp, color = Theme.Accent, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Theme.Text)
            Text(detail, fontSize = 12.5.sp, lineHeight = 18.sp, color = Theme.Text2, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun Curve(fps: Int) {
    val values = remember(fps) {
        FloatArray(41) { index ->
            runCatching { (RustCore.distanceAt(100 + index * 40, fps) * 12.2667).toFloat() }.getOrDefault(0f)
        }
    }
    Canvas(Modifier.fillMaxWidth().height(84.dp)) {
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
        drawPath(area, Brush.verticalGradient(listOf(Theme.Accent.copy(alpha = 0.28f), Theme.Accent.copy(alpha = 0f))))
        drawPath(path, Theme.Accent, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
    }
}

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
