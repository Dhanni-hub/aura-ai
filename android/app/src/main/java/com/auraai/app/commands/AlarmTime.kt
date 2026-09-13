package com.auraai.app.commands

import java.util.Locale

data class AlarmTime(
    val hour: Int,
    val minute: Int
) {
    companion object {

        fun parse(command: String): AlarmTime? {
            val normalizedCommand = command
                .lowercase(Locale.US)
                .trim()
                .replace(Regex("\\s+"), " ")

            val timeText = normalizedCommand
                .replaceFirst(
                    Regex("^set\\s+(an\\s+)?alarm\\s+(for\\s+)?"),
                    ""
                )
                .trim()

            if (timeText.isBlank()) {
                return null
            }

            return parseTwelveHourTime(timeText)
                ?: parseTwentyFourHourTime(timeText)
        }

        private fun parseTwelveHourTime(
            timeText: String
        ): AlarmTime? {
            val match = Regex(
                "^(\\d{1,2})(?::(\\d{1,2}))?\\s*(am|pm)$"
            ).matchEntire(timeText) ?: return null

            val hour12 = match.groupValues[1].toIntOrNull()
                ?: return null

            val minute = match.groupValues[2]
                .ifBlank { "0" }
                .toIntOrNull()
                ?: return null

            val meridiem = match.groupValues[3]

            if (hour12 !in 1..12 || minute !in 0..59) {
                return null
            }

            val hour24 = when {
                meridiem == "am" && hour12 == 12 -> 0
                meridiem == "pm" && hour12 != 12 -> hour12 + 12
                else -> hour12
            }

            return AlarmTime(
                hour = hour24,
                minute = minute
            )
        }

        private fun parseTwentyFourHourTime(
            timeText: String
        ): AlarmTime? {
            val match = Regex(
                "^(\\d{1,2}):(\\d{2})$"
            ).matchEntire(timeText) ?: return null

            val hour = match.groupValues[1].toIntOrNull()
                ?: return null

            val minute = match.groupValues[2].toIntOrNull()
                ?: return null

            if (hour !in 0..23 || minute !in 0..59) {
                return null
            }

            return AlarmTime(
                hour = hour,
                minute = minute
            )
        }
    }
}