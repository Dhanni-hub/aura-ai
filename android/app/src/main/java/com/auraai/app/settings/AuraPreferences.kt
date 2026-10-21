package com.auraai.app.settings

import android.content.Context
import com.auraai.app.commands.ScreenReadMode

object AuraPreferences {
    private const val PREFS_NAME = "aura_settings"
    private const val LEGACY_KEY_VOLUME_BUTTON_ACTIVATION = "volume_button_activation"

    const val KEY_HOTWORD_ENABLED = "hotword_enabled"
    const val KEY_COMPANION_ENABLED = "companion_enabled"
    const val KEY_VOICE_ACTIVATION_MODE = "voice_activation_mode"
    const val KEY_OVERLAY_ENABLED = "overlay_enabled"
    const val KEY_SPEECH_MUTED = "speech_muted"
    const val KEY_MEMORY_ENABLED = "memory_enabled"
    const val KEY_SCREEN_READER_MODE = "screen_reader_default_mode"
    const val KEY_THEME = "theme"
    const val KEY_TEXT_SIZE = "text_size"
    const val KEY_COMPANION_END_PHRASE = "companion_end_phrase"
    const val KEY_COMPANION_TIMEOUT_SECONDS = "companion_timeout_seconds"
    const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
    const val KEY_SELECTED_ACTIVATION_METHOD = "selected_activation_method"
    const val KEY_EDGE_GLOW = "appearance_edge_glow"
    const val KEY_OVERLAY_TRANSPARENCY = "appearance_overlay_transparency"
    const val KEY_APPEARANCE_TEXT_SCALE = "appearance_text_scale"
    const val KEY_REDUCED_MOTION = "appearance_reduced_motion"
    const val KEY_HIGH_CONTRAST = "appearance_high_contrast"

    fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun disableLegacyVolumeActivation(context: Context) {
        val preferences = prefs(context)
        val editor = preferences.edit().remove(LEGACY_KEY_VOLUME_BUTTON_ACTIVATION)
        if (preferences.getString(KEY_SELECTED_ACTIVATION_METHOD, null) == "VolumeButton") {
            editor.putString(KEY_SELECTED_ACTIVATION_METHOD, "TapToTalk")
        }
        editor.apply()
    }

    fun getVoiceActivationMode(context: Context): VoiceActivationMode {
        val saved = prefs(context).getString(KEY_VOICE_ACTIVATION_MODE, VoiceActivationMode.TAP_TO_TALK.name)
        return runCatching { VoiceActivationMode.valueOf(saved ?: VoiceActivationMode.TAP_TO_TALK.name) }
            .getOrDefault(VoiceActivationMode.TAP_TO_TALK)
    }

    fun setVoiceActivationMode(context: Context, mode: VoiceActivationMode) {
        prefs(context).edit().putString(KEY_VOICE_ACTIVATION_MODE, mode.name).apply()
    }

    fun isHotwordEnabled(context: Context): Boolean =
        resolveHotwordEnabled(
            hasDedicatedPreference = prefs(context).contains(KEY_HOTWORD_ENABLED),
            savedValue = prefs(context).getBoolean(KEY_HOTWORD_ENABLED, false),
            legacyMode = getVoiceActivationMode(context)
        )

    fun setHotwordEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HOTWORD_ENABLED, enabled).apply()
    }

    fun isCompanionEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_COMPANION_ENABLED, false)

    fun setCompanionEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_COMPANION_ENABLED, enabled).apply()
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

    fun isOnboardingComplete(context: Context): Boolean {
        val preferences = prefs(context)
        val existingInstallation = listOf(
            KEY_VOICE_ACTIVATION_MODE,
            KEY_THEME,
            KEY_OVERLAY_ENABLED,
            KEY_HOTWORD_ENABLED,
            KEY_MEMORY_ENABLED,
        ).any(preferences::contains)
        return preferences.getBoolean(KEY_ONBOARDING_COMPLETE, existingInstallation)
    }

    fun setOnboardingComplete(context: Context, complete: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONBOARDING_COMPLETE, complete).apply()
    }

    fun getEdgeGlow(context: Context): Float =
        prefs(context).getFloat(KEY_EDGE_GLOW, 0.6f).coerceIn(0f, 1f)

    fun setEdgeGlow(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_EDGE_GLOW, value.coerceIn(0f, 1f)).apply()
    }

    fun getOverlayTransparency(context: Context): Float =
        prefs(context).getFloat(KEY_OVERLAY_TRANSPARENCY, 0.5f).coerceIn(0f, 1f)

    fun setOverlayTransparency(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_OVERLAY_TRANSPARENCY, value.coerceIn(0f, 1f)).apply()
    }

    fun getAppearanceTextScale(context: Context): Float =
        prefs(context).getFloat(KEY_APPEARANCE_TEXT_SCALE, getTextSize(context).scale).coerceIn(0.8f, 1.5f)

    fun setAppearanceTextScale(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_APPEARANCE_TEXT_SCALE, value.coerceIn(0.8f, 1.5f)).apply()
    }

    fun isReducedMotion(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REDUCED_MOTION, false)

    fun setReducedMotion(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REDUCED_MOTION, enabled).apply()
    }

    fun isHighContrast(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HIGH_CONTRAST, false)

    fun setHighContrast(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HIGH_CONTRAST, enabled).apply()
    }

    fun getCompanionEndPhrase(context: Context): String =
        prefs(context).getString(KEY_COMPANION_END_PHRASE, CompanionModePolicy.DEFAULT_END_PHRASE)?.trim()
            ?.takeIf { it.isNotBlank() } ?: CompanionModePolicy.DEFAULT_END_PHRASE

    fun setCompanionEndPhrase(context: Context, phrase: String) {
        prefs(context).edit().putString(KEY_COMPANION_END_PHRASE, phrase.trim()).apply()
    }

    fun getCompanionTimeoutSeconds(context: Context): Int {
        val saved = prefs(context).getInt(KEY_COMPANION_TIMEOUT_SECONDS, 30)
        return saved.takeIf { it in CompanionModePolicy.INACTIVITY_TIMEOUT_SECONDS } ?: 30
    }

    fun setCompanionTimeoutSeconds(context: Context, seconds: Int) {
        if (seconds in CompanionModePolicy.INACTIVITY_TIMEOUT_SECONDS) {
            prefs(context).edit().putInt(KEY_COMPANION_TIMEOUT_SECONDS, seconds).apply()
        }
    }

    fun getDefaultScreenReadMode(context: Context): ScreenReadMode {
        val saved = prefs(context).getString(KEY_SCREEN_READER_MODE, ScreenReadMode.FULL.name)
        return runCatching { ScreenReadMode.valueOf(saved ?: ScreenReadMode.FULL.name) }
            .getOrDefault(ScreenReadMode.FULL)
    }

    fun setDefaultScreenReadMode(context: Context, mode: ScreenReadMode) {
        prefs(context).edit().putString(KEY_SCREEN_READER_MODE, mode.name).apply()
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

internal fun resolveHotwordEnabled(
    hasDedicatedPreference: Boolean,
    savedValue: Boolean,
    @Suppress("UNUSED_PARAMETER") legacyMode: VoiceActivationMode
): Boolean = hasDedicatedPreference && savedValue
