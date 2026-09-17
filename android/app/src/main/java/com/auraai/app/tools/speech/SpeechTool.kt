package com.auraai.app.tools.speech

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class SpeechTool(
    context: Context,
    private val onReady: () -> Unit = {},
    private val onUnavailable: () -> Unit = {},
    private val onListenAfterSpeech: () -> Unit = {},
    private val onSpeechStarted: () -> Unit = {},
    private val onSpeechFinished: () -> Unit = {}
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext

    private var textToSpeech: TextToSpeech? = null
    private var isReady = false
    private var isMuted = false

    private var listenAfterUtteranceId: String? = null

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

        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) {
                    onSpeechStarted()
                }

                override fun onDone(utteranceId: String) {
                    onSpeechFinished()
                    handleUtteranceFinished(utteranceId)
                }

                override fun onError(utteranceId: String) {
                    onSpeechFinished()
                    handleUtteranceFinished(utteranceId)
                }

                override fun onError(
                    utteranceId: String,
                    errorCode: Int
                ) {
                    onSpeechFinished()
                    handleUtteranceFinished(utteranceId)
                }

                override fun onStop(
                    utteranceId: String,
                    interrupted: Boolean
                ) {
                    onSpeechFinished()
                    if (!interrupted) {
                        handleUtteranceFinished(utteranceId)
                    }
                }

                override fun onBeginSynthesis(
                    utteranceId: String,
                    sampleRateInHz: Int,
                    audioFormat: Int,
                    channelCount: Int
                ) = Unit

                override fun onAudioAvailable(
                    utteranceId: String,
                    audio: ByteArray
                ) = Unit

                override fun onRangeStart(
                    utteranceId: String,
                    start: Int,
                    end: Int,
                    frame: Int
                ) = Unit
            }
        )

        isReady = true
        onReady()
    }

    fun speak(message: String) {
        speak(
            message = message,
            listenAfterSpeech = false
        )
    }

    fun speakAndListen(message: String) {
        speak(
            message = message,
            listenAfterSpeech = true
        )
    }

    fun speak(
        message: String,
        listenAfterSpeech: Boolean
    ) {
        if (!isReady || isMuted || message.isBlank()) {
            return
        }

        val utteranceId = UUID.randomUUID().toString()

        listenAfterUtteranceId = if (listenAfterSpeech) {
            utteranceId
        } else {
            null
        }

        textToSpeech?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            Bundle(),
            utteranceId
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
        listenAfterUtteranceId = null
        textToSpeech?.stop()
    }

    fun release() {
        listenAfterUtteranceId = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        isReady = false
    }

    private fun handleUtteranceFinished(
        utteranceId: String
    ) {
        if (utteranceId != listenAfterUtteranceId) {
            return
        }

        listenAfterUtteranceId = null
        onListenAfterSpeech()
    }
}