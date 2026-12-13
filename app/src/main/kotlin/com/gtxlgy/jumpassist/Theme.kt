package com.gtxlgy.jumpassist

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** 设计令牌：和 DESIGN.md 一一对应。 */
object Theme {
    val INK = 0xFF08110F.toInt()
    val INK_DEEP = 0xFF040B09.toInt()
    val TEXT = 0xFFF3F8F6.toInt()
    val TEXT_2 = 0xB8F3F8F6.toInt()
    val TEXT_3 = 0x7AF3F8F6.toInt()
    val ACCENT = 0xFF19D3AE.toInt()
    val ACCENT_DEEP = 0xFF0B6B5B.toInt()
    val WARM = 0xFFFFB35C.toInt()
    val DANGER = 0xFFFF6B5E.toInt()
    val OK = 0xFF5BE08A.toInt()

    const val RADIUS_HERO = 32f
    const val RADIUS_CARD = 28f
    const val RADIUS_TILE = 18f
    const val RADIUS_CHIP = 14f

    fun dp(context: Context, value: Float): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun accentWash(): Int = Color.argb(38, 0x19, 0xD3, 0xAE)

    fun rounded(color: Int, radiusDp: Float, context: Context): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(context, radiusDp).toFloat()
        }

    fun pill(color: Int, context: Context): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(context, 999f).toFloat()
        }

    fun label(context: Context, text: String, sizeSp: Float, color: Int, bold: Boolean = false) =
        TextView(context).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            includeFontPadding = false
        }

    fun spacer(context: Context, heightDp: Float): View =
        View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(context, heightDp),
            )
        }
}
