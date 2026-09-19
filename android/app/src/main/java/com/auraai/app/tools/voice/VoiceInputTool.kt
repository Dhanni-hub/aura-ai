package com.auraai.app.tools.voice

import android.content.Context
import android.content.Intent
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
    private val onHotwordDetected: () -> Unit = {},
    private val isHotwordEnabled: () -> Boolean = { true }
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isHotwordMode = false
    private var lastRestartTime = 0L
    private var hotwordDetectedLatch = false
    private var ignoreNextRecognizerError = false
    private var lastOwner = AuraAudioOwner.NONE

    fun startHotwordListening() {
        if (!isHotwordEnabled()) {
            Log.d("AuraVoice", "Hotword disabled - not starting")
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.DISABLED)
            return
        }
        if (isListening) {
            Log.d("AuraVoice", "Hotword skipped because recognizer is already listening")
            return
        }
        if (!AuraAudioCoordinator.acquire(AuraAudioOwner.HOTWORD)) {
            Log.d("AuraVoice", "Microphone busy - skipping hotword")
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
            rearmHotwordIfEnabled(2_000L)
            return
        }
        
        // Rate limit restarts to avoid system beeps and CPU load
        val now = System.currentTimeMillis()
        if (now - lastRestartTime < 1000) {
            AuraAudioCoordinator.release(AuraAudioOwner.HOTWORD)
            mainHandler.postDelayed({ startHotwordListening() }, 1000 - (now - lastRestartTime))
            return
        }
        lastRestartTime = now

        Log.d("AuraVoice", "Hotword listener started")
        isHotwordMode = true
        lastOwner = AuraAudioOwner.HOTWORD
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.HOTWORD_LISTENING)
        startListeningInternal(isHotword = true)
    }

    fun startListening(owner: AuraAudioOwner = AuraAudioOwner.TAP_TO_TALK) {
        if (isListening && !isHotwordMode) {
            return
        }
        if (isListening && isHotwordMode) {
            Log.d("AuraVoice", "Starting voice command - pausing hotword")
            cancelCurrentRecognition()
            mainHandler.postDelayed({ startListening(owner) }, 350)
            return
        }
        if (!AuraAudioCoordinator.acquire(owner)) {
            onError("The microphone is busy. Please wait a moment and try again.")
            return
        }
        Log.d("AuraVoice", "Command listener started")
        isHotwordMode = false
        lastOwner = owner
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMMAND_LISTENING)
        startListeningInternal(isHotword = false)
    }

    private fun startListeningInternal(isHotword: Boolean) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            AuraAudioCoordinator.release(if (isHotword) AuraAudioOwner.HOTWORD else lastOwner)
            onError("Speech recognition is unavailable on this device.")
            return
        }

        createRecognizerIfNeeded()
        val recognizer = speechRecognizer ?: run {
            AuraAudioCoordinator.release(if (isHotword) AuraAudioOwner.HOTWORD else lastOwner)
            onError("Voice input could not start. Please try again.")
            return
        }

        isListening = true
        hotwordDetectedLatch = false
        if (!isHotword) {
            onListeningStarted()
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

    fun stopListening() {
        if (!isListening) {
            return
        }
        Log.d("AuraVoice", "Voice input stopped")
        speechRecognizer?.stopListening()
        releaseCurrentOwner()
    }

    fun cancelCurrentRecognition() {
        if (!isListening) return
        Log.d("AuraVoice", "Voice input cancelled")
        val ownerToRelease = if (isHotwordMode) AuraAudioOwner.HOTWORD else lastOwner
        speechRecognizer?.cancel()
        isListening = false
        isHotwordMode = false
        hotwordDetectedLatch = false
        ignoreNextRecognizerError = true
        AuraAudioCoordinator.release(ownerToRelease)
    }

    fun release() {
        Log.d("AuraVoice", "Voice input released")
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        isListening = false
        isHotwordMode = false
        hotwordDetectedLatch = false
        AuraAudioCoordinator.forceRelease()
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.DISABLED)
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun releaseCurrentOwner() {
        AuraAudioCoordinator.release(if (isHotwordMode) AuraAudioOwner.HOTWORD else lastOwner)
    }

    private fun rearmHotwordIfEnabled(delayMs: Long = 500L) {
        if (!isHotwordEnabled()) {
            Log.d("AuraVoice", "Hotword disabled - not rearming")
            return
        }
        mainHandler.postDelayed({
            if (isHotwordEnabled()) startHotwordListening()
        }, delayMs)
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
                        if (ignoreNextRecognizerError) {
                            ignoreNextRecognizerError = false
                            AuraAudioCoordinator.forceRelease()
                            return
                        }
                        AuraAudioCoordinator.release(if (wasHotword) AuraAudioOwner.HOTWORD else lastOwner)

                        if (!wasHotword) {
                            onListeningFinished()
                            onError(errorMessage(error))
                        } else {
                            // Restart hotword listening on timeout/error with a small cooldown
                            AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                            rearmHotwordIfEnabled()
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val wasHotword = isHotwordMode
                        isListening = false
                        isHotwordMode = false
                        AuraAudioCoordinator.release(if (wasHotword) AuraAudioOwner.HOTWORD else lastOwner)

                        if (!wasHotword) onListeningFinished()

                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val transcript = matches.firstOrNull()?.trim().orEmpty()

                        if (wasHotword) {
                            if (isAuraHotword(transcript)) {
                                Log.d("AuraVoice", "Hotword detected in results")
                                AuraAudioCoordinator.setHotwordState(AuraHotwordState.HOTWORD_DETECTED)
                                emitHotwordDetected()
                            } else {
                                rearmHotwordIfEnabled()
                            }
                        } else {
                            if (transcript.isBlank()) {
                                onError("I did not hear a command. Please try again.")
                                return
                            }
                            AuraAudioCoordinator.setHotwordState(AuraHotwordState.PROCESSING)
                            onTranscriptReceived(transcript)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (isHotwordMode && !hotwordDetectedLatch) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                            val transcript = matches.firstOrNull()?.trim().orEmpty()
                            if (isAuraHotword(transcript)) {
                                Log.d("AuraVoice", "Hotword detected in partials")
                                AuraAudioCoordinator.setHotwordState(AuraHotwordState.HOTWORD_DETECTED)
                                hotwordDetectedLatch = true
                                isListening = false
                                isHotwordMode = false
                                AuraAudioCoordinator.release(AuraAudioOwner.HOTWORD)
                                ignoreNextRecognizerError = true
                                speechRecognizer?.cancel() // Stop immediately to start command session
                                emitHotwordDetected()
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

    private fun emitHotwordDetected() {
        if (!isHotwordEnabled()) {
            Log.d("AuraVoice", "Ignoring hotword because setting is disabled")
            return
        }
        onHotwordDetected()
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
