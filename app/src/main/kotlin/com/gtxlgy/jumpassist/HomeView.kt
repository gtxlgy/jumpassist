package com.gtxlgy.jumpassist

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** 首页：原生实现，玻璃卡片 + 三段式信息。 */
class HomeView(context: Context) : ScrollView(context) {

    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private lateinit var serviceDot: View
    private lateinit var serviceTitle: TextView
    private lateinit var servicePill: TextView
    private lateinit var batteryButton: TextView
    private lateinit var panelToggle: HyperToggle
    private lateinit var autoToggle: HyperToggle
    private lateinit var hintText: TextView
    private lateinit var fpsControl: SegmentedControl
    private lateinit var offsetSlider: HyperSlider
    private lateinit var offsetPill: TextView
    private lateinit var curve: CurveView
    private lateinit var curveCaption: TextView

    init {
        isFillViewport = true
        clipToPadding = false
        isVerticalScrollBarEnabled = false
        setBackgroundColor(0x00000000)
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        val statusBar = statusBarHeight()
        column.setPadding(dp(20f), statusBar + dp(12f), dp(20f), dp(40f))
        buildHeader()
        buildServiceCard()
        buildModesCard()
        buildCalibrationCard()
        buildStepsCard()
        buildFooter()
        refresh()
    }

    // ---------------- 各区块 ----------------

