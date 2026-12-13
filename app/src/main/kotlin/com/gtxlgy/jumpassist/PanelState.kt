package com.gtxlgy.jumpassist

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap

/**
 * 悬浮面板的 Compose 状态。服务线程只改数据，Compose 自己重组。
 */
object PanelState {
    val status = mutableStateOf("进入游戏后可识别或跳跃")
    val distance = mutableStateOf("—")
    val duration = mutableStateOf("—")
    val jumps = mutableStateOf("0")
    val bonus = mutableStateOf("")
    val running = mutableStateOf(false)
    val backdrop = mutableStateOf<ImageBitmap?>(null)

    fun sync() {
        val plan = AssistRuntime.plan
        status.value = AssistRuntime.status
        jumps.value = AssistRuntime.jumps.toString()
        running.value = AssistRuntime.running
        distance.value = plan?.let { "%.1f".format(it.distance) } ?: "—"
        duration.value = plan?.let { "${it.durationMs} ms" } ?: "—"
        bonus.value = plan?.bonusLabel.orEmpty()
    }
}
