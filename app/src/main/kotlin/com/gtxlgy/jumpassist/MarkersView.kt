package com.gtxlgy.jumpassist

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import android.view.View
import kotlin.math.roundToInt

/**
 * 起落点标记：整屏、不可触摸的原生 View。
 *
 * 必须 `FLAG_NOT_TOUCHABLE`，否则无障碍派发的长按会被它吃掉，游戏收不到触摸。
 */
class MarkersView(
    context: Context,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val plan: Plan,
    private val frameWidth: Int,
    private val frameHeight: Int,
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        if (frameWidth <= 0 || frameHeight <= 0) return
        val sx = screenWidth.toFloat() / frameWidth
        val sy = screenHeight.toFloat() / frameHeight
        val x1 = (plan.startX * sx).toFloat()
        val y1 = (plan.startY * sy).toFloat()
        val x2 = (plan.goalX * sx).toFloat()
        val y2 = (plan.goalY * sy).toFloat()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2f)
        paint.color = 0xddffffff.toInt()
        canvas.drawLine(x1, y1, x2, y2, paint)

        mark(canvas, x1, y1, Theme.Accent.toArgb(), "起点")
        mark(canvas, x2, y2, Theme.Warm.toArgb(), "落点")
    }

    private fun mark(canvas: Canvas, x: Float, y: Float, color: Int, label: String) {
        paint.style = Paint.Style.FILL
        paint.color = 0xffffffff.toInt()
        canvas.drawCircle(x, y, dp(7f), paint)
        paint.color = color
        canvas.drawCircle(x, y, dp(5f), paint)

        paint.textSize = dp(12f)
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(3f)
        paint.color = 0xffffffff.toInt()
        canvas.drawText(label, x + dp(8f), y - dp(6f), paint)

        paint.style = Paint.Style.FILL
        paint.color = Theme.Ink.toArgb()
        canvas.drawText(label, x + dp(8f), y - dp(6f), paint)
    }

    private fun dp(value: Float): Float = (value * density).roundToInt().toFloat()
}
