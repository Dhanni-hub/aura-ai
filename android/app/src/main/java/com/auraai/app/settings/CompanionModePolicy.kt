package com.auraai.app.settings

object CompanionModePolicy {
    const val DEFAULT_END_PHRASE = "That's all, Aura"
    val INACTIVITY_TIMEOUT_SECONDS = listOf(15, 30, 60, 300, 0)

    fun matchesEndPhrase(input: String, configuredPhrase: String): Boolean {
        val configured = normalize(configuredPhrase)
        return configured.isNotBlank() && normalize(input) == configured
    }

    private fun normalize(value: String): String = value
        .lowercase()
        .replace("'", "")
        .replace("’", "")
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}