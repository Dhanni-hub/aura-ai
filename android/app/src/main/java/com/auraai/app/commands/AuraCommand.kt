package com.auraai.app.commands

sealed interface AuraCommand {
    data object TurnFlashlightOn : AuraCommand
    data object TurnFlashlightOff : AuraCommand

    data class OpenApp(
        val appAlias: String
    ) : AuraCommand

    data object Empty : AuraCommand

    data class Unsupported(
        val originalText: String
    ) : AuraCommand
}