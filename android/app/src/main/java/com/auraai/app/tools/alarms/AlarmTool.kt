package com.auraai.app.tools.alarms

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.auraai.app.tools.ToolResult

class AlarmTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun setAlarm(
        hour: Int,
        minute: Int,
        label: String = "Aura AI Alarm"
    ): ToolResult {
        if (hour !in 0..23 || minute !in 0..59) {
            return ToolResult.Failure(
                "That alarm time is invalid."
            )
        }

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(intent)

            ToolResult.Success(
                "Opening alarm setup for ${formatTime(hour, minute)}."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open the alarm app. Please try again."
            )
        }
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val suffix = if (hour < 12) "AM" else "PM"

        val hourIn12 = when (hour % 12) {
            0 -> 12
            else -> hour % 12
        }

        return String.format(
            "%d:%02d %s",
            hourIn12,
            minute,
            suffix
        )
    }
}
