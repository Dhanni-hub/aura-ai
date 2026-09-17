package com.auraai.app.tools.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

class VoiceInputTool(
    context: Context,
    private val onListeningStarted: () -> Unit,
    private val onListeningFinished: () -> Unit,
    private val onTranscriptReceived: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onHotwordDetected: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isHotwordMode = false
    private var lastRestartTime = 0L

    fun startHotwordListening() {
        if (isListening) return
        
        // Rate limit restarts to avoid system beeps and CPU load
        val now = System.currentTimeMillis()
        if (now - lastRestartTime < 1000) {
            mainHandler.postDelayed({ startHotwordListening() }, 1000 - (now - lastRestartTime))
            return
        }
        lastRestartTime = now

        Log.d("AuraVoice", "Hotword listener started")
        isHotwordMode = true
        startListeningInternal(isHotword = true)
    }

    fun startListening() {
        if (isListening && !isHotwordMode) {
            return
        }
        if (isListening && isHotwordMode) {
            stopListening()
        }
        Log.d("AuraVoice", "Command listener started")
        isHotwordMode = false
        startListeningInternal(isHotword = false)
    }

    private fun startListeningInternal(isHotword: Boolean) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError("Speech recognition is unavailable on this device.")
            return
        }

        createRecognizerIfNeeded()
        val recognizer = speechRecognizer ?: run {
            onError("Voice input could not start. Please try again.")
            return
        }

        isListening = true
        if (!isHotword) {
            onListeningStarted()
        } else {
            // Mute system beeps during hotword cycle
            suppressSystemBeeps(true)
        }

        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true) // Always use partial for responsive hotword
            if (!isHotword) putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a command for Aura")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        recognizer.startListening(recognizerIntent)
    }

    private fun suppressSystemBeeps(suppress: Boolean) {
        try {
            if (suppress) {
                audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_MUTE, 0)
                audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_MUTE, 0)
            } else {
                audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_UNMUTE, 0)
                audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_UNMUTE, 0)
            }
        } catch (e: Exception) {
            Log.e("AuraVoice", "Error adjusting volume", e)
        }
    }

    fun stopListening() {
        if (!isListening) {
            return
        }
        Log.d("AuraVoice", "Voice input stopped")
        speechRecognizer?.stopListening()
        suppressSystemBeeps(false)
    }

    fun release() {
        Log.d("AuraVoice", "Voice input released")
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        isListening = false
        suppressSystemBeeps(false)
        mainHandler.removeCallbacksAndMessages(null)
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
                        val wasHotword = isHotwordMode
                        isListening = false
                        isHotwordMode = false
                        suppressSystemBeeps(false)

                        if (!wasHotword) {
                            onListeningFinished()
                            onError(errorMessage(error))
                        } else {
                            // Restart hotword listening on timeout/error with a small cooldown
                            mainHandler.postDelayed({
                                startHotwordListening()
                            }, 500)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val wasHotword = isHotwordMode
                        isListening = false
                        isHotwordMode = false
                        suppressSystemBeeps(false)

                        if (!wasHotword) onListeningFinished()

                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val transcript = matches.firstOrNull()?.trim().orEmpty()

                        if (wasHotword) {
                            if (isAuraHotword(transcript)) {
                                Log.d("AuraVoice", "Hotword detected in results")
                                onHotwordDetected()
                            } else {
                                startHotwordListening()
                            }
                        } else {
                            if (transcript.isBlank()) {
                                onError("I did not hear a command. Please try again.")
                                return
                            }
                            onTranscriptReceived(transcript)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (isHotwordMode) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                            val transcript = matches.firstOrNull()?.trim().orEmpty()
                            if (isAuraHotword(transcript)) {
                                Log.d("AuraVoice", "Hotword detected in partials")
                                isListening = false
                                isHotwordMode = false
                                suppressSystemBeeps(false)
                                speechRecognizer?.cancel() // Stop immediately to start command session
                                onHotwordDetected()
                            }
                        }
                    }

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) = Unit
                }
            )
        }
    }

    private fun isAuraHotword(transcript: String): Boolean {
        val normalized = transcript.lowercase(Locale.US)
        // Look for keywords as discrete words or at boundaries
        val keywords = listOf("aura", "hey aura", "hallo aura", "hello aura")
        return keywords.any { keyword ->
            normalized == keyword || 
            normalized.endsWith(" $keyword") || 
            normalized.startsWith("$keyword ") || 
            normalized.contains(" $keyword ")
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