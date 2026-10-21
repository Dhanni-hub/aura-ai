package com.auraai.app.tools

object AuraResponseCopy {
    const val NO_SPEECH = "I didn't catch that."
    const val UNCLEAR_SPEECH = "I couldn't understand that clearly."
    const val UNSUPPORTED = "I can't complete that yet."
    const val MISSING_INFORMATION = "I need one more detail."
    const val PERMISSION_REQUIRED = "I need access to this feature."
    const val EXECUTION_FAILED = "I couldn't complete that."
    const val SUCCESS = "Done."

    fun forError(detail: String): String {
        val normalized = detail.lowercase()
        return when {
            listOf("did not hear", "didn't hear", "didn't catch", "speech timeout", "no speech").any(normalized::contains) ->
                NO_SPEECH
            listOf("could not understand", "couldn't understand", "not sure what", "unclear speech").any(normalized::contains) ->
                UNCLEAR_SPEECH
            listOf("unsupported", "do not support", "don't support", "does not support").any(normalized::contains) ->
                UNSUPPORTED
            listOf("permission", "access denied", "accessibility", "microphone access").any(normalized::contains) ->
                PERMISSION_REQUIRED
            listOf("missing", "required argument", "provide a", "one more detail", "please say").any(normalized::contains) ->
                MISSING_INFORMATION
            else -> EXECUTION_FAILED
        }
    }
}
