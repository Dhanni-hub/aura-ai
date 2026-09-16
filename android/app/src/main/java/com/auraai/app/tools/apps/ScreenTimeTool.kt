package com.auraai.app.tools.apps

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.app.usage.UsageEvents
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class AppUsageSummary(
    val packageName: String,
    val totalTimeInForeground: Long,
    val launchCount: Int
)

class ScreenTimeTool(private val context: Context) {

    fun isUsageAccessEnabled(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getUsageAccessIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun getScreenTimeForApp(packageName: String, isWeekly: Boolean): String {
        val summary = getUsageSummary(isWeekly).firstOrNull { it.packageName == packageName }
        return formatDuration(summary?.totalTimeInForeground ?: 0L)
    }

    fun getTopApps(limit: Int = 3, isWeekly: Boolean = false): List<AppUsageSummary> {
        return getUsageSummary(isWeekly)
            .filter { it.totalTimeInForeground > 0L }
            .sortedByDescending { it.totalTimeInForeground }
            .take(limit)
    }

    fun getUsageSummary(isWeekly: Boolean): List<AppUsageSummary> {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = startOfWindow(isWeekly)
        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startTime,
            endTime
        )
        val durations = stats
            .filter { it.packageName != context.packageName }
            .groupBy { it.packageName }
            .mapValues { (_, entries) -> entries.sumOf { it.totalTimeInForeground } }
        val launchCounts = getLaunchCounts(usageStatsManager, startTime, endTime)

        return durations.map { (packageName, duration) ->
            AppUsageSummary(packageName, duration, launchCounts[packageName] ?: 0)
        }
    }

    fun getApplicationLabel(packageName: String): String {
        return try {
            context.packageManager.getApplicationLabel(
                context.packageManager.getApplicationInfo(packageName, 0)
            ).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    private fun startOfWindow(isWeekly: Boolean): Long {
        val calendar = Calendar.getInstance()
        calendar.firstDayOfWeek = Calendar.MONDAY
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        if (isWeekly) calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return calendar.timeInMillis
    }

    private fun getLaunchCounts(
        usageStatsManager: UsageStatsManager,
        startTime: Long,
        endTime: Long
    ): Map<String, Int> {
        val events = usageStatsManager.queryEvents(startTime, endTime)
        val counts = mutableMapOf<String, Int>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                if (event.packageName != context.packageName) {
                    counts[event.packageName] = (counts[event.packageName] ?: 0) + 1
                }
            }
        }
        return counts
    }

    fun formatDuration(millis: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        return if (hours > 0) {
            "$hours hour${if (hours > 1) "s" else ""} $minutes minute${if (minutes != 1L) "s" else ""}"
        } else {
            "$minutes minute${if (minutes != 1L) "s" else ""}"
        }
    }
}
