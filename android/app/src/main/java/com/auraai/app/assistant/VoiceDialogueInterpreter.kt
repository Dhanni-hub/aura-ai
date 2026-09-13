package com.auraai.app.assistant

import java.util.Locale

sealed interface VoiceDialogueResponse {

    data object Yes : VoiceDialogueResponse

    data object No : VoiceDialogueResponse

    data object Cancel : VoiceDialogueResponse

    data object Repeat : VoiceDialogueResponse

    data class Choice(
        val index: Int
    ) : VoiceDialogueResponse

    data object Unknown : VoiceDialogueResponse
}

class VoiceDialogueInterpreter {

    fun interpret(transcript: String): VoiceDialogueResponse {
        val response = transcript
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        return when (response) {
            "yes",
            "yeah",
            "yep",
            "yes please",
            "confirm",
            "confirm it",
            "go ahead",
            "do it",
            "call now",
            "set it" -> {
                VoiceDialogueResponse.Yes
            }

            "no",
            "nope",
            "no thanks",
            "dont",
            "do not" -> {
                VoiceDialogueResponse.No
            }

            "cancel",
            "cancel it",
            "stop",
            "never mind",
            "nevermind",
            "forget it" -> {
                VoiceDialogueResponse.Cancel
            }

            "repeat",
            "say that again",
            "again",
            "repeat that" -> {
                VoiceDialogueResponse.Repeat
            }

            "first",
            "one",
            "option one",
            "number one",
            "the first one" -> {
                VoiceDialogueResponse.Choice(0)
            }

            "second",
            "two",
            "option two",
            "number two",
            "the second one" -> {
                VoiceDialogueResponse.Choice(1)
            }

            "third",
            "three",
            "option three",
            "number three",
            "the third one" -> {
                VoiceDialogueResponse.Choice(2)
            }

            "fourth",
            "four",
            "option four",
            "number four",
            "the fourth one" -> {
                VoiceDialogueResponse.Choice(3)
            }

            "fifth",
            "five",
            "option five",
            "number five",
            "the fifth one" -> {
                VoiceDialogueResponse.Choice(4)
            }

            else -> {
                VoiceDialogueResponse.Unknown
            }
        }
    }
}