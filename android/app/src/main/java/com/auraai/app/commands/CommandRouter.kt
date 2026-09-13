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

            "open youtube",
            "launch youtube",
            "start youtube" -> {
                AuraCommand.OpenYouTube
            }

            "" -> {
                AuraCommand.Empty
            }

            else -> {
                AuraCommand.Unsupported(input)
            }
        }
    }
}