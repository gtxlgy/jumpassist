package com.gtxlgy.jumpassist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 游戏内悬浮条：miuix 卡片 + 原生控件，和首页同一套设计语言。 */
@androidx.compose.runtime.Composable
fun PanelScreen(onClose: () -> Unit) {
    MiuixTheme {
        val colors = MiuixTheme.colorScheme
        val text = MiuixTheme.textStyles
        val running = PanelState.running.value

        Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(if (running) colors.primary else colors.onSurfaceVariantSummary, CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        PanelState.status.value,
                        style = text.Footnote1,
                        color = colors.onSurface,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "✕",
                        style = text.Body2,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.clickable { onClose() }.padding(6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Metric("距离", PanelState.distance.value, Modifier.weight(1f))
                    Metric("长按", PanelState.duration.value, Modifier.weight(1f))
                    Metric("已跳", PanelState.jumps.value, Modifier.weight(1f))
                    if (PanelState.bonus.value.isNotEmpty()) {
                        Metric("加分台", PanelState.bonus.value, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton("识别", { AssistRuntime.start(AssistRuntime.Mode.PREVIEW) }, Modifier.weight(1f), enabled = !running)
                    TextButton("跳一次", { AssistRuntime.start(AssistRuntime.Mode.SINGLE) }, Modifier.weight(1f), enabled = !running)
                    TextButton("连跳", { AssistRuntime.start(AssistRuntime.Mode.CONTINUOUS) }, Modifier.weight(1f), enabled = !running)
                    TextButton("停止", { AssistRuntime.stop("已停止") }, Modifier.weight(1f), enabled = running)
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val text = MiuixTheme.textStyles
    Column(
        modifier
            .background(colors.surfaceContainer, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, style = text.Footnote2, color = colors.onSurfaceVariantSummary)
        Text(
            value,
            style = text.Body2,
            color = colors.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
