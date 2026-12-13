package com.gtxlgy.jumpassist

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import android.widget.FrameLayout
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var home: HomeView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.setDecorFitsSystemWindows(false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = 0

        val root = FrameLayout(this)
        root.addView(
            BackdropView(this),
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        home = HomeView(this)
        root.addView(
            home,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        home.refresh()
    }

    fun openAccessibilitySettings() {
        val component = ComponentName(this, JumpService::class.java).flattenToString()
        val key = ":settings:fragment_args_key"
        val arguments = Bundle().apply { putString(key, component) }
        try {
            startActivity(
                Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)
                    .putExtra(key, component)
                    .putExtra(":settings:show_fragment_args", arguments),
            )
        } catch (missing: ActivityNotFoundException) {
            toast("无法打开无障碍设置，请手动进入系统设置")
        }
    }

    fun openBatterySettings() {
        val key = ":settings:fragment_args_key"
        val appArguments = Bundle().apply { putString(key, "battery") }
        try {
            startActivity(
                Intent(
                    AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null),
                )
                    .putExtra(key, "battery")
                    .putExtra(":settings:show_fragment_args", appArguments),
            )
            return
        } catch (missing: ActivityNotFoundException) {
            // 部分系统不认应用详情页深链，退回电池优化列表
        }
        val listArguments = Bundle().apply { putString(key, packageName) }
        try {
            startActivity(
                Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .putExtra(key, packageName)
                    .putExtra(":settings:show_fragment_args", listArguments),
            )
        } catch (missing: ActivityNotFoundException) {
            toast("无法打开电池优化设置，请手动设置")
        }
    }

    fun openLink(url: String) {
        val intent = if (url.startsWith("mailto:")) {
            Intent(Intent.ACTION_SENDTO, Uri.parse(url))
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
        try {
            startActivity(intent)
        } catch (missing: ActivityNotFoundException) {
            toast("未找到可打开此链接的应用")
        }
    }

    fun isBatteryOptimized(): Boolean {
        val power = getSystemService(PowerManager::class.java) ?: return false
        return power.isIgnoringBatteryOptimizations(packageName)
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
