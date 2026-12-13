package com.gtxlgy.jumpassist

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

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

/**
 * 悬挂 LifecycleOwner。
 *
 * 直接 import `ViewTreeLifecycleOwner` 在当前 lifecycle 版本里解析不到（KMP 拆包后类在 -android 构件里），
 * 这里用反射调用它的静态 set 方法：签名稳定、运行时一定存在。
 */
private fun attachLifecycleOwner(view: android.view.View, owner: LifecycleOwner) {
    runCatching {
        val type = Class.forName("androidx.lifecycle.ViewTreeLifecycleOwner")
        type.getMethod("set", android.view.View::class.java, LifecycleOwner::class.java)
            .invoke(null, view, owner)
    }.onFailure {
        android.util.Log.w("JumpAssist", "挂载 LifecycleOwner 失败", it)
    }
}

fun createPanelView(context: Context, onClose: () -> Unit): ComposeView {
    val owner = OverlayLifecycleOwner()
    return ComposeView(context).apply {
        attachLifecycleOwner(this, owner)
        setContent { PanelScreen(onClose) }
    }
}

fun Bitmap.toPanelBackdrop() {
    PanelState.backdrop.value = asImageBitmap()
}
