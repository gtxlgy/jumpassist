package com.gtxlgy.jumpassist

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 游戏内悬浮条：原生玻璃面板。
 *
 * 和上一版的区别：没有 Flutter 引擎，窗口创建后立刻可见；背景层用的是最新游戏截图裁切后的模糊图，
 * 所以玻璃后面是真实的游戏画面。
 */
class OverlayPanel(context: Context) : GlassFrame(context) {

    private val statusView: TextView
    private val distanceValue: TextView
    private val durationValue: TextView
    private val jumpsValue: TextView
    private val bonusValue: TextView
    private val bonusCell: LinearLayout
    private val actions = mutableListOf<TextView>()

    private val listener = AssistRuntime.Listener { onAssistState() }

    private fun dp(value: Float): Int = Theme.dp(context, value)

    init {
        radiusDp = Theme.RADIUS_CARD
        scrimColor = 0xC408110F.toInt()
        shadowAlpha = 90
        setPadding(dp(14f), dp(12f), dp(14f), dp(14f))

        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 状态行
        val statusRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Theme.ACCENT)
            }
        }
        statusRow.addView(dot, LinearLayout.LayoutParams(dp(8f).toInt(), dp(8f).toInt()))
        statusView = Theme.label(context, "进入游戏后可识别或跳跃", 12.5f, Theme.TEXT, bold = true)
        statusRow.addView(statusView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = dp(8f).toInt()
        })
        val close = Theme.label(context, "✕", 15f, Theme.TEXT_3)
        close.setPadding(dp(8f).toInt(), 0, dp(2f).toInt(), 0)
        close.setOnClickListener { JumpService.instance?.dismissPanel() }
        statusRow.addView(close)
        column.addView(statusRow)

        column.addView(Theme.spacer(context, 8f))

        // 数据行
        val metrics = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        distanceValue = addMetric(metrics, "距离")
        durationValue = addMetric(metrics, "长按")
        jumpsValue = addMetric(metrics, "已跳")
        bonusCell = addMetricCell(metrics, "加分台", Theme.ACCENT)
        bonusValue = bonusCell.getChildAt(1) as TextView
        column.addView(metrics, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        column.addView(Theme.spacer(context, 12f))

        // 操作行
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        actions += actionButton(row, "识别", primary = false) { AssistRuntime.start(AssistRuntime.Mode.PREVIEW) }
        actions += actionButton(row, "跳一次", primary = true) { AssistRuntime.start(AssistRuntime.Mode.SINGLE) }
        actions += actionButton(row, "连跳", primary = true) { AssistRuntime.start(AssistRuntime.Mode.CONTINUOUS) }
        actions += actionButton(row, "停止", danger = true) { AssistRuntime.stop("已停止") }
        column.addView(row)

        AssistRuntime.addListener(listener)
        onAssistState()
    }

    private fun addMetric(parent: LinearLayout, label: String): TextView =
        (addMetricCell(parent, label, Theme.TEXT).getChildAt(1) as TextView)

    private fun addMetricCell(parent: LinearLayout, label: String, valueColor: Int): LinearLayout {
        val cell = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10f).toInt(), dp(7f).toInt(), dp(10f).toInt(), dp(7f).toInt())
            background = GradientDrawable().apply {
                cornerRadius = dp(Theme.RADIUS_CHIP).toFloat()
                setColor(0x1AF3F8F6)
                setStroke(dp(1f).toInt(), 0x1AFFFFFF)
            }
        }
        cell.addView(Theme.label(context, label, 10.5f, Theme.TEXT_3))
        cell.addView(Theme.label(context, "—", 13f, valueColor, bold = true))
        parent.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            rightMargin = dp(8f).toInt()
        })
        return cell
    }

    private fun actionButton(
        parent: LinearLayout,
        label: String,
        primary: Boolean = false,
        danger: Boolean = false,
        onTap: () -> Unit,
    ): TextView {
        val view = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
            setTextColor(
                when {
                    primary -> 0xFF04211B.toInt()
                    danger -> Theme.DANGER
                    else -> Theme.TEXT
                },
            )
            background = when {
                primary -> GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xFF2CE3BE.toInt(), 0xFF0EA98D.toInt()),
                ).apply { cornerRadius = dp(16f).toFloat() }

                danger -> Theme.rounded(0x28FF6B5E, 16f, context)
                else -> Theme.rounded(0x14FFFFFF, 16f, context)
            }
            setOnClickListener { if (isEnabled) onTap() }
        }
        parent.addView(view, LinearLayout.LayoutParams(0, dp(46f).toInt(), 1f).apply {
            rightMargin = dp(8f).toInt()
        })
        return view
    }

    fun onAssistState() {
        val runtime = AssistRuntime
        val plan = runtime.plan
        statusView.text = runtime.status
        distanceValue.text = plan?.let { "%.1f".format(it.distance) } ?: "—"
        durationValue.text = plan?.let { "${it.durationMs} ms" } ?: "—"
        jumpsValue.text = runtime.jumps.toString()

        val bonus = plan?.bonusLabel.orEmpty()
        bonusCell.visibility = if (bonus.isEmpty()) View.GONE else View.VISIBLE
        bonusValue.text = bonus

        val running = runtime.running
        actions[0].isEnabled = !running
        actions[1].isEnabled = !running
        actions[2].isEnabled = !running
        actions[3].isEnabled = running
        for (index in 0 until 3) actions[index].alpha = if (running) 0.38f else 1f
        actions[3].alpha = if (running) 1f else 0.38f
    }

    override fun onDetachedFromWindow() {
        AssistRuntime.removeListener(listener)
        super.onDetachedFromWindow()
    }
}
