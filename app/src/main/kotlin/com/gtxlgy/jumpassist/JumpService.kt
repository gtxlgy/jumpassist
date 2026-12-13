package com.gtxlgy.jumpassist

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.hardware.HardwareBuffer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.platform.ComposeView
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 无障碍服务：截图、派发长按、管理悬浮窗和标记层。
 *
 * 和上一版相比，悬浮条不再塞 Flutter 引擎，改成原生 [OverlayPanel]：
 * 启动零延迟、不额外吃 30MB 内存，玻璃直接画在 Canvas 上。
 */
class JumpService : AccessibilityService() {

    companion object {
        private const val WECHAT = "com.tencent.mm"
        private const val PANEL_HEIGHT_DP = 196
        private const val PANEL_MARGIN_DP = 8
        private const val FRAME_WIDTH = 414
        private const val OVERLAY_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        @Volatile
        var instance: JumpService? = null
            private set
    }

    data class CapturedFrame(val width: Int, val height: Int, val pixels: IntArray)

    private lateinit var windowManager: WindowManager
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager
    private lateinit var prefs: SharedPreferences
    private val main = Handler(Looper.getMainLooper())

    private var panel: ComposeView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelVisible = false
    private var markers: MarkersView? = null

    private var lastPackage = ""
    private var panelDismissed = false
    private var wechatForeground = false
    private var announced: Boolean? = null

