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
                parseOpenAppCommand(normalized, input)
                    ?: AuraCommand.Unsupported(input)
            }
        }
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