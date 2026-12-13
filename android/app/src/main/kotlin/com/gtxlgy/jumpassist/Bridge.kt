package com.gtxlgy.jumpassist

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings

/** 通道名、设置键、无障碍开关检查：Dart 与 Kotlin 共享的一套约定。 */
object Bridge {
    const val CHANNEL = "com.gtxlgy.jumpassist/bridge"
    const val PREFS = "jump_settings"
    const val SHOW_PANEL = "show_panel"
    const val AUTO_NO_OVERLAY = "auto_no_overlay"
    const val FPS = "fps"
    const val OFFSET = "offset"
    const val FRAME_WIDTH = 414

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun readSettings(context: Context): Map<String, Any> {
        val prefs = prefs(context)
        return mapOf(
            SHOW_PANEL to prefs.getBoolean(SHOW_PANEL, true),
            AUTO_NO_OVERLAY to prefs.getBoolean(AUTO_NO_OVERLAY, false),
            FPS to prefs.getInt(FPS, 60),
            OFFSET to prefs.getInt(OFFSET, 0),
        )
    }

    fun saveSetting(context: Context, key: String, value: Any) {
        val editor = prefs(context).edit()
        when (key) {
            SHOW_PANEL, AUTO_NO_OVERLAY -> editor.putBoolean(key, value as Boolean)
            FPS, OFFSET -> editor.putInt(key, (value as Number).toInt())
            else -> return
        }
        editor.apply()
    }

    /** 无障碍服务是否在系统的已启用列表里。 */
    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val component = ComponentName(context, JumpService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }
}
