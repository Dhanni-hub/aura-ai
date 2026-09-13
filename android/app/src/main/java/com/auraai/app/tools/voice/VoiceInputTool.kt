package com.auraai.app.tools.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class VoiceInputTool(
    context: Context,
    private val onListeningStarted: () -> Unit,
    private val onListeningFinished: () -> Unit,
    private val onTranscriptReceived: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    fun startListening() {
        if (isListening) {
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError(
                "Speech recognition is unavailable on this device."
            )
            return
        }

        createRecognizerIfNeeded()

        val recognizer = speechRecognizer

        if (recognizer == null) {
            onError(
                "Voice input could not start. Please try again."
            )
            return
        }

        isListening = true
        onListeningStarted()

        val recognizerIntent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                Locale.getDefault().toLanguageTag()
            )

            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                false
            )

            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "Speak a command for Aura"
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                1
            )
        }

        recognizer.startListening(recognizerIntent)
    }

    fun stopListening() {
        if (!isListening) {
            return
        }

        speechRecognizer?.stopListening()
    }

    fun release() {
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        isListening = false
    }

    private fun createRecognizerIfNeeded() {
        if (speechRecognizer != null) {
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(
            appContext
        ).apply {
            setRecognitionListener(
                object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit

                    override fun onBeginningOfSpeech() = Unit

                    override fun onRmsChanged(rmsdB: Float) = Unit

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() = Unit

                    override fun onError(error: Int) {
                        isListening = false
                        onListeningFinished()
                        onError(errorMessage(error))
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        onListeningFinished()

                        val matches = results
                            ?.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION
                            )
                            .orEmpty()

                        val transcript = matches
                            .firstOrNull()
                            ?.trim()
                            .orEmpty()

                        if (transcript.isBlank()) {
                            onError(
                                "I did not hear a command. Please try again."
                            )
                            return
                        }

                        onTranscriptReceived(transcript)
                    }

                    override fun onPartialResults(
                        partialResults: Bundle?
                    ) = Unit

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) = Unit
                }
            )
        }
    }

    private fun errorMessage(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> {
                "Voice input had an audio problem. Try again."
            }

            SpeechRecognizer.ERROR_CLIENT -> {
                "Voice input was interrupted. Try again."
            }

            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                "Microphone permission is required for voice input."
            }

            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                "Speech recognition needs a network connection right now."
            }

            SpeechRecognizer.ERROR_NO_MATCH -> {
                "I did not understand that. Please try again."
            }

            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                "Voice input is busy. Please wait a moment and try again."
            }

            SpeechRecognizer.ERROR_SERVER -> {
                "The speech recognition service is unavailable. Try again later."
            }

            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                "I did not hear anything. Please try again."
            }

            else -> {
                "Voice input failed. Please try again."
            }
        }
    }
}