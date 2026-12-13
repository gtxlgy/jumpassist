package com.gtxlgy.jumpassist

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import com.gtxlgy.jumpassist.JumpService.CapturedFrame

/**
 * 识别状态机：截图 → Rust 识别 → 判稳 → 派发长按 → 等落地。
 *
 * 常量与原版一致：400ms 重试间隔、7 次上限、普通台面 1.1s、加分台 2.7s。
 */
object AssistRuntime {

    enum class Mode { IDLE, PREVIEW, SINGLE, CONTINUOUS }

    fun interface Listener {
        fun onAssistState()
    }

    private const val FRAME_INTERVAL_MS = 400L
    private const val SETTLE_MS = 1100L
    private const val BONUS_SETTLE_MS = 2700L
    private const val MAX_ATTEMPTS = 7

    private val handler = Handler(Looper.getMainLooper())
    private val vision = Executors.newSingleThreadExecutor()
    private val listeners = mutableListOf<Listener>()

    var mode: Mode = Mode.IDLE
        private set
    var status: String = "进入游戏后可识别或跳跃"
        private set
    var jumps: Int = 0
        private set
    var plan: Plan? = null
        private set

    private var token = 0
    private var attempts = 0
    private var autoMode = false
    private var previous: Plan? = null
    private var lastJump: Plan? = null

    val running: Boolean get() = mode != Mode.IDLE

    fun addListener(listener: Listener) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    private fun publish(message: String? = null) {
        if (message != null) status = message
        listeners.toList().forEach { it.onAssistState() }
        PanelState.sync()
    }

    fun start(next: Mode) {
        if (running) return
        val service = JumpService.instance ?: return
        if (service.wechatWindowId() == -1) return
        mode = next
        autoMode = Settings.autoNoOverlay(service)
        jumps = 0
        attempts = 0
        previous = null
        lastJump = null
        plan = null
        val current = ++token
        publish("正在识别棋子和台面")
        step(current)
    }

    fun stop(message: String = "已停止") {
        token++
        mode = Mode.IDLE
        autoMode = false
        previous = null
        lastJump = null
        if (message.isNotEmpty()) status = message
        JumpService.instance?.clearMarkers()
        publish()
    }

    /** 微信进入/离开前台时由服务回调。 */
    fun onForeground(active: Boolean) {
        val service = JumpService.instance ?: return
        if (!active) {
            if (running) stop("微信已离开前台")
            return
        }
        if (Settings.autoNoOverlay(service) && !running) start(Mode.CONTINUOUS)
    }

    private fun step(current: Int) {
        val service = JumpService.instance ?: return
        if (mode == Mode.IDLE || current != token) return
        service.capture { frame ->
            if (mode == Mode.IDLE || current != token) return@capture
            if (frame == null) {
                retry(current, "无法截图")
                return@capture
            }
            service.updatePanelBackdrop(frame)
            vision.execute {
                val result = runCatching {
                    RustCore.plan(
                        frame.pixels,
                        frame.width,
                        frame.height,
                        Settings.fps(service),
                        Settings.offset(service),
                    )
                }.getOrNull()
                handler.post { handle(current, frame, result) }
            }
        }
    }

    private fun handle(current: Int, frame: CapturedFrame, result: Plan?) {
        val service = JumpService.instance ?: return
        if (mode == Mode.IDLE || current != token) return

        if (result == null) {
            previous = null
            retry(current, "未识别到棋子或目标台面")
            return
        }
        if (!result.canJump) {
            previous = null
            retry(current, "目标距离超出可跳范围")
            return
        }
        val last = lastJump
        if (last != null && result.repeats(last)) {
            previous = null
            retry(current, "跳跃后画面未更新")
            return
        }
        val prev = previous
        if (prev == null || !result.agreesWith(prev, 3.5)) {
            previous = result
            retry(current, "画面未稳定")
            return
        }

        plan = result
        attempts = 0
        if (!autoMode) {
            service.showMarkers(result, frame.width, frame.height)
        }
        val summary = "距离 ${"%.1f".format(result.distance)}  ·  长按 ${result.durationMs} ms"

        if (mode == Mode.PREVIEW) {
            publish(summary)
            stop("")
            return
        }

        publish(if (jumps == 0) summary else "已跳 $jumps 次  ·  $summary")
        service.press(result.durationMs) { accepted ->
            if (mode == Mode.IDLE || current != token) return@press
            if (!accepted) {
                stop("系统未接受长按")
                return@press
            }
            jumps++
            if (mode == Mode.SINGLE) {
                service.clearMarkers()
                stop("已长按 ${result.durationMs} ms")
                return@press
            }
            lastJump = result
            previous = null
            service.clearMarkers()
            publish("已跳 $jumps 次  ·  " + if (result.bonus == 0) "等待落地" else "等待${result.bonusLabel}加分")
            handler.postDelayed({ step(current) }, if (result.bonus == 0) SETTLE_MS else BONUS_SETTLE_MS)
        }
    }

    private fun retry(current: Int, reason: String) {
        attempts++
        if (attempts >= MAX_ATTEMPTS) {
            if (autoMode && jumps == 0 && mode == Mode.CONTINUOUS) {
                attempts = 0
                handler.postDelayed({ step(current) }, 1200)
            } else {
                stop("$reason，已停止")
            }
            return
        }
        handler.postDelayed({ step(current) }, FRAME_INTERVAL_MS)
    }
}
