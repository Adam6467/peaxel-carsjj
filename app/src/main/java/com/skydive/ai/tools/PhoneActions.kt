package com.skydive.ai.tools

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PhoneActions(private val context: Context) {

    fun listLaunchableApps(): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isBlank()) null else (label to pkg)
        }.distinctBy { it.second }.sortedBy { it.first.lowercase() }
    }

    fun openApp(appQuery: String): String {
        val q = appQuery.trim()
        if (q.isBlank()) return "ERROR: App name is empty."

        val pm = context.packageManager
        // Direct package match
        pm.getLaunchIntentForPackage(q)?.let { direct ->
            direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(direct)
            return "Launched package $q"
        }

        // Common friendly aliases
        val lower = q.lowercase()
        val apps = listLaunchableApps()
        val match = apps.firstOrNull { it.first.equals(q, ignoreCase = true) }
            ?: apps.firstOrNull { it.first.lowercase().startsWith(lower) }
            ?: apps.firstOrNull { it.first.lowercase().contains(lower) || it.second.lowercase().contains(lower) }

        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.second)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return "Opened ${match.first} (${match.second})"
            }
        }
        return "ERROR: Could not find installed app matching '$q'."
    }

    fun performIntent(action: String, target: String, text: String): String {
        return runCatching {
            val intent: Intent = when (action.lowercase()) {
                "open_url" -> {
                    val fixed = if (target.startsWith("http://") || target.startsWith("https://")) target else "https://$target"
                    Intent(Intent.ACTION_VIEW, Uri.parse(fixed))
                }
                "web_search" -> {
                    Intent(Intent.ACTION_WEB_SEARCH).apply {
                        putExtra(SearchManager.QUERY, target.ifBlank { text })
                    }
                }
                "dial" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${target.trim()}"))
                "sms_draft" -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${target.trim()}")).apply {
                    putExtra("sms_body", text)
                }
                "set_alarm" -> {
                    val parts = target.split(":")
                    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
                    val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                        putExtra(AlarmClock.EXTRA_MINUTES, min.coerceIn(0, 59))
                        putExtra(AlarmClock.EXTRA_MESSAGE, text.ifBlank { "SkyDive Alarm" })
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                }
                "set_timer" -> {
                    val seconds = target.toIntOrNull() ?: 60
                    Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
                        putExtra(AlarmClock.EXTRA_MESSAGE, text.ifBlank { "SkyDive Timer" })
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                }
                "share_text" -> Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text.ifBlank { target })
                }
                "open_settings" -> {
                    val settingsAction = when (target.lowercase()) {
                        "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
                        "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                        "display" -> Settings.ACTION_DISPLAY_SETTINGS
                        "sound" -> Settings.ACTION_SOUND_SETTINGS
                        "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
                        "apps" -> Settings.ACTION_APPLICATION_SETTINGS
                        "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
                        else -> Settings.ACTION_SETTINGS
                    }
                    Intent(settingsAction)
                }
                else -> return "ERROR: Unsupported intent action '$action'."
            }
            val finalIntent = if (action.lowercase() == "share_text") {
                Intent.createChooser(intent, "Share via")
            } else intent
            finalIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(finalIntent)
            "Executed intent '$action' (target='$target')"
        }.getOrElse { err ->
            "ERROR: Failed intent '$action': ${err.message}"
        }
    }

    fun getDeviceStatus(includeApps: Boolean): String {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val network = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }

        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.getDefault()).format(Date())
        val json = JSONObject()
            .put("time", now)
            .put("battery_percent", pct)
            .put("charging", charging)
            .put("network", network)
            .put("android_sdk", android.os.Build.VERSION.SDK_INT)
            .put("device", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")

        if (includeApps) {
            val appsArr = JSONArray()
            listLaunchableApps().take(80).forEach { (label, _) -> appsArr.put(label) }
            json.put("installed_apps", appsArr)
        }
        return json.toString()
    }

    fun getClipboardText(): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        return if (clip.itemCount > 0) clip.getItemAt(0).coerceToText(context)?.toString().orEmpty() else ""
    }

    fun setClipboardText(text: String): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("SkyDive AI", text))
        return "Copied ${text.length} chars to clipboard."
    }
}
