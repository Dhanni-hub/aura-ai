package com.auraai.app.tools.phone

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.util.Log
import com.auraai.app.tools.apps.ScreenTimeTool

data class PhoneDoctorReport(
    val summary: String,
    val details: String,
    val actions: List<PhoneDoctorAction> = emptyList()
)

data class PhoneDoctorAction(
    val label: String,
    val settingsAction: String
)

data class PhoneDoctorToolDefinition(
    val name: String,
    val permissions: List<String>,
    val offline: Boolean,
    val risk: String
)

private enum class CollectorStatus {
    SUCCESS,
    UNAVAILABLE,
    PERMISSION_REQUIRED,
    ERROR
}

private data class CollectorResult(
    val collector: String,
    val label: String,
    val status: CollectorStatus,
    val line: String,
    val finding: String? = null,
    val action: PhoneDoctorAction? = null
)

class PhoneDoctorTool(private val context: Context, private val screenTimeTool: ScreenTimeTool) {
    private val appContext = context.applicationContext
    private val tag = "AuraPhoneDoctor"

    val tools = listOf(
        PhoneDoctorToolDefinition("phone.health", emptyList(), offline = true, risk = "low"),
        PhoneDoctorToolDefinition("phone.battery", emptyList(), offline = true, risk = "low"),
        PhoneDoctorToolDefinition("phone.storage", emptyList(), offline = true, risk = "low"),
        PhoneDoctorToolDefinition("phone.memory", emptyList(), offline = true, risk = "low"),
        PhoneDoctorToolDefinition("phone.network", emptyList(), offline = true, risk = "low"),
        PhoneDoctorToolDefinition("phone.usage", listOf("Usage Access"), offline = true, risk = "low")
    )

    fun buildReport(): PhoneDoctorReport {
        Log.d(tag, "PHONE_DOCTOR_START timestamp=${System.currentTimeMillis()}")
        val results = listOf(
            batteryCollector(),
            storageCollector(),
            memoryCollector(),
            networkCollector(),
            usageCollector(),
            appCollector()
        )

        val successes = results.filter { it.status == CollectorStatus.SUCCESS }
        val attention = results.mapNotNull { it.finding }
        val unavailable = results.filter { it.status != CollectorStatus.SUCCESS }
        val summary = when {
            successes.isEmpty() -> "I couldn't check the phone health right now."
            attention.isEmpty() -> "Your phone looks healthy overall."
            else -> "Here's what I could check."
        }

        val details = buildString {
            appendLine(summary)
            appendLine()
            results.forEach { appendLine("${it.label}: ${it.line}") }
            if (attention.isNotEmpty()) {
                appendLine()
                appendLine(if (attention.size == 1) "One thing to note:" else "Things to note:")
                attention.forEach { appendLine("- $it") }
            }
            if (unavailable.isNotEmpty()) {
                appendLine()
                unavailable.forEach { appendLine(permissionOrErrorLine(it)) }
            }
        }.trim()

        Log.d(
            tag,
            "PHONE_DOCTOR_COMPLETE timestamp=${System.currentTimeMillis()} success=${successes.size} unavailable=${unavailable.size}"
        )
        return PhoneDoctorReport(
            summary = summary,
            details = details,
            actions = results.mapNotNull { it.action }
        )
    }

    private fun batteryCollector(): CollectorResult {
        return collect("BATTERY", "Battery") {
            val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return@collect CollectorResult("BATTERY", "Battery", CollectorStatus.UNAVAILABLE, "Unavailable")
            val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else null
            val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val temperatureTenths = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
            val temperature = if (temperatureTenths >= 0) ", ${temperatureTenths / 10.0} C" else ""
            if (percent == null) {
                CollectorResult("BATTERY", "Battery", CollectorStatus.UNAVAILABLE, "Unavailable")
            } else {
                CollectorResult(
                    collector = "BATTERY",
                    label = "Battery",
                    status = CollectorStatus.SUCCESS,
                    line = "$percent%, ${if (charging) "charging" else "not charging"}$temperature",
                    finding = if (percent <= 20) "Battery is low." else null,
                    action = PhoneDoctorAction("Open Battery Settings", Settings.ACTION_BATTERY_SAVER_SETTINGS)
                )
            }
        }
    }

