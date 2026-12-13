package com.gtxlgy.jumpassist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 游戏内悬浮条：和首页同一套 miuix 卡片与按钮。 */
@Composable
fun PanelScreen(onClose: () -> Unit) {
    MiuixTheme {
        val colors = MiuixTheme.colorScheme
        val running = PanelState.running.value

        Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Column {
                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    BasicComponent(
                        title = PanelState.status.value,
                        summary = "距离 ${PanelState.distance.value} · 长按 ${PanelState.duration.value} · 已跳 ${PanelState.jumps.value}",
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton("识别", { AssistRuntime.start(AssistRuntime.Mode.PREVIEW) }, Modifier.weight(1f), enabled = !running)
                        TextButton("跳一次", { AssistRuntime.start(AssistRuntime.Mode.SINGLE) }, Modifier.weight(1f), enabled = !running)
                        TextButton("连跳", { AssistRuntime.start(AssistRuntime.Mode.CONTINUOUS) }, Modifier.weight(1f), enabled = !running)
                        TextButton("停止", { AssistRuntime.stop("已停止") }, Modifier.weight(1f), enabled = running)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        "收起",
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.clickable { onClose() }.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