    private fun buildHeader() {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = GlassFrame(context).apply {
            radiusDp = Theme.RADIUS_TILE
            tintColor = Theme.ACCENT
            shadowAlpha = 40
        }
        logo.addView(PawnView(context), LayoutParams(dp(34f), dp(34f)))
        row.addView(logo, LinearLayout.LayoutParams(dp(52f), dp(52f)))

        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14f), 0, 0, 0)
        }
        titles.addView(text("跳一跳助手", 26f, Theme.TEXT, bold = true))
        titles.addView(text("识别棋子脚点 · 下一块台面中心", 12.5f, Theme.TEXT_3).apply {
            setPadding(0, dp(4f), 0, 0)
        })
        row.addView(titles, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        row.addView(pill("v2.2", accent = false))
        column.addView(row)
    }

    private fun buildServiceCard() {
        val card = card(Theme.RADIUS_HERO, accent = true)
        val inner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(20f), dp(20f), dp(18f))
        }
        card.addView(inner)

        val statusRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        serviceDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Theme.WARM)
            }
        }
        statusRow.addView(serviceDot, LinearLayout.LayoutParams(dp(12f), dp(12f)))
        serviceTitle = text("等待启用无障碍服务", 19f, Theme.TEXT, bold = true).apply {
            setPadding(dp(12f), 0, 0, 0)
        }
        statusRow.addView(serviceTitle, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        servicePill = pill("未授权", accent = false)
        statusRow.addView(servicePill)
        inner.addView(statusRow)

        inner.addView(text(
            "微信全屏时接管识别与长按。截图只在本机内存里处理，应用没有联网权限。",
            12.5f,
            Theme.TEXT_2,
        ).apply { setPadding(0, dp(8f), 0, 0) })

        val authorize = action("定位无障碍授权", primary = true, height = 54f) {
            (context as? MainActivity)?.openAccessibilitySettings()
        }
        inner.addView(authorize, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(54f)).apply {
            topMargin = dp(18f)
        })

        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        batteryButton = action("定位电池优化", primary = false, height = 46f) {
            (context as? MainActivity)?.openBatterySettings()
        }
        row.addView(batteryButton, LinearLayout.LayoutParams(0, dp(46f), 1f))
        val refreshButton = action("刷新状态", primary = false, height = 46f) { refresh() }
        row.addView(refreshButton, LinearLayout.LayoutParams(0, dp(46f), 1f).apply {
            leftMargin = dp(8f)
        })
        inner.addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8f)
        })

        column.addView(card, topMargin(dp(24f)))
    }

    private fun buildModesCard() {
        val card = card(Theme.RADIUS_CARD)
        val inner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(18f), dp(20f), dp(18f))
        }
        card.addView(inner)

        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(text("运行方式", 19f, Theme.TEXT, bold = true), LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        head.addView(text("改动即时生效", 12.5f, Theme.TEXT_3))
        inner.addView(head)

        panelToggle = HyperToggle(context).apply {
            checked = Settings.showPanel(context)
            onChanged = { value ->
                Settings.setShowPanel(context, value)
                if (value) {
                    Settings.setAutoNoOverlay(context, false)
                    autoToggle.checked = false
                }
                syncModeHint()
            }
        }
        autoToggle = HyperToggle(context).apply {
            checked = Settings.autoNoOverlay(context)
            onChanged = { value ->
                Settings.setAutoNoOverlay(context, value)
                if (value) panelToggle.checked = false
                panelToggle.isEnabled = !value
                syncModeHint()
            }
        }
        inner.addView(toggleRow("微信悬浮条", "游戏画面底部显示「识别 / 跳一次 / 连跳 / 停止」。", panelToggle), topMargin(dp(16f)))
        inner.addView(divider(), topMargin(dp(12f)))
        inner.addView(toggleRow("无浮窗连跳", "回到微信自动开始，画面上没有任何悬浮条和标记。", autoToggle), topMargin(dp(12f)))

        hintText = text("", 12f, Theme.TEXT_2).apply {
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            background = GradientDrawable().apply {
                cornerRadius = dp(Theme.RADIUS_TILE).toFloat()
                setColor(0x1419D3AE)
                setStroke(dp(1f), 0x14FFFFFF)
            }
        }
        inner.addView(hintText, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(16f)
        })
        syncModeHint()

        column.addView(card, topMargin(dp(16f)))
    }

    private fun buildCalibrationCard() {
        val card = card(Theme.RADIUS_CARD)
        val inner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(18f), dp(20f), dp(16f))
        }
        card.addView(inner)

        inner.addView(text("蓄力校准", 19f, Theme.TEXT, bold = true))
        inner.addView(text("游戏帧率", 13f, Theme.TEXT_2).apply { setPadding(0, dp(16f), 0, 0) })

        val rates = intArrayOf(30, 60, 90, 120)
        fpsControl = SegmentedControl(context).apply {
            items = listOf("30", "60", "90", "120")
            selected = rates.indexOfFirst { it == Settings.fps(context) }.coerceAtLeast(1)
            onSelect = { index ->
                Settings.setFps(context, rates[index])
                updateCurve()
            }
        }
        inner.addView(fpsControl, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(44f)).apply {
            topMargin = dp(8f)
        })

        val offsetRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        offsetRow.addView(text("长按补偿", 13f, Theme.TEXT_2), LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        offsetPill = pill("+0 ms", accent = false)
        offsetRow.addView(offsetPill)
        val reset = text("重置", 12.5f, Theme.ACCENT).apply {
            setPadding(dp(12f), dp(4f), 0, dp(4f))
            setOnClickListener {
                Settings.setOffset(context, 0)
                offsetSlider.value = 0f
                updateOffsetPill(0f)
            }
        }
        offsetRow.addView(reset)
        inner.addView(offsetRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(18f)
        })

        offsetSlider = HyperSlider(context).apply {
            min = -80f
            max = 80f
            value = Settings.offset(context).toFloat()
            onChanged = { value ->
                val rounded = value.toInt()
                Settings.setOffset(context, rounded)
                updateOffsetPill(rounded.toFloat())
            }
        }
        inner.addView(offsetSlider, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(44f)))
        updateOffsetPill(Settings.offset(context).toFloat())

        inner.addView(text("跳得偏短就加补偿，偏长就减。", 12f, Theme.TEXT_3))

        curve = CurveView(context)
        inner.addView(curve, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(92f)).apply {
            topMargin = dp(14f)
        })
        curveCaption = text("", 12f, Theme.TEXT_3)
        inner.addView(curveCaption, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6f)
        })
        updateCurve()

        column.addView(card, topMargin(dp(16f)))
    }

    private fun buildStepsCard() {
        val card = card(Theme.RADIUS_CARD)
        val inner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(18f), dp(20f), dp(18f))
        }
        card.addView(inner)
        inner.addView(text("三步开始", 19f, Theme.TEXT, bold = true))

        val steps = listOf(
            "授权" to "在无障碍设置里启用「跳一跳助手」，系统提示「受限设置」时先在应用信息页放行。",
            "进游戏" to "微信「跳一跳」单人模式，使用默认棋子皮肤，等棋子停稳在台面上。",
            "开始" to "悬浮条点「识别」确认两点，再点「跳一次」试跳或「连跳」连续跑。",
        )
        steps.forEachIndexed { index, (title, detail) ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(12f), 0, 0)
            }
            val badge = TextView(context).apply {
                text = "${index + 1}"
                gravity = Gravity.CENTER
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(Theme.ACCENT)
                setTypeface(typeface, Typeface.BOLD)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0x2419D3AE)
                    setStroke(dp(1f), 0x5A19D3AE)
                }
            }
            row.addView(badge, LinearLayout.LayoutParams(dp(24f), dp(24f)))
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12f), 0, 0, 0)
            }
            texts.addView(text(title, 15f, Theme.TEXT, bold = true))
            texts.addView(text(detail, 12.5f, Theme.TEXT_2).apply { setPadding(0, dp(2f), 0, 0) })
            row.addView(texts, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            inner.addView(row)
        }

        column.addView(card, topMargin(dp(16f)))
    }

    private fun buildFooter() {
        val chips = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        chips.addView(footerChip("意见反馈") { (context as? MainActivity)?.openLink("mailto:1727117403@qq.com") },
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8f) })
        chips.addView(footerChip("个人博客") { (context as? MainActivity)?.openLink("https://xingheye.icu") },
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8f) })
        chips.addView(footerChip("赞赏通道") { (context as? MainActivity)?.openLink("https://xingheye.icu") },
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        column.addView(chips, topMargin(dp(24f)))

        column.addView(text("开发者：星和夜、GPT-6.1sol", 12f, Theme.TEXT_3).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        }, topMargin(dp(16f)))
        column.addView(text("允许二创，禁止商用", 12f, Theme.TEXT_3).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        }, topMargin(dp(4f)))
    }

    // ---------------- 状态同步 ----------------

    fun refresh() {
        val enabled = Settings.isAccessibilityEnabled(context)
        val ignoring = (context as? MainActivity)?.isBatteryOptimized() ?: false
        serviceTitle.text = if (enabled) "无障碍服务已启用" else "等待启用无障碍服务"
        servicePill.text = if (enabled) "已就绪" else "未授权"
        serviceDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (enabled) Theme.OK else Theme.WARM)
        }
        batteryButton.text = if (ignoring) "已关闭电池优化" else "定位电池优化"
        panelToggle.checked = Settings.showPanel(context)
        autoToggle.checked = Settings.autoNoOverlay(context)
        panelToggle.isEnabled = !Settings.autoNoOverlay(context)
        syncModeHint()
    }

    private fun syncModeHint() {
        hintText.text = if (Settings.autoNoOverlay(context)) {
            "切出微信会自动暂停，回到本页可关闭该模式。"
        } else {
            "开启「无浮窗连跳」会同时隐藏悬浮条，两者互斥。"
        }
    }

    private fun updateOffsetPill(value: Float) {
        val rounded = value.toInt()
        offsetPill.text = (if (rounded > 0) "+" else "") + "$rounded ms"
        offsetPill.setTextColor(if (rounded == 0) Theme.TEXT_2 else Theme.ACCENT)
    }

    private fun updateCurve() {
        val fps = Settings.fps(context)
        val values = FloatArray(41) { index ->
            val ms = 100 + index * 40
            // 原生库加载失败时不至于崩掉首页，只是曲线画成一条平线。
            runCatching { (RustCore.distanceAt(ms, fps) * 12.2667).toFloat() }.getOrDefault(0f)
        }
        curve.values = values
        curveCaption.text = "$fps 帧 · 1 世界单位 ≈ 12.3 px　　·　　0.1 s → 1.7 s"
    }

    // ---------------- 小工具 ----------------

    private fun dp(value: Float): Int = Theme.dp(context, value)

    private fun text(content: String, size: Float, color: Int, bold: Boolean = false): TextView =
        Theme.label(context, content, size, color, bold)

    private fun card(radius: Float, accent: Boolean = false): GlassFrame =
        GlassFrame(context).apply {
            radiusDp = radius
            shadowAlpha = 70
            if (accent) glowColor = Theme.ACCENT
        }

    private fun pill(content: String, accent: Boolean): TextView =
        Theme.label(context, content, 12f, if (accent) Theme.ACCENT else Theme.TEXT_2, bold = true).apply {
            setPadding(dp(10f), dp(5f), dp(10f), dp(5f))
            background = GradientDrawable().apply {
                cornerRadius = dp(999f).toFloat()
                setColor(if (accent) 0x2419D3AE else 0x12FFFFFF)
                setStroke(dp(1f), if (accent) 0x4019D3AE else 0x24FFFFFF)
            }
        }

    private fun action(
        label: String,
        primary: Boolean,
        height: Float,
        onClick: () -> Unit,
    ): TextView = Theme.label(
        context,
        label,
        15f,
        if (primary) 0xFF04211B.toInt() else Theme.TEXT,
        bold = true,
    ).apply {
        gravity = Gravity.CENTER
        background = if (primary) {
            GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF2CE3BE.toInt(), 0xFF0EA98D.toInt()),
            ).apply { cornerRadius = dp(height / 2f).toFloat() }
        } else {
            GradientDrawable().apply {
                cornerRadius = dp(height / 2f).toFloat()
                setColor(0x14FFFFFF)
                setStroke(dp(1f), 0x24FFFFFF)
            }
        }
        setOnClickListener { onClick() }
    }

    private fun toggleRow(title: String, detail: String, toggle: HyperToggle): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(text(title, 15f, Theme.TEXT, bold = true))
        texts.addView(text(detail, 12f, Theme.TEXT_3).apply { setPadding(0, dp(2f), 0, 0) })
        row.addView(texts, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        row.addView(toggle)
        return row
    }

    private fun divider(): View = View(context).apply { setBackgroundColor(0x1AFFFFFF) }

    private fun footerChip(label: String, onClick: () -> Unit): TextView =
        Theme.label(context, label, 12f, Theme.TEXT_2).apply {
            setPadding(dp(14f), dp(9f), dp(14f), dp(9f))
            background = GradientDrawable().apply {
                cornerRadius = dp(999f).toFloat()
                setColor(0x12FFFFFF)
                setStroke(dp(1f), 0x24FFFFFF)
            }
            setOnClickListener { onClick() }
        }

    private fun topMargin(value: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = value
        }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(24f)
    }

    /** 标题里的小棋子图标。 */
    class PawnView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val body = Path()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            paint.color = Theme.ACCENT
            canvas.drawCircle(w * 0.5f, h * 0.3f, w * 0.19f, paint)
            body.reset()
            body.moveTo(w * 0.38f, h * 0.5f)
            body.lineTo(w * 0.62f, h * 0.5f)
            body.lineTo(w * 0.7f, h * 0.86f)
            body.lineTo(w * 0.3f, h * 0.86f)
            body.close()
            paint.color = (Theme.ACCENT and 0x00FFFFFF) or (0xD2 shl 24)
            canvas.drawPath(body, paint)
            paint.color = (Theme.ACCENT and 0x00FFFFFF) or (0xA0 shl 24)
            canvas.drawRoundRect(
                w * 0.26f, h * 0.86f, w * 0.74f, h * 0.94f,
                h * 0.04f, h * 0.04f, paint,
            )
        }
    }
}
