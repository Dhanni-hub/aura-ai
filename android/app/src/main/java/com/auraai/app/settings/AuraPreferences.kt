package com.auraai.app.settings

import android.content.Context
import com.auraai.app.commands.ScreenReadMode

object AuraPreferences {
    private const val PREFS_NAME = "aura_settings"

    const val KEY_HOTWORD_ENABLED = "hotword_enabled"
    const val KEY_VOICE_ACTIVATION_MODE = "voice_activation_mode"
    const val KEY_OVERLAY_ENABLED = "overlay_enabled"
    const val KEY_SPEECH_MUTED = "speech_muted"
    const val KEY_MEMORY_ENABLED = "memory_enabled"
    const val KEY_SCREEN_READER_MODE = "screen_reader_default_mode"
    const val KEY_THEME = "theme"
    const val KEY_TEXT_SIZE = "text_size"
    private const val KEY_HOTWORD_SAFETY_RESET_DONE = "hotword_safety_reset_done"

    fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getVoiceActivationMode(context: Context): VoiceActivationMode {
        val saved = prefs(context).getString(KEY_VOICE_ACTIVATION_MODE, VoiceActivationMode.TAP_TO_TALK.name)
        return runCatching { VoiceActivationMode.valueOf(saved ?: VoiceActivationMode.TAP_TO_TALK.name) }
            .getOrDefault(VoiceActivationMode.TAP_TO_TALK)
    }

    fun setVoiceActivationMode(context: Context, mode: VoiceActivationMode) {
        prefs(context).edit()
            .putString(KEY_VOICE_ACTIVATION_MODE, mode.name)
            .putBoolean(KEY_HOTWORD_ENABLED, mode == VoiceActivationMode.HOTWORD)
            .apply()
    }

    fun isHotwordEnabled(context: Context): Boolean {
        return getVoiceActivationMode(context) == VoiceActivationMode.HOTWORD &&
            prefs(context).getBoolean(KEY_HOTWORD_ENABLED, false)
    }

    fun isMemoryEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MEMORY_ENABLED, true)

    fun setMemoryEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MEMORY_ENABLED, enabled).apply()
    }

    fun getTheme(context: Context): AuraTheme = prefs(context).getString(KEY_THEME, AuraTheme.SYSTEM.name)
        ?.let { saved -> runCatching { AuraTheme.valueOf(saved) }.getOrDefault(AuraTheme.SYSTEM) }
        ?: AuraTheme.SYSTEM

    fun setTheme(context: Context, theme: AuraTheme) {
        prefs(context).edit().putString(KEY_THEME, theme.name).apply()
    }

    fun getTextSize(context: Context): AuraTextSize = prefs(context).getString(KEY_TEXT_SIZE, AuraTextSize.DEFAULT.name)
        ?.let { saved -> runCatching { AuraTextSize.valueOf(saved) }.getOrDefault(AuraTextSize.DEFAULT) }
        ?: AuraTextSize.DEFAULT

    fun setTextSize(context: Context, textSize: AuraTextSize) {
        prefs(context).edit().putString(KEY_TEXT_SIZE, textSize.name).apply()
    }

    fun applyHotwordSafetyReset(context: Context) {
        val prefs = prefs(context)
        if (!prefs.getBoolean(KEY_HOTWORD_SAFETY_RESET_DONE, false)) {
            prefs.edit()
                .putBoolean(KEY_HOTWORD_ENABLED, false)
                .putBoolean(KEY_HOTWORD_SAFETY_RESET_DONE, true)
                .apply()
        }
    }

    fun getDefaultScreenReadMode(context: Context): ScreenReadMode {
        val saved = prefs(context).getString(KEY_SCREEN_READER_MODE, ScreenReadMode.FULL.name)
        return runCatching { ScreenReadMode.valueOf(saved ?: ScreenReadMode.FULL.name) }
            .getOrDefault(ScreenReadMode.FULL)
    }
}

enum class VoiceActivationMode {
    TAP_TO_TALK,
    HOTWORD
}

enum class AuraTheme {
    LIGHT, DARK, SYSTEM
}

enum class AuraTextSize(val scale: Float) {
    SMALL(0.9f), DEFAULT(1f), LARGE(1.15f)
}