    private fun storageCollector(): CollectorResult {
        return collect("STORAGE", "Storage") {
            val stat = StatFs(Environment.getDataDirectory().path)
            val free = stat.availableBlocksLong * stat.blockSizeLong
            val total = stat.blockCountLong * stat.blockSizeLong
            val low = total > 0 && free.toDouble() / total.toDouble() < 0.10
            CollectorResult(
                collector = "STORAGE",
                label = "Storage",
                status = CollectorStatus.SUCCESS,
                line = "${formatBytes(free)} free of ${formatBytes(total)}",
                finding = if (low) "Storage is running low." else null,
                action = PhoneDoctorAction("Open Storage Settings", Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
            )
        }
    }

    private fun memoryCollector(): CollectorResult {
        return collect("MEMORY", "Memory") {
            val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)
            CollectorResult(
                collector = "MEMORY",
                label = "Memory",
                status = CollectorStatus.SUCCESS,
                line = "${formatBytes(info.availMem)} available, ${if (info.lowMemory) "low memory pressure" else "normal"}",
                finding = if (info.lowMemory) "Android reports low memory pressure." else null
            )
        }
    }

    private fun networkCollector(): CollectorResult {
        return collect("NETWORK", "Network") {
            val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val info = manager.activeNetworkInfo
            val connected = info?.isConnected == true
            CollectorResult(
                collector = "NETWORK",
                label = "Network",
                status = CollectorStatus.SUCCESS,
                line = if (connected) "${info?.typeName?.lowercase() ?: "network"} connected" else "not connected",
                finding = if (!connected) "No active internet connection is available." else null,
                action = PhoneDoctorAction("Open Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS)
            )
        }
    }

    private fun usageCollector(): CollectorResult {
        return collect("USAGE", "Screen time") {
            if (!screenTimeTool.isUsageAccessEnabled()) {
                return@collect CollectorResult(
                    collector = "USAGE",
                    label = "Screen time",
                    status = CollectorStatus.PERMISSION_REQUIRED,
                    line = "Usage Access is disabled",
                    action = PhoneDoctorAction("Open Usage Access Settings", Settings.ACTION_USAGE_ACCESS_SETTINGS)
                )
            }
            val summaries = screenTimeTool.getUsageSummary(false)
            val totalMs = summaries.sumOf { it.totalTimeInForeground }
            val line = if (totalMs <= 0L) {
                "No usage data yet today"
            } else {
                val top = summaries.maxByOrNull { it.totalTimeInForeground }
                val topLabel = top?.let { screenTimeTool.getApplicationLabel(it.packageName) }
                val total = screenTimeTool.formatDuration(totalMs)
                if (topLabel == null) total else "$total today; most used: $topLabel"
            }
            CollectorResult("USAGE", "Screen time", CollectorStatus.SUCCESS, line)
        }
    }

    private fun appCollector(): CollectorResult {
        return collect("APP", "Apps") {
            val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
            CollectorResult(
                collector = "APP",
                label = "Apps",
                status = if (launchIntent == null) CollectorStatus.UNAVAILABLE else CollectorStatus.SUCCESS,
                line = if (launchIntent == null) "App launch check unavailable" else "Aura app launch check is available"
            )
        }
    }

    private fun collect(
        collector: String,
        label: String,
        block: () -> CollectorResult
    ): CollectorResult {
        Log.d(tag, "${collector}_START timestamp=${System.currentTimeMillis()}")
        return try {
            val result = block()
            Log.d(tag, "${collector}_${result.status} timestamp=${System.currentTimeMillis()}")
            result
        } catch (exception: SecurityException) {
            Log.d(tag, "${collector}_PERMISSION_REQUIRED timestamp=${System.currentTimeMillis()} exception=${exception.javaClass.simpleName}")
            CollectorResult(collector, label, CollectorStatus.PERMISSION_REQUIRED, "Permission required")
        } catch (exception: Exception) {
            Log.d(tag, "${collector}_ERROR timestamp=${System.currentTimeMillis()} exception=${exception.javaClass.simpleName}")
            CollectorResult(collector, label, CollectorStatus.ERROR, "Unavailable")
        }
    }

    private fun permissionOrErrorLine(result: CollectorResult): String {
        return when (result.status) {
            CollectorStatus.PERMISSION_REQUIRED -> "I couldn't check ${result.label.lowercase()} because permission is required."
            CollectorStatus.UNAVAILABLE -> "I couldn't check ${result.label.lowercase()} on this device."
            CollectorStatus.ERROR -> "I couldn't check ${result.label.lowercase()} because Android returned an error."
            CollectorStatus.SUCCESS -> ""
        }
    }

    private fun formatBytes(bytes: Long): String {
        val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return String.format("%.1f GB", gb)
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format("%.0f MB", mb)
    }
}
