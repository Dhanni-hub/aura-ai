package com.auraai.app.commands

import java.util.Locale

class CommandRouter {

    fun route(input: String): AuraCommand {
        val normalized = input
            .trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")

        return when (normalized) {
            "turn on flashlight",
            "flashlight on",
            "torch on",
            "turn on torch" -> {
                AuraCommand.TurnFlashlightOn
            }

            "turn off flashlight",
            "flashlight off",
            "torch off",
            "turn off torch" -> {
                AuraCommand.TurnFlashlightOff
            }

            "" -> {
                AuraCommand.Empty
            }

            else -> {
                parseAlarmCommand(normalized)
                    ?: parseOpenAppCommand(normalized, input)
                    ?: AuraCommand.Unsupported(input)
            }
        }
    }

    private fun parseAlarmCommand(
        normalized: String
    ): AuraCommand? {
        val prefixes = listOf(
            "set alarm for ",
            "set an alarm for "
        )

        val prefix = prefixes.firstOrNull { value ->
            normalized.startsWith(value)
        } ?: return null

        val timeText = normalized.removePrefix(prefix).trim()

        val alarmTime = parseTime(timeText) ?: return null

        return AuraCommand.SetAlarm(alarmTime)
    }

    private fun parseTime(text: String): AlarmTime? {
        val match = Regex(
            """^(\d{1,2})(?::(\d{2}))?\s*(am|pm)?$"""
        ).matchEntire(text) ?: return null

        val enteredHour = match.groupValues[1].toIntOrNull() ?: return null
        val enteredMinute = match.groupValues[2]
            .ifBlank { "0" }
            .toIntOrNull() ?: return null

        val suffix = match.groupValues[3]

        if (enteredMinute !in 0..59) {
            return null
        }

        val hour24 = when (suffix) {
            "am" -> {
                if (enteredHour !in 1..12) return null
                if (enteredHour == 12) 0 else enteredHour
            }

            "pm" -> {
                if (enteredHour !in 1..12) return null
                if (enteredHour == 12) 12 else enteredHour + 12
            }

            else -> {
                if (enteredHour !in 0..23) return null
                enteredHour
            }
        }

        return AlarmTime(
            hour = hour24,
            minute = enteredMinute
        )
    }

    private fun parseOpenAppCommand(
        normalized: String,
        originalInput: String
    ): AuraCommand? {
        val prefixes = listOf(
            "open ",
            "launch ",
            "start "
        )

        val prefix = prefixes.firstOrNull { value ->
            normalized.startsWith(value)
        } ?: return null

        val appAlias = normalized.removePrefix(prefix).trim()

        return if (appAlias.isNotEmpty()) {
            AuraCommand.OpenApp(appAlias)
        } else {
            AuraCommand.Unsupported(originalInput)
        }
    }
}