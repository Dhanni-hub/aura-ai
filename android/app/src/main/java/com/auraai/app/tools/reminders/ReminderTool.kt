package com.auraai.app.tools.reminders

import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import com.auraai.app.commands.ReminderRequest
import com.auraai.app.tools.ToolResult
import java.time.ZoneId

class ReminderTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun createReminder(request: ReminderRequest): ToolResult {
        val calendarId = findWritableCalendarId()

        if (calendarId == null) {
            return ToolResult.Failure(
                "No writable calendar was found. Add or enable a calendar account, then try again."
            )
        }

        val zoneId = ZoneId.systemDefault()

        val startMillis = request.scheduledAt
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()

        val endMillis = request.scheduledAt
            .plusMinutes(15)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()

        val eventValues = ContentValues().apply {
            put(
                CalendarContract.Events.CALENDAR_ID,
                calendarId
            )

            put(
                CalendarContract.Events.TITLE,
                request.title
            )

            put(
                CalendarContract.Events.DTSTART,
                startMillis
            )

            put(
                CalendarContract.Events.DTEND,
                endMillis
            )

            put(
                CalendarContract.Events.EVENT_TIMEZONE,
                zoneId.id
            )

            put(
                CalendarContract.Events.HAS_ALARM,
                1
            )
        }

        return try {
            val eventUri = appContext.contentResolver.insert(
                CalendarContract.Events.CONTENT_URI,
                eventValues
            )

            val eventId = eventUri
                ?.lastPathSegment
                ?.toLongOrNull()

            if (eventId == null) {
                return ToolResult.Failure(
                    "I could not create the reminder event."
                )
            }

            addReminder(
                eventId = eventId,
                minutesBefore = 10
            )

            ToolResult.Success(
                "Reminder created for ${request.title}."
            )
        } catch (exception: SecurityException) {
            ToolResult.Failure(
                "Calendar permission is required to create reminders."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not create the reminder."
            )
        }
    }

    private fun findWritableCalendarId(): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID
        )

        val selection =
            "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"

        val selectionArgs = arrayOf(
            CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR
                .toString()
        )

        return try {
            appContext.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Calendars._ID} ASC"
            )?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    return@use null
                }

                val idIndex = cursor.getColumnIndex(
                    CalendarContract.Calendars._ID
                )

                cursor.getLong(idIndex)
            }
        } catch (exception: SecurityException) {
            null
        }
    }

    private fun addReminder(
        eventId: Long,
        minutesBefore: Int
    ) {
        val reminderValues = ContentValues().apply {
            put(
                CalendarContract.Reminders.EVENT_ID,
                eventId
            )

            put(
                CalendarContract.Reminders.MINUTES,
                minutesBefore
            )

            put(
                CalendarContract.Reminders.METHOD,
                CalendarContract.Reminders.METHOD_ALERT
            )
        }

        appContext.contentResolver.insert(
            CalendarContract.Reminders.CONTENT_URI,
            reminderValues
        )
    }
}