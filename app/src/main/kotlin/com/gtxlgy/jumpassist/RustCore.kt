package com.gtxlgy.jumpassist

import kotlin.math.hypot

/** 一次识别的结果。字段顺序和 Rust `nativePlan` 的 10 个 double 一一对应。 */
data class Plan(
    val startX: Double,
    val startY: Double,
    val goalX: Double,
    val goalY: Double,
    val distance: Double,
    val durationMs: Int,
    val bonus: Int,
    val signature: Int,
    val scale: Double,
) {
    val canJump: Boolean get() = durationMs > 0

    val bonusLabel: String
        get() = when (bonus) {
            1 -> "鲁班"
            2 -> "微信支付"
            3 -> "粉色礼盒"
            4 -> "魔方"
            5 -> "唱片机"
            else -> ""
        }

    /** 两帧是否落在同一个位置（画面稳定判定）。 */
    fun agreesWith(other: Plan, tolerance: Double): Boolean =
        hypot(startX - other.startX, startY - other.startY) <= tolerance &&
            hypot(goalX - other.goalX, goalY - other.goalY) <= tolerance

    /** 是否还是跳之前那帧画面（位置没变且分数没变）。 */
    fun repeats(other: Plan): Boolean = agreesWith(other, 6.0) && signature == other.signature
}

/** Rust 核心的 JNI 绑定。 */
object RustCore {

    init {
        System.loadLibrary("jump_core")
    }

    @JvmStatic
    private external fun nativePlan(
        pixels: IntArray,
        width: Int,
        height: Int,
        fps: Int,
        offset: Int,
    ): DoubleArray?

    private external fun nativeDistance(milliseconds: Int, fps: Int): Double
    private external fun nativeDuration(distance: Double, fps: Int, offset: Int): Int

    fun plan(pixels: IntArray, width: Int, height: Int, fps: Int, offset: Int): Plan? {
        val values = nativePlan(pixels, width, height, fps, offset) ?: return null
        if (values.size < 10 || values[0] != 1.0) return null
        return Plan(
            startX = values[1],
            startY = values[2],
            goalX = values[3],
            goalY = values[4],
            distance = values[5],
            durationMs = values[6].toInt(),
            bonus = values[7].toInt(),
            signature = values[8].toInt(),
            scale = values[9],
        )
    }

    fun distanceAt(milliseconds: Int, fps: Int): Double = nativeDistance(milliseconds, fps)

    fun durationFor(distance: Double, fps: Int, offset: Int): Int =
        nativeDuration(distance, fps, offset)
}
