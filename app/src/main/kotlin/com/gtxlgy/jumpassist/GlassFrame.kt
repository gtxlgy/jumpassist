package com.gtxlgy.jumpassist

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * 液体玻璃容器：Kotlin 版 kyant 玻璃。
 *
 * 构成和 Compose 版一致：背景模糊层 + 双向渐变底色 + 顶部反光 + 方向性描边 + 柔和投影。
 * 模糊层是外部传进来的位图（游戏画面截图或应用自己的背景），这里只负责裁切和叠加。
 */
open class GlassFrame(context: Context) : FrameLayout(context) {

    var radiusDp: Float = Theme.RADIUS_CARD
    var tintColor: Int = 0
    var glowColor: Int = 0

    /** 叠在背景层上的压暗/着色层（悬浮条用它保证文字可读）。 */
    var scrimColor: Int = 0
    var shadowAlpha: Int = 60

    /** 已经模糊好的背景位图；为空时只用渐变底色。 */
    var backdrop: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }

    private val path = Path()
    private val rect = RectF()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = Theme.dp(context, 1f).toFloat().coerceAtLeast(1f)
    }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    init {
        setWillNotDraw(false)
        clipChildren = true
    }

    override fun onDraw(canvas: Canvas) {
        val radius = Theme.dp(context, radiusDp).toFloat()
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        path.reset()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)

        // 柔和投影：两圈低透明度，避免模糊阴影带来的离屏渲染。
        if (shadowAlpha > 0) {
            shadow.style = Paint.Style.FILL
            val offset = Theme.dp(context, 6f).toFloat()
            for (i in 1..2) {
                shadow.color = (shadowAlpha / (i * 2)) shl 24
                rect.set(
                    -i * 2f, offset - i * 2f,
                    width + i * 2f, height + offset + i * 2f,
                )
                canvas.drawRoundRect(rect, radius + i * 2f, radius + i * 2f, shadow)
            }
            rect.set(0f, 0f, width.toFloat(), height.toFloat())
        }

        canvas.save()
        canvas.clipPath(path)

        backdrop?.let { bitmap ->
            bitmapPaint.alpha = 235
            canvas.drawBitmap(bitmap, null, rect, bitmapPaint)
        }

        if (scrimColor != 0) {
            fill.color = scrimColor
            canvas.drawRect(rect, fill)
        }

        val base = if (tintColor == 0) 0x14FFFFFF else blend(tintColor, 0x2E)
        val deep = if (tintColor == 0) 0x08FFFFFF else blend(tintColor, 0x12)
        fill.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(base, deep), null, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect, fill)
        fill.shader = null

        shine.shader = LinearGradient(
            0f, 0f, 0f, height * 0.62f,
            0x1FFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect, shine)
        shine.shader = null

        if (glowColor != 0) {
            shine.shader = LinearGradient(
                0f, height.toFloat(), 0f, height * 0.35f,
                blend(glowColor, 0x40), 0x00FFFFFF, Shader.TileMode.CLAMP,
            )
            canvas.drawRect(rect, shine)
            shine.shader = null
        }
        canvas.restore()

        // 描边：左上最亮、中部最暗、右下回亮，模拟光线绕过玻璃边缘的折射。
        rim.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(0x6EFFFFFF, 0x12FFFFFF, 0x40FFFFFF), floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(path, rim)
        rim.shader = null
    }

    /** 用白色按比例混合出半透明叠加色。 */
    private fun blend(color: Int, alpha: Int): Int {
        val a = (android.graphics.Color.alpha(color) * alpha / 255)
        return android.graphics.Color.argb(
            a.coerceIn(0, 255),
            android.graphics.Color.red(color),
            android.graphics.Color.green(color),
            android.graphics.Color.blue(color),
        )
    }

    /** 给面板做一次廉价的「模糊」：降采样再放大，硬件绘制下几乎零成本。 */
    companion object {
        fun blur(source: Bitmap, factor: Int = 8): Bitmap {
            val w = abs(source.width / factor).coerceAtLeast(1)
            val h = abs(source.height / factor).coerceAtLeast(1)
            return Bitmap.createScaledBitmap(source, w, h, true)
        }
    }
}
