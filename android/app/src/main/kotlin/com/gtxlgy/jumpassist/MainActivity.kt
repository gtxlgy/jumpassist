package com.gtxlgy.jumpassist

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

/** 首页：只负责状态查询、权限跳转和设置持久化，识别循环跑在无障碍服务里。 */
class MainActivity : FlutterActivity() {

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, Bridge.CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "service.status" -> result.success(status())
                    "service.openAccessibility" -> {
                        openAccessibilitySettings()
                        result.success(null)
                    }
                    "service.openBattery" -> {
                        openBatterySettings()
                        result.success(null)
                    }
                    "settings.load" -> result.success(Bridge.readSettings(this))
                    "settings.save" -> {
                        val key = call.argument<String>("key")
                        val value = call.argument<Any>("value")
                        if (key == null || value == null) {
                            result.error("bad_args", "缺少 key 或 value", null)
                        } else {
                            Bridge.saveSetting(this, key, value)
                            result.success(null)
                        }
                    }
                    "app.openUrl" -> {
                        openUrl(call.argument<String>("url"))
                        result.success(null)
                    }
                    else -> result.notImplemented()
                }
            }
    }

    private fun status(): Map<String, Any> {
        val power = getSystemService(PowerManager::class.java)
        return mapOf(
            "enabled" to Bridge.isAccessibilityEnabled(this),
            "batteryOptimized" to (power?.isIgnoringBatteryOptimizations(packageName) ?: false),
            "wechatForeground" to false,
        )
    }

    private fun openAccessibilitySettings() {
        val component = ComponentName(this, JumpService::class.java).flattenToString()
        val key = ":settings:fragment_args_key"
        val arguments = Bundle().apply { putString(key, component) }
        try {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .putExtra(key, component)
                    .putExtra(":settings:show_fragment_args", arguments),
            )
        } catch (missing: ActivityNotFoundException) {
            Toast.makeText(this, "无法打开无障碍设置，请手动进入系统设置", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openBatterySettings() {
        val key = ":settings:fragment_args_key"
        val appArguments = Bundle().apply { putString(key, "battery") }
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                    .putExtra(key, "battery")
                    .putExtra(":settings:show_fragment_args", appArguments),
            )
            return
        } catch (missing: ActivityNotFoundException) {
            // 部分系统不认应用详情页的电池深链，退回电池优化列表。
        }
        val listArguments = Bundle().apply { putString(key, packageName) }
        try {
            startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .putExtra(key, packageName)
                    .putExtra(":settings:show_fragment_args", listArguments),
            )
        } catch (missing: ActivityNotFoundException) {
            Toast.makeText(this, "无法打开电池优化设置，请在系统设置中手动关闭", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openUrl(url: String?) {
        if (url.isNullOrBlank()) return
        val intent = if (url.startsWith("mailto:")) {
            Intent(Intent.ACTION_SENDTO, Uri.parse(url))
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
        try {
            startActivity(intent)
        } catch (missing: ActivityNotFoundException) {
            Toast.makeText(this, "未找到可打开此链接的应用", Toast.LENGTH_SHORT).show()
        }
    }
}
