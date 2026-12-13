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
import io.flutter.FlutterInjector
import io.flutter.embedding.android.FlutterView
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.engine.FlutterEngineGroup
import io.flutter.embedding.engine.dart.DartExecutor
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 无障碍服务：只做「看」和「按」两件事，外加管理两个悬浮窗。
 *
 * - 截图 → 缩到 414 宽 → 交给 Dart（Dart 再调 Rust 识别）；
 * - Dart 算好时长 → 这里派发长按；
 * - 悬浮条是一块承载 Flutter 引擎的窗口，创建一次、靠 alpha 显隐，这样 Dart 的 `runApp` 只跑一次；
 * - 起落点标记是原生 View，且必须 `FLAG_NOT_TOUCHABLE`，否则会吃掉无障碍派发的长按。
 */
class JumpService : AccessibilityService() {

    companion object {
        private const val WECHAT = "com.tencent.mm"
        private const val PANEL_HEIGHT_DP = 176
        private const val PANEL_MARGIN_DP = 8
        private const val OVERLAY_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
    }

    private lateinit var windowManager: WindowManager
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager
    private lateinit var settings: SharedPreferences
    private val main = Handler(Looper.getMainLooper())

    private var engine: FlutterEngine? = null
    private var channel: MethodChannel? = null
    private var panelView: FlutterView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelVisible = false
    private var markers: MarkersView? = null

    private var lastPackage = ""
    private var panelDismissed = false
    private var wechatForeground = false
    private var announced: Boolean? = null

