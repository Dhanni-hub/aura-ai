package com.auraai.app.commands

import java.util.Locale

class CommandRouter {

    fun route(input: String): AuraCommand {
        val command = input
            .lowercase(Locale.US)
            .trim()
            .replace(Regex("\\s+"), " ")

        if (command.isBlank()) {
            return AuraCommand.Empty
        }

        return when {
            command in setOf(
                "turn on flashlight",
                "flashlight on",
                "turn flashlight on"
            ) -> {
                AuraCommand.TurnFlashlightOn
            }

            command in setOf(
                "turn off flashlight",
                "flashlight off",
                "turn flashlight off"
            ) -> {
                AuraCommand.TurnFlashlightOff
            }

            command.startsWith("open ") -> {
                val appAlias = command
                    .removePrefix("open ")
                    .trim()

                if (appAlias.isBlank()) {
                    AuraCommand.Unsupported
                } else {
                    AuraCommand.OpenApp(appAlias)
                }
            }

            command.startsWith("set alarm") ||
                command.startsWith("set an alarm") -> {
                val time = AlarmTime.parse(command)

                if (time != null) {
                    AuraCommand.SetAlarm(time)
                } else {
                    AuraCommand.Unsupported
                }
            }

            command.startsWith("call ") -> {
                val target = command
                    .removePrefix("call ")
                    .trim()

                if (target.isBlank()) {
                    AuraCommand.Unsupported
                } else {
                    val phoneNumber = normalizePhoneNumber(target)

                    if (phoneNumber != null) {
                        AuraCommand.CallNumber(phoneNumber)
                    } else {
                        AuraCommand.CallContact(target)
                    }
                }
            }

            command.startsWith("dial ") ||
                command.startsWith("phone ") -> {
                val rawNumber = command
                    .replaceFirst(
                        Regex("^(dial|phone)\\s+"),
                        ""
                    )
                    .trim()

                val phoneNumber = normalizePhoneNumber(rawNumber)

                if (phoneNumber != null) {
                    AuraCommand.CallNumber(phoneNumber)
                } else {
                    AuraCommand.Unsupported
                }
            }

            else -> {
                AuraCommand.Unsupported
            }
        }
    }

    private fun normalizePhoneNumber(rawNumber: String): String? {
        val trimmed = rawNumber.trim()

        if (trimmed.isBlank()) {
            return null
        }

        val hasLeadingPlus = trimmed.startsWith("+")

        val digits = trimmed.filter { character ->
            character.isDigit()
        }

        if (digits.length !in 7..15) {
            return null
        }

        return if (hasLeadingPlus) {
            "+$digits"
        } else {
            digits
        }
    }
}