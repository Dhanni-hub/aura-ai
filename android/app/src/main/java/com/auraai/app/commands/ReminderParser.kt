package com.auraai.app.commands

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

class ReminderParser {

    fun parse(command: String): ReminderRequest? {
        val normalizedCommand = command
            .lowercase(Locale.US)
            .trim()
            .replace(Regex("\\s+"), " ")

        val content = normalizedCommand
            .replaceFirst(
                Regex(
                    "^(remind me to|create a reminder to|create reminder to|set a reminder to|set reminder to)\\s+"
                ),
                ""
            )
            .trim()

        if (content.isBlank()) {
            return null
        }

        val timeMatch = findTimeMatch(content) ?: return null

        val timeText = timeMatch.value
        val reminderTime = parseTime(timeText) ?: return null

        val beforeTime = content
            .substring(0, timeMatch.range.first)
            .trim()
            .removeSuffix("at")
            .trim()

        val afterTime = content
            .substring(timeMatch.range.last + 1)
            .trim()

        val (title, date) = parseTitleAndDate(
            beforeTime = beforeTime,
            afterTime = afterTime,
            parsedTime = reminderTime
        ) ?: return null

        val scheduledAt = LocalDateTime.of(
            date,
            reminderTime
        )

        return ReminderRequest(
            title = title,
            scheduledAt = scheduledAt
        )
    }

    private fun findTimeMatch(content: String): MatchResult? {
        val patterns = listOf(
            Regex("\\b\\d{1,2}:\\d{2}\\s*(?:am|pm)\\b"),
            Regex("\\b\\d{1,2}\\s*(?:am|pm)\\b"),
            Regex("\\b\\d{1,2}:\\d{2}\\b")
        )

        val matches = patterns
            .asSequence()
            .flatMap { pattern ->
                pattern.findAll(content)
            }
            .distinctBy { it.range }
            .toList()
        return matches.singleOrNull()
    }

    private fun parseTime(timeText: String): LocalTime? {
        val normalizedTime = timeText
            .lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
            .trim()

        val twelveHourMatch = Regex(
            "^(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)$"
        ).matchEntire(normalizedTime)

        if (twelveHourMatch != null) {
            val hour12 = twelveHourMatch.groupValues[1]
                .toIntOrNull()
                ?: return null

            val minute = twelveHourMatch.groupValues[2]
                .ifBlank { "0" }
                .toIntOrNull()
                ?: return null

            val meridiem = twelveHourMatch.groupValues[3]

            if (hour12 !in 1..12 || minute !in 0..59) {
                return null
            }

            val hour24 = when {
                meridiem == "am" && hour12 == 12 -> 0
                meridiem == "pm" && hour12 != 12 -> hour12 + 12
                else -> hour12
            }

            return LocalTime.of(
                hour24,
                minute
            )
        }

        val twentyFourHourMatch = Regex(
            "^(\\d{1,2}):(\\d{2})$"
        ).matchEntire(normalizedTime) ?: return null

        val hour = twentyFourHourMatch.groupValues[1]
            .toIntOrNull()
            ?: return null

        val minute = twentyFourHourMatch.groupValues[2]
            .toIntOrNull()
            ?: return null

        if (hour !in 0..23 || minute !in 0..59) {
            return null
        }

        return LocalTime.of(
            hour,
            minute
        )
    }

    private fun parseTitleAndDate(
        beforeTime: String,
        afterTime: String,
        parsedTime: LocalTime
    ): Pair<String, LocalDate>? {
        val titleWithoutDate = beforeTime
            .replace(Regex("\\btoday\\b"), "")
            .replace(Regex("\\btomorrow\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (titleWithoutDate.isBlank()) {
            return null
        }

        val now = LocalDateTime.now()
        val today = now.toLocalDate()

        val explicitDate = when {
            beforeTime.contains("tomorrow") ||
                afterTime.contains("tomorrow") -> {
                today.plusDays(1)
            }

            beforeTime.contains("today") ||
                afterTime.contains("today") -> {
                today
            }

            else -> {
                null
            }
        }

        val date = if (explicitDate != null) {
            explicitDate
        } else {
            // No explicit date: use today if the time is still in the future, otherwise tomorrow
            val todayWithTime = LocalDateTime.of(today, parsedTime)
            if (todayWithTime.isAfter(now)) {
                today
            } else {
                today.plusDays(1)
            }
        }

        return titleWithoutDate to date
    }
}