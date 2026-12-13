package com.gtxlgy.jumpassist

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings as AndroidSettings

/** 设置项：键名和原版保持一致，升级时不丢配置。 */
object Settings {
    const val PREFS = "jump_settings"
    const val SHOW_PANEL = "show_panel"
    const val AUTO_NO_OVERLAY = "auto_no_overlay"
    const val FPS = "fps"
    const val OFFSET = "offset"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun showPanel(context: Context): Boolean = prefs(context).getBoolean(SHOW_PANEL, true)
    fun setShowPanel(context: Context, value: Boolean) =
        prefs(context).edit().putBoolean(SHOW_PANEL, value).apply()

    fun autoNoOverlay(context: Context): Boolean = prefs(context).getBoolean(AUTO_NO_OVERLAY, false)
    fun setAutoNoOverlay(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(AUTO_NO_OVERLAY, value).apply()
        if (value) setShowPanel(context, false)
    }

    fun fps(context: Context): Int = prefs(context).getInt(FPS, 60)
    fun setFps(context: Context, value: Int) = prefs(context).edit().putInt(FPS, value).apply()

    fun offset(context: Context): Int = prefs(context).getInt(OFFSET, 0)
    fun setOffset(context: Context, value: Int) =
        prefs(context).edit().putInt(OFFSET, value.coerceIn(-80, 80)).apply()

    /** 无障碍服务是否在系统的已启用列表里。 */
    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = AndroidSettings.Secure.getString(
            context.contentResolver,
            AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val component = ComponentName(context, JumpService::class.java)
        return enabled.split(":").any { ComponentName.unflattenFromString(it) == component }
    }
}
