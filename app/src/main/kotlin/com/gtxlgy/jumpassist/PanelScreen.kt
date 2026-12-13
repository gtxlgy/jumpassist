package com.gtxlgy.jumpassist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * 游戏内悬浮条：玻璃背面就是最新一帧游戏画面（服务裁好传进来），
 * 折射、模糊、着色全部交给 kyant 的 backdrop 库。
 */
@Composable
fun PanelScreen(onClose: () -> Unit) {
    val image = PanelState.backdrop.value
    val backdrop = rememberCanvasBackdrop {
        image?.let {
            drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
        }
    }
    val shape = RoundedCornerShape(28.dp)

    Box(Modifier.padding(horizontal = 12.dp, vertical = 16.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(6.dp.toPx())
                        lens(12.dp.toPx(), 24.dp.toPx())
                    },
                )
                .background(Color(0xB408110F), shape)
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.26f),
                        ),
                    ),
                    shape,
                )
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(if (PanelState.running.value) Theme.Accent else Theme.Text3, CircleShape))
                Spacer(Modifier.width(8.dp))
                BasicText(
                    PanelState.status.value,
                    style = TextStyle(color = Theme.Text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                BasicText(
                    "✕",
                    style = TextStyle(color = Theme.Text3, fontSize = 15.sp),
                    modifier = Modifier.clickable { onClose() }.padding(6.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("距离", PanelState.distance.value, Modifier.weight(1f))
                Metric("长按", PanelState.duration.value, Modifier.weight(1f))
                Metric("已跳", PanelState.jumps.value, Modifier.weight(1f))
                if (PanelState.bonus.value.isNotEmpty()) {
                    Metric("加分台", PanelState.bonus.value, Modifier.weight(1f), accent = true)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val running = PanelState.running.value
                Action("识别", !running, Modifier.weight(1f)) {
                    AssistRuntime.start(AssistRuntime.Mode.PREVIEW)
                }
                Action("跳一次", !running, Modifier.weight(1f), primary = true) {
                    AssistRuntime.start(AssistRuntime.Mode.SINGLE)
                }
                Action("连跳", !running, Modifier.weight(1f), primary = true) {
                    AssistRuntime.start(AssistRuntime.Mode.CONTINUOUS)
                }
                Action("停止", running, Modifier.weight(1f), danger = true) {
                    AssistRuntime.stop("已停止")
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Column(
        modifier
            .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        BasicText(label, style = TextStyle(color = Theme.Text3, fontSize = 10.5.sp))
        BasicText(
            value,
            style = TextStyle(
                color = if (accent) Theme.Accent else Theme.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun Action(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    onTap: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .height(46.dp)
            .background(
                when {
                    primary -> Brush.verticalGradient(listOf(Color(0xFF2CE3BE), Color(0xFF0EA98D)))
                    danger -> Brush.linearGradient(listOf(Theme.Danger.copy(alpha = 0.20f), Theme.Danger.copy(alpha = 0.20f)))
                    else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.10f)))
                },
                shape,
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .clickable(enabled = enabled) { onTap() },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = TextStyle(
                color = when {
                    primary -> Color(0xFF04211B)
                    danger -> Theme.Danger
                    else -> Theme.Text
                },
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
