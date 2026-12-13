package com.gtxlgy.jumpassist

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 首页：完全按 miuix（MIUI/HyperOS 设计语言）排布。 */
@Composable
fun HomeScreen(activity: MainActivity) {
    MiuixTheme {
        val colors = MiuixTheme.colorScheme
        val text = MiuixTheme.textStyles

        var enabled by remember { mutableStateOf(Settings.isAccessibilityEnabled(activity)) }
        var batteryOk by remember { mutableStateOf(activity.isBatteryOptimized()) }
        var showPanel by remember { mutableStateOf(Settings.showPanel(activity)) }
        var auto by remember { mutableStateOf(Settings.autoNoOverlay(activity)) }
        var fps by remember { mutableIntStateOf(Settings.fps(activity)) }
        var offset by remember { mutableFloatStateOf(Settings.offset(activity).toFloat()) }

        Column(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header()

            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(if (enabled) colors.primary else colors.onSurfaceVariantSummary, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (enabled) "无障碍服务已启用" else "等待启用无障碍服务",
                            style = text.Title3,
                            color = colors.onSurface,
                        )
                        Text(
                            "微信全屏时接管识别与长按",
                            style = text.Footnote1,
                            color = colors.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "截图只在本机内存里处理，应用没有联网权限。",
                    style = text.Body2,
                    color = colors.onSurfaceSecondary,
                )
                Spacer(Modifier.height(14.dp))
                TextButton("定位无障碍授权", { activity.openAccessibilitySettings() }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        if (batteryOk) "已关闭电池优化" else "定位电池优化",
                        { activity.openBatterySettings() },
                        Modifier.weight(1f),
                    )
                    TextButton(
                        "刷新状态",
                        {
                            enabled = Settings.isAccessibilityEnabled(activity)
                            batteryOk = activity.isBatteryOptimized()
                        },
                        Modifier.weight(1f),
                    )
                }
            }

            Card {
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
                Text(
                    if (auto) "切出微信会自动暂停，回到本页可关闭该模式。"
                    else "开启「无浮窗连跳」会同时隐藏悬浮条，两者互斥。",
                    style = text.Footnote1,
                    color = colors.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Card {
                SmallTitle("蓄力校准")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("游戏帧率", style = text.Body2, color = colors.onSurface, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 60, 90, 120).forEach { rate ->
                            val active = rate == fps
                            Box(
                                Modifier
                                    .background(
                                        if (active) colors.primaryContainer else colors.surfaceContainer,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        fps = rate
                                        Settings.setFps(activity, rate)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    "$rate",
                                    style = text.Footnote1,
                                    color = if (active) colors.onPrimaryContainer else colors.onSurfaceContainer,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("长按补偿", style = text.Body2, color = colors.onSurface, modifier = Modifier.weight(1f))
                    Text(
                        "${if (offset > 0) "+" else ""}${offset.toInt()} ms",
                        style = text.Body2,
                        color = colors.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "重置",
                        style = text.Footnote1,
                        color = colors.primary,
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
                Text("跳得偏短就加补偿，偏长就减。", style = text.Footnote1, color = colors.onSurfaceVariantSummary)
                Spacer(Modifier.height(10.dp))
                Curve(fps)
            }

            Card {
                SmallTitle("三步开始")
                Step(1, "授权", "在无障碍设置里启用「跳一跳助手」，系统提示「受限设置」时先在应用信息页放行。")
                Step(2, "进游戏", "微信「跳一跳」单人模式，使用默认棋子皮肤，等棋子停稳在台面上。")
                Step(3, "开始", "悬浮条点「识别」确认两点，再点「跳一次」试跳或「连跳」连续跑。")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton("意见反馈", { activity.openLink("mailto:1727117403@qq.com") }, Modifier.weight(1f))
                TextButton("个人博客", { activity.openLink("https://xingheye.icu") }, Modifier.weight(1f))
                TextButton("赞赏通道", { activity.openLink("https://xingheye.icu") }, Modifier.weight(1f))
            }
            Text(
                "开发者：星和夜、GPT-6.1sol　·　允许二创，禁止商用",
                style = text.Footnote2,
                color = colors.onSurfaceVariantSummary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Header() {
    val colors = MiuixTheme.colorScheme
    val text = MiuixTheme.textStyles
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Box(Modifier.size(52.dp).background(colors.primaryContainer, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(26.dp)) {
                drawCircle(colors.primary, radius = size.width * 0.19f, center = Offset(size.width * 0.5f, size.height * 0.3f))
                val path = Path().apply {
                    moveTo(size.width * 0.38f, size.height * 0.5f)
                    lineTo(size.width * 0.62f, size.height * 0.5f)
                    lineTo(size.width * 0.7f, size.height * 0.86f)
                    lineTo(size.width * 0.3f, size.height * 0.86f)
                    close()
                }
                drawPath(path, colors.primary)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("跳一跳助手", style = text.Headline2, color = colors.onBackground)
            Text(
                "识别棋子脚点 · 下一块台面中心",
                style = text.Footnote1,
                color = colors.onBackgroundVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text("v2.5", style = text.Footnote1, color = colors.onBackgroundVariant)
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
    val colors = MiuixTheme.colorScheme
    val text = MiuixTheme.textStyles
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = text.Body1, color = colors.onSurface)
            Text(
                detail,
                style = text.Footnote1,
                color = colors.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onToggle, enabled = enabled)
    }
}

@Composable
private fun Step(index: Int, title: String, detail: String) {
    val colors = MiuixTheme.colorScheme
    val text = MiuixTheme.textStyles
    Row(Modifier.padding(vertical = 6.dp)) {
        Box(
            Modifier.size(22.dp).background(colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$index", style = text.Footnote2, color = colors.primary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = text.Body1, color = colors.onSurface)
            Text(
                detail,
                style = text.Footnote1,
                color = colors.onSurfaceSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun Curve(fps: Int) {
    val colors = MiuixTheme.colorScheme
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
        drawPath(area, Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.24f), colors.primary.copy(alpha = 0f))))
        drawPath(path, colors.primary, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
    }
}
