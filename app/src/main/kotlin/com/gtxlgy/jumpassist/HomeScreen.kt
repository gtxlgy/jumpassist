package com.gtxlgy.jumpassist

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 首页：整页使用 miuix 组件，卡片、列表行、导航栏、分段、开关、滑杆都是库里的。 */
@Composable
fun HomeScreen(activity: MainActivity) {
    MiuixTheme {
        val colors = MiuixTheme.colorScheme

        var enabled by remember { mutableStateOf(Settings.isAccessibilityEnabled(activity)) }
        var batteryOk by remember { mutableStateOf(activity.isBatteryOptimized()) }
        var showPanel by remember { mutableStateOf(Settings.showPanel(activity)) }
        var auto by remember { mutableStateOf(Settings.autoNoOverlay(activity)) }
        var fpsIndex by remember { mutableIntStateOf(rateIndexOf(Settings.fps(activity))) }
        var offset by remember { mutableFloatStateOf(Settings.offset(activity).toFloat()) }
        val rates = listOf(30, 60, 90, 120)

        Column(Modifier.fillMaxSize().background(colors.background)) {
            TopAppBar(
                title = "跳一跳助手",
                subtitle = "识别棋子脚点 · 下一块台面中心",
                color = colors.background,
                largeTitle = "跳一跳助手",
            )
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card {
                    BasicComponent(
                        title = if (enabled) "无障碍服务已启用" else "等待启用无障碍服务",
                        summary = if (enabled) "微信全屏时接管识别与长按" else "点击下方按钮去系统设置里启用",
                        startAction = {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .background(if (enabled) colors.primary else colors.onSurfaceVariantSummary, CircleShape),
                            )
                        },
                        endActions = {
                            Text(
                                if (enabled) "已就绪" else "未授权",
                                color = if (enabled) colors.primary else colors.onSurfaceVariantSummary,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "截图隐私",
                        summary = "只在本机内存里处理，应用没有联网权限",
                    )
                    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                        TextButton(
                            "定位无障碍授权",
                            { activity.openAccessibilitySettings() },
                            Modifier.fillMaxWidth(),
                        )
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
                }

                SmallTitle("运行方式")
                Card {
                    BasicComponent(
                        title = "微信悬浮条",
                        summary = "游戏画面底部显示「识别 / 跳一次 / 连跳 / 停止」",
                        endActions = {
                            Switch(
                                checked = showPanel,
                                onCheckedChange = { value ->
                                    showPanel = value
                                    Settings.setShowPanel(activity, value)
                                    if (value) {
                                        auto = false
                                        Settings.setAutoNoOverlay(activity, false)
                                    }
                                },
                                enabled = !auto,
                            )
                        },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "无浮窗连跳",
                        summary = "回到微信自动开始，画面上没有任何悬浮条和标记",
                        endActions = {
                            Switch(
                                checked = auto,
                                onCheckedChange = { value ->
                                    auto = value
                                    Settings.setAutoNoOverlay(activity, value)
                                    if (value) {
                                        showPanel = false
                                        Settings.setShowPanel(activity, false)
                                    }
                                },
                            )
                        },
                    )
                }
                Text(
                    if (auto) "切出微信会自动暂停，回到本页可关闭该模式。"
                    else "开启「无浮窗连跳」会同时隐藏悬浮条，两者互斥。",
                    color = colors.onBackgroundVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                SmallTitle("蓄力校准")
                Card {
                    BasicComponent(
                        title = "游戏帧率",
                        summary = "按手机实际帧率估算蓄力下沉",
                    )
                    Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                        TabRow(
                            tabs = rates.map { "$it" },
                            selectedTabIndex = fpsIndex,
                            onTabSelected = { index ->
                                fpsIndex = index
                                Settings.setFps(activity, rates[index])
                            },
                        )
                    }
                    HorizontalDivider()
                    BasicComponent(
                        title = "长按补偿",
                        summary = "跳得偏短就加补偿，偏长就减",
                        endActions = {
                            Text(
                                "${if (offset > 0) "+" else ""}${offset.toInt()} ms",
                                color = colors.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                    )
                    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                        Slider(
                            value = offset,
                            onValueChange = {
                                offset = it
                                Settings.setOffset(activity, it.toInt())
                            },
                            valueRange = -80f..80f,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                "重置补偿",
                                {
                                    offset = 0f
                                    Settings.setOffset(activity, 0)
                                },
                                Modifier.weight(1f),
                            )
                        }
                    }
                    HorizontalDivider()
                    Column(Modifier.padding(16.dp)) {
                        Text("蓄力曲线", color = colors.onSurface, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        Curve(rates[fpsIndex])
                        Text(
                            "${rates[fpsIndex]} 帧 · 1 世界单位 ≈ 12.3 px",
                            color = colors.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }

                SmallTitle("三步开始")
                Card {
                    BasicComponent(
                        title = "1. 授权",
                        summary = "在无障碍设置里启用「跳一跳助手」，系统提示「受限设置」时先在应用信息页放行",
                        startAction = { StepBadge(1) },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "2. 进游戏",
                        summary = "微信「跳一跳」单人模式，使用默认棋子皮肤，等棋子停稳在台面上",
                        startAction = { StepBadge(2) },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "3. 开始",
                        summary = "悬浮条点「识别」确认两点，再点「跳一次」试跳或「连跳」连续跑",
                        startAction = { StepBadge(3) },
                    )
                }

                SmallTitle("关于")
                Card {
                    BasicComponent(
                        title = "意见反馈",
                        summary = "1727117403@qq.com",
                        onClick = { activity.openLink("mailto:1727117403@qq.com") },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "个人博客",
                        summary = "xingheye.icu",
                        onClick = { activity.openLink("https://xingheye.icu") },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "版本",
                        summary = "2.6.0 · 允许二创，禁止商用",
                    )
                }
                Text(
                    "开发者：星和夜、GPT-6.1sol",
                    color = colors.onBackgroundVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private fun rateIndexOf(fps: Int): Int = when (fps) {
    30 -> 0
    90 -> 2
    120 -> 3
    else -> 1
}

@Composable
private fun StepBadge(index: Int) {
    val colors = MiuixTheme.colorScheme
    Box(
        Modifier.size(22.dp).background(colors.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$index", color = colors.primary, fontWeight = FontWeight.Bold)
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
