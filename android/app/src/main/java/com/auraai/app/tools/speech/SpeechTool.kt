package com.auraai.app.tools.speech

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.UUID

enum class SpeechRequestResult {
    QUEUED,
    NOT_READY,
    MUTED,
    BLANK,
    FAILED
}

class SpeechTool(
    context: Context,
    private val onReady: () -> Unit = {},
    private val onUnavailable: () -> Unit = {},
    private val onListenAfterSpeech: () -> Unit = {},
    private val onSpeechStarted: (String) -> Unit = {},
    private val onSpeechFinished: (String, Boolean) -> Unit = { _, _ -> },
    private val onSpeechError: (String, Int?) -> Unit = { _, _ -> }
) : TextToSpeech.OnInitListener {

    private val tag = "AuraTts"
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
                    Log.d(tag, "TTS_STARTED utterance=$utteranceId")
                    onSpeechStarted(utteranceId)
                }

                override fun onDone(utteranceId: String) {
                    Log.d(tag, "TTS_COMPLETED utterance=$utteranceId")
                    onSpeechFinished(utteranceId, true)
                    handleUtteranceFinished(utteranceId)
                }

                override fun onError(utteranceId: String) {
                    Log.d(tag, "TTS_ERROR utterance=$utteranceId")
                    onSpeechError(utteranceId, null)
                    onSpeechFinished(utteranceId, false)
                    clearListenAfter(utteranceId)
                }

                override fun onError(
                    utteranceId: String,
                    errorCode: Int
                ) {
                    Log.d(tag, "TTS_ERROR utterance=$utteranceId code=$errorCode")
                    onSpeechError(utteranceId, errorCode)
                    onSpeechFinished(utteranceId, false)
                    clearListenAfter(utteranceId)
                }

                override fun onStop(
                    utteranceId: String,
                    interrupted: Boolean
                ) {
                    Log.d(tag, "TTS_STOPPED utterance=$utteranceId interrupted=$interrupted")
                    onSpeechFinished(utteranceId, false)
                    if (!interrupted) {
                        handleUtteranceFinished(utteranceId)
                    } else {
                        clearListenAfter(utteranceId)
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
    ): String? {
        return speakForResult(message, listenAfterSpeech).utteranceId
    }

    fun speakForResult(
        message: String,
        listenAfterSpeech: Boolean = false,
        utteranceIdOverride: String? = null
    ): SpeechRequest {
        if (message.isBlank()) {
            Log.d(tag, "TTS_REQUEST_SKIPPED reason=blank")
            return SpeechRequest(SpeechRequestResult.BLANK, null)
        }
        if (!isReady) {
            Log.d(tag, "TTS_REQUEST_SKIPPED reason=not_ready")
            return SpeechRequest(SpeechRequestResult.NOT_READY, null)
        }
        if (isMuted) {
            Log.d(tag, "TTS_REQUEST_SKIPPED reason=muted")
            return SpeechRequest(SpeechRequestResult.MUTED, null)
        }

        val utteranceId = utteranceIdOverride ?: UUID.randomUUID().toString()
        Log.d(tag, "TTS_REQUESTED utterance=$utteranceId listenAfter=$listenAfterSpeech")

        listenAfterUtteranceId = if (listenAfterSpeech) {
            utteranceId
        } else {
            null
        }

        val result = textToSpeech?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            Bundle(),
            utteranceId
        ) ?: TextToSpeech.ERROR

        return if (result == TextToSpeech.SUCCESS) {
            SpeechRequest(SpeechRequestResult.QUEUED, utteranceId)
        } else {
            Log.d(tag, "TTS_REQUEST_FAILED utterance=$utteranceId result=$result")
            listenAfterUtteranceId = null
            SpeechRequest(SpeechRequestResult.FAILED, null)
        }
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

    private fun clearListenAfter(utteranceId: String) {
        if (utteranceId == listenAfterUtteranceId) {
            listenAfterUtteranceId = null
        }
    }
}

data class SpeechRequest(
    val result: SpeechRequestResult,
    val utteranceId: String?
)
