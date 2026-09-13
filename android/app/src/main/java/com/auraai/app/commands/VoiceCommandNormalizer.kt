package com.auraai.app.commands

import java.util.Locale

class VoiceCommandNormalizer {

    fun normalize(transcript: String): String {
        var command = transcript
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9:\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        command = command
            .replace(Regex("\\bplease\\b"), "")
            .replace(Regex("\\bthe\\b"), "")
            .replace(Regex("\\ba\\b"), "")
            .replace(Regex("\\ban\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        command = command
            .replace(
                Regex("\\bturn\\s+on\\s+(?:my\\s+)?torch\\b"),
                "turn on flashlight"
            )
            .replace(
                Regex("\\bturn\\s+off\\s+(?:my\\s+)?torch\\b"),
                "turn off flashlight"
            )
            .replace(
                Regex("\\bflash\\s*light\\b"),
                "flashlight"
            )
            .replace(
                Regex("\\bgoogle\\s+map\\b"),
                "google maps"
            )
            .replace(
                Regex("\\byoutube\\s+app\\b"),
                "youtube"
            )
            .replace(
                Regex("\\bchrome\\s+app\\b"),
                "chrome"
            )
            .replace(
                Regex("\\bgmail\\s+app\\b"),
                "gmail"
            )
            .replace(
                Regex("\\bgoogle\\s+maps\\s+app\\b"),
                "google maps"
            )

        command = normalizeAlarmCommand(command)

        return command
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeAlarmCommand(command: String): String {
        if (!command.contains("alarm")) {
            return command
        }

        val normalizedPrefix = command
            .replace(Regex("\\bset\\s+an?\\s+alarm\\b"), "set alarm")
            .replace(Regex("\\bmake\\s+an?\\s+alarm\\b"), "set alarm")
            .replace(Regex("\\bcreate\\s+an?\\s+alarm\\b"), "set alarm")

        val timeMatch = Regex(
            "\\b(?:for\\s+)?(.+?)\\s*(am|pm)\\b"
        ).find(normalizedPrefix)

        if (timeMatch != null) {
            val spokenTime = timeMatch.groupValues[1].trim()
            val meridiem = timeMatch.groupValues[2]

            val normalizedTime = normalizeSpokenTime(
                spokenTime = spokenTime,
                meridiem = meridiem
            )

            if (normalizedTime != null) {
                return "set alarm for $normalizedTime"
            }
        }

        val twentyFourHourMatch = Regex(
            "\\b(?:for\\s+)?(.+)$"
        ).find(normalizedPrefix)

        if (twentyFourHourMatch != null) {
            val spokenTime = twentyFourHourMatch.groupValues[1]
                .trim()

            val normalizedTime = normalizeTwentyFourHourTime(
                spokenTime
            )

            if (normalizedTime != null) {
                return "set alarm for $normalizedTime"
            }
        }

        return normalizedPrefix
    }

    private fun normalizeSpokenTime(
        spokenTime: String,
        meridiem: String
    ): String? {
        val compactTime = spokenTime
            .replace(Regex("\\bfor\\b"), "")
            .replace(Regex("\\bat\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        val numericTime = Regex(
            "^(\\d{1,2})(?::(\\d{2}))?$"
        ).matchEntire(compactTime)

        if (numericTime != null) {
            val hour = numericTime.groupValues[1].toIntOrNull()
                ?: return null

            val minute = numericTime.groupValues[2]
                .ifBlank { "0" }
                .toIntOrNull()
                ?: return null

            if (hour !in 1..12 || minute !in 0..59) {
                return null
            }

            return if (minute == 0) {
                "$hour $meridiem"
            } else {
                "$hour:${minute.toString().padStart(2, '0')} $meridiem"
            }
        }

        val tokens = compactTime
            .split(" ")
            .filter { it.isNotBlank() }

        if (tokens.isEmpty()) {
            return null
        }

        val hour = parseHour(tokens.first()) ?: return null

        val minuteTokens = tokens.drop(1)

        val minute = when {
            minuteTokens.isEmpty() -> 0
            minuteTokens == listOf("o", "clock") -> 0
            minuteTokens == listOf("oh") -> 0
            minuteTokens.first() == "oh" ||
                minuteTokens.first() == "o" -> {
                parseNumberWords(minuteTokens.drop(1))
            }
            else -> {
                parseNumberWords(minuteTokens)
            }
        } ?: return null

        if (hour !in 1..12 || minute !in 0..59) {
            return null
        }

        return if (minute == 0) {
            "$hour $meridiem"
        } else {
            "$hour:${minute.toString().padStart(2, '0')} $meridiem"
        }
    }

    private fun normalizeTwentyFourHourTime(
        spokenTime: String
    ): String? {
        val numericTime = Regex(
            "^(\\d{1,2}):(\\d{2})$"
        ).matchEntire(spokenTime)

        if (numericTime != null) {
            val hour = numericTime.groupValues[1].toIntOrNull()
                ?: return null
            val minute = numericTime.groupValues[2].toIntOrNull()
                ?: return null

            if (hour !in 0..23 || minute !in 0..59) {
                return null
            }

            return "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
        }

        val tokens = spokenTime
            .replace(Regex("\\bfor\\b"), "")
            .replace(Regex("\\bat\\b"), "")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }

        if (tokens.size != 2) {
            return null
        }

        val hour = parseNumberWord(tokens[0])
        val minute = parseNumberWord(tokens[1])

        if (hour !in 0..23 || minute !in 0..59) {
            return null
        }

        return "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    }

    private fun parseHour(token: String): Int? {
        return token.toIntOrNull() ?: parseNumberWord(token)
    }

    private fun parseNumberWords(tokens: List<String>): Int? {
        if (tokens.isEmpty()) {
            return null
        }

        if (tokens.size == 1) {
            return parseNumberWord(tokens.first())
        }

        if (tokens.size == 2) {
            val first = parseNumberWord(tokens[0]) ?: return null
            val second = parseNumberWord(tokens[1]) ?: return null

            return when {
                first in 20..50 && second in 1..9 -> first + second
                first == 0 && second in 0..9 -> second
                else -> null
            }
        }

        return null
    }

    private fun parseNumberWord(token: String): Int? {
        return when (token) {
            "zero" -> 0
            "one" -> 1
            "two", "to", "too" -> 2
            "three" -> 3
            "four", "for" -> 4
            "five" -> 5
            "six" -> 6
            "seven" -> 7
            "eight", "ate" -> 8
            "nine" -> 9
            "ten" -> 10
            "eleven" -> 11
            "twelve" -> 12
            "thirteen" -> 13
            "fourteen" -> 14
            "fifteen" -> 15
            "sixteen" -> 16
            "seventeen" -> 17
            "eighteen" -> 18
            "nineteen" -> 19
            "twenty" -> 20
            "thirty" -> 30
            "forty" -> 40
            "fifty" -> 50
            else -> null
        }
    }
}