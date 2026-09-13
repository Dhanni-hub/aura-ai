package com.auraai.app.tools.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.UUID

class SpeechTool(
    context: Context,
    private val onReady: () -> Unit = {},
    private val onUnavailable: () -> Unit = {}
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext

    private var textToSpeech: TextToSpeech? = null
    private var isReady = false
    private var isMuted = false

    init {
        textToSpeech = TextToSpeech(
            appContext,
            this
        )
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            isReady = false
            onUnavailable()
            return
        }

        val engine = textToSpeech ?: run {
            onUnavailable()
            return
        }

        val nigeriaEnglish = Locale("en", "NG")

        val languageResult = engine.setLanguage(nigeriaEnglish)

        if (
            languageResult == TextToSpeech.LANG_MISSING_DATA ||
            languageResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.setLanguage(Locale.US)
        }

        engine.setSpeechRate(1.0f)
        engine.setPitch(1.0f)

        isReady = true
        onReady()
    }

    fun speak(message: String) {
        if (!isReady || isMuted || message.isBlank()) {
            return
        }

        textToSpeech?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            UUID.randomUUID().toString()
        )
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted

        if (muted) {
            stop()
        }
    }

    fun isMuted(): Boolean {
        return isMuted
    }

    fun stop() {
        textToSpeech?.stop()
    }

    fun release() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        isReady = false
    }
}