package com.auraai.app.settings

import android.content.Context
import com.auraai.app.commands.ScreenReadMode

object AuraPreferences {
    private const val PREFS_NAME = "aura_settings"

    const val KEY_HOTWORD_ENABLED = "hotword_enabled"
    const val KEY_OVERLAY_ENABLED = "overlay_enabled"
    const val KEY_SPEECH_MUTED = "speech_muted"
    const val KEY_SCREEN_READER_MODE = "screen_reader_default_mode"

    fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDefaultScreenReadMode(context: Context): ScreenReadMode {
        val saved = prefs(context).getString(KEY_SCREEN_READER_MODE, ScreenReadMode.FULL.name)
        return runCatching { ScreenReadMode.valueOf(saved ?: ScreenReadMode.FULL.name) }
            .getOrDefault(ScreenReadMode.FULL)
    }
}