    private val refresh = Runnable { evaluate() }
    private val prefListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> main.post(refresh) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WindowManager::class.java)
        power = getSystemService(PowerManager::class.java)
        keyguard = getSystemService(KeyguardManager::class.java)
        prefs = Settings.prefs(this)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        evaluate()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event != null && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.let { name ->
                if (name.isNotEmpty() && name != packageName && name != "com.android.systemui") {
                    lastPackage = name
                }
            }
        }
        main.removeCallbacks(refresh)
        main.postDelayed(refresh, 100)
    }

    override fun onInterrupt() {
        setPanelVisible(false)
        clearMarkers()
    }

    override fun onDestroy() {
        instance = null
        if (this::prefs.isInitialized) prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        clearMarkers()
        panel?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (error: IllegalArgumentException) {
                // 已被系统移除
            }
        }
        panel = null
        panelParams = null
        AssistRuntime.stop("")
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------------- 截图 ----------------

    fun capture(callback: (CapturedFrame?) -> Unit) {
        if (!power.isInteractive || keyguard.isKeyguardLocked) {
            callback(null)
            return
        }
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    callback(runCatching { frame(screenshot) }.getOrNull())
                }

                override fun onFailure(errorCode: Int) {
                    callback(null)
                }
            })
        } catch (error: Exception) {
            callback(null)
        }
    }

    private fun frame(screenshot: ScreenshotResult): CapturedFrame? {
        val buffer: HardwareBuffer = screenshot.hardwareBuffer
        try {
            val wrapped = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace) ?: return null
            try {
                val height = (wrapped.height * FRAME_WIDTH.toFloat() / wrapped.width).roundToInt()
                if (height < FRAME_WIDTH * 1.35f || height > FRAME_WIDTH * 3) return null
                val scaled = Bitmap.createScaledBitmap(wrapped, FRAME_WIDTH, height, true)
                try {
                    val pixels = IntArray(FRAME_WIDTH * height)
                    scaled.getPixels(pixels, 0, FRAME_WIDTH, 0, 0, FRAME_WIDTH, height)
                    return CapturedFrame(FRAME_WIDTH, height, pixels)
                } finally {
                    if (scaled !== wrapped) scaled.recycle()
                }
            } finally {
                wrapped.recycle()
            }
        } finally {
            buffer.close()
        }
    }

    // ---------------- 派发长按 ----------------

    fun press(duration: Int, callback: (Boolean) -> Unit) {
        val screen = screenSize()
        var y = screen.y * 0.75f
        if (panelVisible) {
            panelParams?.let { params ->
                val panelTop = (screen.y - params.y - params.height).toFloat()
                y = min(y, panelTop - dp(24).toFloat())
            }
        }
        if (duration <= 0 || y < screen.y * 0.55f) {
            callback(false)
            return
        }
        val path = Path().apply { moveTo(screen.x * 0.5f, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration.toLong()))
            .build()
        val answered = AtomicBoolean(false)
        val accepted = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(description: GestureDescription?) {
                    if (answered.compareAndSet(false, true)) callback(true)
                }

                override fun onCancelled(description: GestureDescription?) {
                    if (answered.compareAndSet(false, true)) callback(false)
                }
            },
            main,
        )
        if (!accepted && answered.compareAndSet(false, true)) callback(false)
    }

    // ---------------- 窗口判定 ----------------

    @Suppress("DEPRECATION")
    fun screenSize(): Point {
        val size = Point()
        windowManager.defaultDisplay.getRealSize(size)
        return size
    }

    /** 当前整屏竖屏的微信窗口 id；-1 表示微信不在前台。 */
    fun wechatWindowId(): Int {
        if (!power.isInteractive || keyguard.isKeyguardLocked) return -1
        val screen = screenSize()
        if (screen.x >= screen.y) return -1
        var fallbackWeChat = -1
        var fallbackUnknown = -1
        val active = windows
        try {
            for (window in active) {
                if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val bounds = Rect()
                window.getBoundsInScreen(bounds)
                if (bounds.width() < screen.x * 0.90f || bounds.height() < screen.y * 0.75f) continue
                val root = window.root
                if (root != null) {
                    try {
                        if (isWeChat(root)) {
                            if (window.isFocused) return window.id
                            if (fallbackWeChat == -1) fallbackWeChat = window.id
                        } else if (window.isFocused) {
                            return -1
                        }
                    } finally {
                        root.recycle()
                    }
                } else if (window.isFocused) {
                    if (activeRootIsWeChat() || WECHAT == lastPackage) return window.id
                } else if (fallbackUnknown == -1 && WECHAT == lastPackage) {
                    fallbackUnknown = window.id
                }
            }
        } finally {
            for (window in active) window.recycle()
        }
        return if (fallbackWeChat != -1) fallbackWeChat else fallbackUnknown
    }

    private fun activeRootIsWeChat(): Boolean {
        val root = rootInActiveWindow ?: return false
        return try {
            isWeChat(root)
        } finally {
            root.recycle()
        }
    }

    private fun isWeChat(node: AccessibilityNodeInfo): Boolean = WECHAT.contentEquals(node.packageName)

    private fun evaluate() {
        if (!this::prefs.isInitialized) return
        val foreground = wechatWindowId() != -1
        val auto = Settings.autoNoOverlay(this)
        val wantsPanel = Settings.showPanel(this)

        if (foreground != wechatForeground) {
            wechatForeground = foreground
            if (!foreground) {
                panelDismissed = false
                clearMarkers()
            }
            announce(foreground)
            AssistRuntime.onForeground(foreground)
        }
        setPanelVisible(foreground && !auto && wantsPanel && !panelDismissed)
    }

    private fun announce(foreground: Boolean) {
        if (announced == foreground) return
        announced = foreground
    }

    // ---------------- 悬浮条 ----------------

    fun dismissPanel() {
        panelDismissed = true
        setPanelVisible(false)
    }

    private fun setPanelVisible(visible: Boolean) {
        if (visible && panel == null && createPanel() == null) return
        val view = panel ?: return
        val params = panelParams ?: return
        params.alpha = if (visible) 1f else 0f
        params.flags = if (visible) OVERLAY_FLAGS else OVERLAY_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        try {
            windowManager.updateViewLayout(view, params)
        } catch (error: IllegalArgumentException) {
            return
        }
        panelVisible = visible
    }

    private fun createPanel(): ComposeView? {
        val screen = screenSize()
        val view = createPanelView(this) { dismissPanel() }
        val params = WindowManager.LayoutParams(
            screen.x - dp(24),
            dp(PANEL_HEIGHT_DP.toFloat()),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            OVERLAY_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(PANEL_MARGIN_DP.toFloat())
            alpha = 0f
        }
        return try {
            windowManager.addView(view, params)
            panel = view
            panelParams = params
            PanelState.sync()
            view
        } catch (error: RuntimeException) {
            null
        }
    }

    /** 用最新一帧画面给悬浮条做「真实背景」：裁出面板所在区域，降采样当模糊层。 */
    fun updatePanelBackdrop(frame: CapturedFrame) {
        val view = panel ?: return
        if (!panelVisible) return
        val screen = screenSize()
        val sx = frame.width.toFloat() / screen.x
        val sy = frame.height.toFloat() / screen.y
        val panelWidth = screen.x - dp(24)
        val left = ((screen.x - panelWidth) / 2f * sx).roundToInt()
        val top = ((screen.y - dp(PANEL_MARGIN_DP.toFloat()) - dp(PANEL_HEIGHT_DP.toFloat())) * sy).roundToInt()
        val width = (panelWidth * sx).roundToInt().coerceAtLeast(1)
        val height = (dp(PANEL_HEIGHT_DP.toFloat()) * sy).roundToInt().coerceAtLeast(1)
        if (left < 0 || top < 0 || left + width > frame.width || top + height > frame.height) return

        val crop = IntArray(width * height)
        for (row in 0 until height) {
            System.arraycopy(
                frame.pixels,
                (top + row) * frame.width + left,
                crop,
                row * width,
                width,
            )
        }
        val bitmap = Bitmap.createBitmap(crop, width, height, Bitmap.Config.ARGB_8888)
        val tiny = blur(bitmap, 2)
        if (tiny !== bitmap) bitmap.recycle()
        tiny.toPanelBackdrop()
    }

    // ---------------- 标记层 ----------------

    fun showMarkers(plan: Plan, frameWidth: Int, frameHeight: Int) {
        clearMarkers()
        val screen = screenSize()
        val view = MarkersView(this, screen.x, screen.y, plan, frameWidth, frameHeight)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            OVERLAY_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.LEFT }
        try {
            windowManager.addView(view, params)
            markers = view
        } catch (error: RuntimeException) {
            // 标记画不出来不影响主流程
        }
    }

    fun clearMarkers() {
        val view = markers ?: return
        try {
            windowManager.removeView(view)
        } catch (error: IllegalArgumentException) {
            // 已被移除
        }
        markers = null
    }

    /** 降采样再放大＝廉价模糊，交给 Compose 侧当玻璃背景。 */
    private fun blur(source: Bitmap, factor: Int): Bitmap {
        val w = (source.width / factor).coerceAtLeast(1)
        val h = (source.height / factor).coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
