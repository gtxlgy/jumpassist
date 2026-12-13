package com.gtxlgy.jumpassist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 游戏内悬浮条：miuix 卡片 + 列表行 + 按钮，和首页同一套组件。 */
@Composable
fun PanelScreen(onClose: () -> Unit) {
    MiuixTheme {
        val colors = MiuixTheme.colorScheme
        val running = PanelState.running.value

        Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                BasicComponent(
                    title = PanelState.status.value,
                    summary = "距离 ${PanelState.distance.value} · 长按 ${PanelState.duration.value} · 已跳 ${PanelState.jumps.value}",
                    startAction = {
                        Text(
                            if (running) "●" else "○",
                            color = if (running) colors.primary else colors.onSurfaceVariantSummary,
                        )
                    },
                    endActions = {
                        Text(
                            "关闭",
                            color = colors.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    },
                    onClick = onClose,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextButton(
                        "识别",
                        { AssistRuntime.start(AssistRuntime.Mode.PREVIEW) },
                        Modifier.weight(1f),
                        enabled = !running,
                    )
                    TextButton(
                        "跳一次",
                        { AssistRuntime.start(AssistRuntime.Mode.SINGLE) },
                        Modifier.weight(1f),
                        enabled = !running,
                    )
                    TextButton(
                        "连跳",
                        { AssistRuntime.start(AssistRuntime.Mode.CONTINUOUS) },
                        Modifier.weight(1f),
                        enabled = !running,
                    )
                    TextButton(
                        "停止",
                        { AssistRuntime.stop("已停止") },
                        Modifier.weight(1f),
                        enabled = running,
                    )
                }
            }
        }
    }
}
