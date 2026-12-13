package com.gtxlgy.jumpassist

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import kotlin.math.roundToInt

private fun dp(context: Context, value: Float) = Theme.dp(context, value).toFloat()

/** 开关：胶囊轨道 + 圆形滑块，220ms 缓动。 */
class HyperToggle(context: Context) : View(context) {

    var checked: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            animateTo(if (value) 1f else 0f)
        }
    var onChanged: ((Boolean) -> Unit)? = null

    private var progress = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val curve = PathInterpolator(0.2f, 0f, 0f, 1f)
    private var animator: ValueAnimator? = null

    private fun animateTo(target: Float) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(progress, target).apply {
            duration = 220
            interpolator = curve
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(dp(context, 50f).toInt(), dp(context, 30f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        val radius = h / 2f
        val track = lerpColor(0x30F3F8F6, Theme.ACCENT, progress)
        paint.color = track
        canvas.drawRoundRect(RectF(0f, 0f, w, h), radius, radius, paint)

        val thumb = h - dp(context, 6f)
        val left = dp(context, 3f) + (w - thumb - dp(context, 6f)) * progress
        paint.color = if (progress > 0.5f) Theme.INK else Theme.TEXT
        canvas.drawCircle(left + thumb / 2f, h / 2f, thumb / 2f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            if (isEnabled) {
                checked = !checked
                onChanged?.invoke(checked)
                performClick()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

/** 分段控件：4 档帧率，滑块平移。 */
class SegmentedControl(context: Context) : View(context) {

    var items: List<String> = emptyList()
    var selected: Int = 0
        set(value) {
            field = value
            invalidate()
        }
    var onSelect: ((Int) -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = dp(context, 13f)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(width, dp(context, 44f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        if (items.isEmpty()) return
        val h = height.toFloat()
        val w = width.toFloat()
        val radius = h / 2f
        paint.color = 0x22F3F8F6
        canvas.drawRoundRect(RectF(0f, 0f, w, h), radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(context, 1f)
        paint.color = 0x24FFFFFF
        canvas.drawRoundRect(RectF(0.5f, 0.5f, w - 0.5f, h - 0.5f), radius, radius, paint)
        paint.style = Paint.Style.FILL

        val cell = w / items.size
        val pillLeft = cell * selected + dp(context, 3f)
        val pillRight = cell * (selected + 1) - dp(context, 3f)
        paint.shader = LinearGradient(
            0f, dp(context, 3f), 0f, h - dp(context, 3f),
            intArrayOf(0xFF2CE3BE.toInt(), 0xFF0EA98D.toInt()), null, Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(
            RectF(pillLeft, dp(context, 4f), pillRight, h - dp(context, 4f)),
            radius, radius, paint,
        )
        paint.shader = null

        val baseline = h / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        for (index in items.indices) {
            textPaint.color = if (index == selected) 0xFF04211B.toInt() else Theme.TEXT_2
            canvas.drawText(items[index], cell * index + cell / 2f, baseline, textPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP && items.isNotEmpty()) {
            val index = (event.x / (width.toFloat() / items.size)).toInt().coerceIn(0, items.lastIndex)
            if (index != selected) {
                selected = index
                onSelect?.invoke(index)
            }
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

/** 滑杆：粗轨道 + 渐变填充 + 大滑块。 */
class HyperSlider(context: Context) : View(context) {

    var min: Float = -80f
    var max: Float = 80f
    var value: Float = 0f
        set(v) {
            field = v.coerceIn(min, max)
            invalidate()
        }
    var onChanged: ((Float) -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(context, 44f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        val trackHeight = dp(context, 16f)
        val top = (h - trackHeight) / 2f
        val radius = trackHeight / 2f

        paint.color = 0x28F3F8F6
        canvas.drawRoundRect(RectF(0f, top, w, top + trackHeight), radius, radius, paint)

        val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)
        val thumbRadius = dp(context, 14f)
        val centre = thumbRadius + (w - thumbRadius * 2f) * fraction
        paint.shader = LinearGradient(
            0f, 0f, w, 0f,
            intArrayOf(Theme.ACCENT_DEEP, Theme.ACCENT), null, Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(
            RectF(0f, top, centre.coerceAtLeast(radius), top + trackHeight),
            radius, radius, paint,
        )
        paint.shader = null

        paint.color = 0xFFF3F8F6.toInt()
        canvas.drawCircle(centre, h / 2f, thumbRadius, paint)
        paint.color = 0x6619D3AE
        canvas.drawCircle(centre, h / 2f, thumbRadius + dp(context, 2f), paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val thumbRadius = dp(context, 14f)
                val usable = width - thumbRadius * 2f
                if (usable > 0) {
                    val fraction = ((event.x - thumbRadius) / usable).coerceIn(0f, 1f)
                    val next = min + fraction * (max - min)
                    if (next != value) {
                        value = next
                        onChanged?.invoke(value)
                    }
                }
            }
            MotionEvent.ACTION_UP -> performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

/** 蓄力曲线：长按时长 → 屏幕距离。 */
class CurveView(context: Context) : View(context) {

    var values: FloatArray = FloatArray(0)
        set(value) {
            field = value
            invalidate()
        }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(context, 2.4f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Theme.ACCENT
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        if (values.size < 2) return
        val max = values.max().coerceAtLeast(0.001f)
        val w = width.toFloat()
        val h = height.toFloat()
        val stepX = w / (values.size - 1)

        val path = android.graphics.Path()
        for (i in values.indices) {
            val x = i * stepX
            val y = h - (values[i] / max) * (h - dp(context, 8f)) - dp(context, 4f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val area = android.graphics.Path(path)
        area.lineTo(w, h)
        area.lineTo(0f, h)
        area.close()

        fill.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(0x4619D3AE, 0x0019D3AE), null, Shader.TileMode.CLAMP,
        )
        canvas.drawPath(area, fill)
        fill.shader = null
        canvas.drawPath(path, line)
    }
}

/** 页面背景：深色渐变 + 三团环境光。 */
class BackdropView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = LinearGradient(
            0f, 0f, w * 0.4f, h,
            intArrayOf(Theme.INK, Theme.INK_DEEP), null, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, paint)

        halo(canvas, w * 0.9f, h * 0.04f, w * 0.72f, Theme.ACCENT, 40)
        halo(canvas, w * 0.02f, h * 0.72f, w * 0.85f, Theme.WARM, 24)
        halo(canvas, w * 0.5f, h * 1.02f, w * 0.9f, Theme.ACCENT_DEEP, 52)
        paint.shader = null
    }

    private fun halo(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, alpha: Int) {
        paint.shader = RadialGradient(
            x, y, radius,
            intArrayOf(color.withAlpha(alpha), color.withAlpha(0)),
            null, Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(x, y, radius, paint)
    }
}

fun Int.withAlpha(alpha: Int): Int = (this and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

fun lerpColor(from: Int, to: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    fun channel(shift: Int): Int {
        val a = (from shr shift) and 0xFF
        val b = (to shr shift) and 0xFF
        return (a + (b - a) * f).roundToInt().coerceIn(0, 255)
    }
    return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}
