package com.gtxlgy.jumpassist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 首页：卡片式布局 —— 大标题 + 每块内容一张圆角卡片，
 * 卡片内是一列通栏按钮 + 说明文字（参照原版视觉，组件全部用 miuix）。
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

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(20.dp))
            Text("跳一跳助手", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Text(
                "识别棋子脚点与下一块台面中心",
                fontSize = 13.5.sp,
                color = colors.onBackgroundVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(20.dp))

            // 主卡片：状态 + 授权 + 两个开关 + 说明
            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        if (enabled) "无障碍服务已启用" else "等待启用无障碍服务",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                    )
                    Spacer(Modifier.height(14.dp))
                    TextButton(
                        if (enabled) "重新打开无障碍设置" else "定位无障碍授权",
                        { activity.openAccessibilitySettings() },
                        Modifier.fillMaxWidth(),
                        minHeight = 50.dp,
                        colors = ButtonDefaults.textButtonColors(
                            color = colors.primary,
                            textColor = colors.onPrimary,
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        if (showPanel) "隐藏微信悬浮条" else "显示微信悬浮条",
                        {
                            showPanel = !showPanel
                            Settings.setShowPanel(activity, showPanel)
                            if (showPanel) {
                                auto = false
                                Settings.setAutoNoOverlay(activity, false)
                            }
                        },
                        Modifier.fillMaxWidth(),
                        minHeight = 50.dp,
                        enabled = !auto,
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        if (auto) "关闭无浮窗连跳" else "开启无浮窗连跳",
                        {
                            auto = !auto
                            Settings.setAutoNoOverlay(activity, auto)
                            if (auto) {
                                showPanel = false
                                Settings.setShowPanel(activity, false)
                            }
                        },
                        Modifier.fillMaxWidth(),
                        minHeight = 50.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "开启后回到微信游戏即可自动连跳，游戏画面无悬浮条和标记。切出微信暂停，回本页可关闭。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = colors.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(14.dp))
                    TextButton(
                        if (batteryOk) "已关闭电池优化（不受限制）" else "定位电池优化设置",
                        { activity.openBatterySettings() },
                        Modifier.fillMaxWidth(),
                        minHeight = 50.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "当后台进程被杀时可开启该选项：点击自动定位本应用电池设置，设为「不受限制」或「不优化」。",
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // 说明卡片
            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(Modifier.padding(20.dp)) {
                    Text("开始跳跃", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "在无障碍设置中启用「跳一跳助手」，然后打开微信里的跳一跳，进入单人游戏并使用默认棋子皮肤。",
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "在游戏悬浮条点「识别」预览两点，点「跳一次」试跳，或点「连跳」持续识别并跳跃。",
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = colors.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // 校准卡片
            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(Modifier.padding(20.dp)) {
                    Text("蓄力校准", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("游戏帧率", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Text("${rates[fpsIndex]} 帧/秒", fontSize = 15.sp, color = colors.onSurfaceVariantSummary)
                    }
                    TabRow(
                        tabs = rates.map { "$it" },
                        selectedTabIndex = fpsIndex,
                        onTabSelected = { index ->
                            fpsIndex = index
                            Settings.setFps(activity, rates[index])
                        },
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("长按补偿", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Text(
                            "${if (offset > 0) "+" else ""}$offset ms",
                            fontSize = 15.sp,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                    Slider(
                        value = offset.toFloat(),
                        onValueChange = { Settings.setOffset(activity, it.toInt()) },
                        onValueChangeFinished = { offset = Settings.offset(activity) },
                        valueRange = -80f..80f,
                    )
                    Text(
                        "跳得偏短时增加补偿，偏长时减少。",
                        fontSize = 12.5.sp,
                        color = colors.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(
                            "重置校准",
                            {
                                fpsIndex = 1
                                offset = 0
                                Settings.setFps(activity, 60)
                                Settings.setOffset(activity, 0)
                            },
                            Modifier.weight(1f),
                            minHeight = 44.dp,
                        )
                        TextButton(
                            "刷新状态",
                            {
                                enabled = Settings.isAccessibilityEnabled(activity)
                                batteryOk = activity.isBatteryOptimized()
                            },
                            Modifier.weight(1f),
                            minHeight = 44.dp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 关于卡片
            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(Modifier.padding(20.dp)) {
                    Text("关于", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Spacer(Modifier.height(10.dp))
                    Text("开发者：星和夜、GPT-6.1sol　·　允许二创，禁止商用", fontSize = 13.sp, color = colors.onSurfaceVariantSummary)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(
                            "意见反馈",
                            { activity.openLink("mailto:1727117403@qq.com") },
                            Modifier.weight(1f),
                            minHeight = 44.dp,
                        )
                        TextButton(
                            "个人博客",
                            { activity.openLink("https://xingheye.icu") },
                            Modifier.weight(1f),
                            minHeight = 44.dp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

private fun rateIndexOf(fps: Int): Int = when (fps) {
    30 -> 0
    90 -> 2
    120 -> 3
    else -> 1
}
