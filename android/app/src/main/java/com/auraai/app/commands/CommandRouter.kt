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

            command in setOf(
                "close aura",
                "close yourself",
                "exit aura",
                "exit",
                "quit aura"
            ) -> {
                AuraCommand.CloseAura
            }

            command.startsWith("close ") ||
                command.startsWith("manage ") -> {
                val appAlias = command
                    .replaceFirst(
                        Regex("^(close|manage)\\s+"),
                        ""
                    )
                    .trim()

                if (appAlias.isBlank()) {
                    AuraCommand.Unsupported
                } else {
                    AuraCommand.ManageApp(appAlias)
                }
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

            command.startsWith("text ") ||
                command.startsWith("message ") ||
                command.startsWith("sms ") -> {
                parseMessageCommand(command)
            }

            else -> {
                AuraCommand.Unsupported
            }
        }
    }

    private fun parseMessageCommand(
        command: String
    ): AuraCommand {
        val content = command
            .replaceFirst(
                Regex("^(text|message|sms)\\s+"),
                ""
            )
            .trim()

        val splitIndex = content.indexOf(" ")

        if (splitIndex <= 0 || splitIndex >= content.length - 1) {
            return AuraCommand.Unsupported
        }

        val recipient = content
            .substring(0, splitIndex)
            .trim()

        val message = content
            .substring(splitIndex + 1)
            .trim()

        if (recipient.isBlank() || message.isBlank()) {
            return AuraCommand.Unsupported
        }

        val phoneNumber = normalizePhoneNumber(recipient)

        return if (phoneNumber != null) {
            AuraCommand.SendMessageToNumber(
                phoneNumber = phoneNumber,
                message = message
            )
        } else {
            AuraCommand.SendMessageToContact(
                contactName = recipient,
                message = message
            )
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