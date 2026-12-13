package com.gtxlgy.jumpassist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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

/**
 * 首页：标准 MIUI 设置页结构 —— 小标题在外、卡片在内、每行一个 BasicComponent。
 * 所有控件都来自 miuix，不自绘装饰。
 */
@Composable
fun HomeScreen(activity: MainActivity) {
    MiuixTheme {
        val colors = MiuixTheme.colorScheme

        var enabled by remember { mutableStateOf(Settings.isAccessibilityEnabled(activity)) }
        var batteryOk by remember { mutableStateOf(activity.isBatteryOptimized()) }
        var showPanel by remember { mutableStateOf(Settings.showPanel(activity)) }
        var auto by remember { mutableStateOf(Settings.autoNoOverlay(activity)) }
        var fpsIndex by remember { mutableIntStateOf(rateIndexOf(Settings.fps(activity))) }
        var offset by remember { mutableIntStateOf(Settings.offset(activity)) }
        val rates = listOf(30, 60, 90, 120)

        Column(Modifier.fillMaxSize().background(colors.background)) {
            TopAppBar(
                title = "跳一跳助手",
                expandable = false,
                color = colors.background,
                defaultWindowInsetsPadding = true,
            )
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 32.dp),
            ) {
                SmallTitle("服务状态")
                Card {
                    BasicComponent(
                        title = "无障碍服务",
                        summary = if (enabled) "已启用，微信全屏时接管识别" else "未启用，点击下方按钮去开启",
                        endActions = {
                            Text(
                                if (enabled) "已启用" else "未启用",
                                color = if (enabled) colors.primary else colors.onSurfaceVariantSummary,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "电池优化",
                        summary = if (batteryOk) "已设为不受限制" else "后台可能被系统清理",
                        onClick = { activity.openBatterySettings() },
                        endActions = {
                            Text(
                                if (batteryOk) "已关闭" else "去设置",
                                color = colors.onSurfaceVariantSummary,
                            )
                        },
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "截图处理",
                        summary = "只在本机内存中处理，应用没有联网权限",
                    )
                }
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                    TextButton(
                        if (enabled) "重新打开无障碍设置" else "去开启无障碍服务",
                        { activity.openAccessibilitySettings() },
                        Modifier.fillMaxWidth(),
                        insideMargin = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
                    )
                }

                SmallTitle("运行方式")
                Card {
                    BasicComponent(
                        title = "微信悬浮条",
                        summary = "游戏画面底部显示操作条",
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
                        summary = "回到微信自动开始，画面无任何遮挡",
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

                SmallTitle("蓄力校准")
                Card {
                    BasicComponent(
                        title = "游戏帧率",
                        summary = "影响蓄力下沉的估算",
                        endActions = {
                            Text("${rates[fpsIndex]} 帧/秒", color = colors.onSurfaceVariantSummary)
                        },
                    )
                    TabRow(
                        tabs = rates.map { "$it" },
                        selectedTabIndex = fpsIndex,
                        onTabSelected = { index ->
                            fpsIndex = index
                            Settings.setFps(activity, rates[index])
                        },
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                    )
                    HorizontalDivider()
                    BasicComponent(
                        title = "长按补偿",
                        summary = "跳得偏短就加补偿，偏长就减",
                        endActions = {
                            Text(
                                "${if (offset > 0) "+" else ""}$offset ms",
                                color = colors.onSurfaceVariantSummary,
                            )
                        },
                    )
                    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
                        Slider(
                            value = offset.toFloat(),
                            onValueChange = { Settings.setOffset(activity, it.toInt()) },
                            onValueChangeFinished = { offset = Settings.offset(activity) },
                            valueRange = -80f..80f,
                        )
                    }
                    HorizontalDivider()
                    BasicComponent(
                        title = "恢复默认",
                        summary = "帧率 60、补偿 0 ms",
                        onClick = {
                            fpsIndex = 1
                            offset = 0
                            Settings.setFps(activity, 60)
                            Settings.setOffset(activity, 0)
                        },
                    )
                }

                SmallTitle("使用步骤")
                Card {
                    BasicComponent(title = "1. 开启无障碍", summary = "设置 → 无障碍 → 跳一跳助手")
                    HorizontalDivider()
                    BasicComponent(title = "2. 进入游戏", summary = "微信「跳一跳」单人模式，用默认棋子")
                    HorizontalDivider()
                    BasicComponent(title = "3. 开始", summary = "悬浮条点「识别」看两点，再试跳")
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
                    BasicComponent(title = "版本", summary = "2.7.0 · 允许二创，禁止商用")
                }
                Spacer(Modifier.height(8.dp))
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
