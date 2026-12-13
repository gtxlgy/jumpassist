package com.gtxlgy.jumpassist

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewTreeLifecycleOwner

/**
 * 无障碍服务里没有 Activity，ComposeView 需要一个生命周期宿主才不会崩。
 * 这里给悬浮窗配一个常驻 RESUMED 的轻量 LifecycleOwner。
 */
class OverlayLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    init {
        registry.currentState = Lifecycle.State.RESUMED
    }
}

fun createPanelView(context: Context, onClose: () -> Unit): ComposeView {
    val owner = OverlayLifecycleOwner()
    return ComposeView(context).apply {
        ViewTreeLifecycleOwner.set(this, owner)
        setContent { PanelScreen(onClose) }
    }
}

fun Bitmap.toPanelBackdrop() {
    PanelState.backdrop.value = asImageBitmap()
}