    private val refresh = Runnable { evaluate() }

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> main.post(refresh) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WindowManager::class.java)
        power = getSystemService(PowerManager::class.java)
        keyguard = getSystemService(KeyguardManager::class.java)
        settings = Bridge.prefs(this)
        settings.registerOnSharedPreferenceChangeListener(preferenceListener)
        ensureEngine()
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
        hideMarkers()
    }

    override fun onDestroy() {
        if (this::settings.isInitialized) {
            settings.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        }
        hideMarkers()
        panelView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (error: IllegalArgumentException) {
                // 已经被系统移除。
            }
            view.detachFromFlutterEngine()
        }
        panelView = null
        panelParams = null
        engine?.destroy()
        engine = null
        channel = null
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------------- Flutter 引擎 ----------------

    private fun ensureEngine(): FlutterEngine {
        engine?.let { return it }
        val created = FlutterEngineGroup(this)
            .createAndRunEngine(this, overlayEntrypoint())
        created.lifecycleChannel.appIsResumed()
        val methodChannel = MethodChannel(created.dartExecutor.binaryMessenger, Bridge.CHANNEL)
        methodChannel.setMethodCallHandler { call, result -> handleDartCall(call, result) }
        engine = created
        channel = methodChannel
        return created
    }

    /** 自定义入口需要显式给出 bundle 路径（AOT 下该值不参与运行，但构造器要求非空）。 */
    private fun overlayEntrypoint(): DartExecutor.DartEntrypoint {
        val loader = FlutterInjector.instance().flutterLoader()
        val path = runCatching {
            loader.startInitialization(this)
            loader.ensureInitializationComplete(this, null)
            loader.findAppBundlePath()
        }.getOrNull() ?: "flutter_assets/kernel_blob.bin"
        return DartExecutor.DartEntrypoint(path, "overlayMain")
    }

    private fun handleDartCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "vision.capture" -> capture(result)
            "input.press" -> press(call.argument<Int>("duration") ?: 0, result)
            "overlay.markers" -> {
                addMarkers(call)
                result.success(null)
            }
            "overlay.clearMarkers" -> {
                hideMarkers()
                result.success(null)
            }
            "overlay.close" -> {
                panelDismissed = true
                setPanelVisible(false)
                result.success(null)
            }
            "service.status" -> result.success(
                mapOf(
                    "enabled" to true,
                    "batteryOptimized" to power.isIgnoringBatteryOptimizations(packageName),
                    "wechatForeground" to wechatForeground,
                ),
            )
            else -> result.notImplemented()
        }
    }

    // ---------------- 截图 ----------------

    private fun capture(result: MethodChannel.Result) {
        if (!power.isInteractive || keyguard.isKeyguardLocked) {
            result.success(null)
            return
        }
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val payload = try {
                        frame(screenshot)
                    } catch (error: RuntimeException) {
                        null
                    }
                    result.success(payload)
                }

                override fun onFailure(errorCode: Int) {
                    result.success(null)
                }
            })
        } catch (error: Exception) {
            result.success(null)
        }
    }

    private fun frame(screenshot: ScreenshotResult): Map<String, Any>? {
        val buffer: HardwareBuffer = screenshot.hardwareBuffer
        try {
            val wrapped = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace) ?: return null
            try {
                val width = Bridge.FRAME_WIDTH
                val height = (wrapped.height * width.toFloat() / wrapped.width).roundToInt()
                if (height < width * 1.35f || height > width * 3) return null
                val scaled = Bitmap.createScaledBitmap(wrapped, width, height, true)
                try {
                    val pixels = IntArray(width * height)
                    scaled.getPixels(pixels, 0, width, 0, 0, width, height)
                    return mapOf("width" to width, "height" to height, "pixels" to pixels)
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

    private fun press(duration: Int, result: MethodChannel.Result) {
        val screen = screenSize()
        var y = screen.y * 0.75f
        if (panelVisible) {
            panelParams?.let { params ->
                val panelTop = (screen.y - params.y - params.height).toFloat()
                y = min(y, panelTop - dp(24).toFloat())
            }
        }
        if (duration <= 0 || y < screen.y * 0.55f) {
            result.success(false)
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
                    if (answered.compareAndSet(false, true)) result.success(true)
                }

                override fun onCancelled(description: GestureDescription?) {
                    if (answered.compareAndSet(false, true)) result.success(false)
                }
            },
            main,
        )
        if (!accepted && answered.compareAndSet(false, true)) result.success(false)
    }

    // ---------------- 窗口判定 ----------------

    @Suppress("DEPRECATION")
    private fun screenSize(): Point {
        val size = Point()
        windowManager.defaultDisplay.getRealSize(size)
        return size
    }

    /** 当前是否有一块「整屏竖屏的微信窗口」在前台；返回窗口 id，-1 表示没有。 */
    private fun wechatWindow(): Int {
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

    private fun isWeChat(node: AccessibilityNodeInfo): Boolean =
        WECHAT.contentEquals(node.packageName)

    private fun evaluate() {
        if (!this::settings.isInitialized) return
        val active = wechatWindow()
        val foreground = active != -1
        val auto = settings.getBoolean(Bridge.AUTO_NO_OVERLAY, false)
        val wantsPanel = settings.getBoolean(Bridge.SHOW_PANEL, true)

        if (foreground != wechatForeground) {
            wechatForeground = foreground
            if (!foreground) {
                panelDismissed = false
                hideMarkers()
            }
            announce(foreground)
        }
        setPanelVisible(foreground && !auto && wantsPanel && !panelDismissed)
    }

    private fun announce(foreground: Boolean) {
        if (announced == foreground) return
        announced = foreground
        channel?.invokeMethod("foreground", foreground)
    }

    // ---------------- 悬浮窗 ----------------

    /** 悬浮窗只创建一次：Flutter 引擎需要常驻视图，Dart 的 `runApp` 也才能只跑一次。 */
    private fun ensurePanel(): Boolean {
        panelView?.let { return true }
        val view = FlutterView(this)
        view.attachToFlutterEngine(ensureEngine())
        val params = WindowManager.LayoutParams(
            screenSize().x - dp(24),
            dp(PANEL_HEIGHT_DP),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            OVERLAY_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(PANEL_MARGIN_DP)
            alpha = 0f
        }
        return try {
            windowManager.addView(view, params)
            panelView = view
            panelParams = params
            // 视图挂好之后再通知 Dart 起界面：没有 implicit view 时 runApp 会抛异常。
            channel?.invokeMethod("panel.attach", null)
            true
        } catch (error: RuntimeException) {
            view.detachFromFlutterEngine()
            false
        }
    }

    private fun setPanelVisible(visible: Boolean) {
        if (visible && !ensurePanel()) return
        val params = panelParams ?: return
        params.alpha = if (visible) 1f else 0f
        params.flags = if (visible) {
            OVERLAY_FLAGS
        } else {
            OVERLAY_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        panelView?.let { view ->
            try {
                windowManager.updateViewLayout(view, params)
            } catch (error: IllegalArgumentException) {
                // 窗口已被移除。
            }
        }
        panelVisible = visible
    }

    private fun addMarkers(call: MethodCall) {
        val startX = call.argument<Number>("startX")?.toDouble() ?: return
        val startY = call.argument<Number>("startY")?.toDouble() ?: return
        val goalX = call.argument<Number>("goalX")?.toDouble() ?: return
        val goalY = call.argument<Number>("goalY")?.toDouble() ?: return
        val frameWidth = call.argument<Number>("frameWidth")?.toInt() ?: return
        val frameHeight = call.argument<Number>("frameHeight")?.toInt() ?: return
        hideMarkers()
        val screen = screenSize()
        val view = MarkersView(this, screen.x, screen.y, startX, startY, goalX, goalY, frameWidth, frameHeight)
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
            // 标记画不出来不影响主流程。
        }
    }

    private fun hideMarkers() {
        val view = markers ?: return
        try {
            windowManager.removeView(view)
        } catch (error: IllegalArgumentException) {
            // 已经被系统移除。
        }
        markers = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
