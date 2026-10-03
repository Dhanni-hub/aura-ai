package com.auraai.app.tools.voice

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class VoiceInputTool(
    context: Context,
    private val onListeningStarted: () -> Unit,
    private val onListeningFinished: () -> Unit,
    private val onTranscriptReceived: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onHotwordDetected: () -> Unit = {},
    private val onHotwordIdle: (String) -> Unit = {},
    private val onAudioLevelChanged: (Float) -> Unit = {},
    private val onAudioActivityChanged: (Boolean) -> Unit = {},
    private val isHotwordEnabled: () -> Boolean = { true }
) {
    private val tag = "AuraSpeech"
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class RecognitionSession(
        val id: Long,
        val owner: AuraAudioOwner,
        val isHotword: Boolean,
        val recognizer: SpeechRecognizer,
        var cancelled: Boolean = false,
        var completed: Boolean = false
    )

    private var currentSession: RecognitionSession? = null
    private var hotwordDetectedLatch = false
    private var lastOwner = AuraAudioOwner.NONE
    private val nextSessionId = AtomicLong(1L)

    @Synchronized
    fun startHotwordListening() {
        logEvent("HOTWORD_START_REQUEST", null, "startHotwordListening")
        if (!isHotwordEnabled()) {
            logEvent("HOTWORD_DISABLED", null, "not enabled")
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.DISABLED)
            return
        }
        val state = AuraAudioCoordinator.currentHotwordState()
        if (state != AuraHotwordState.IDLE) {
            logEvent("HOTWORD_REARM_SKIPPED_STATE", currentSession, "state=$state")
            return
        }
        if (currentSession != null) {
            logEvent("HOTWORD_START_SKIPPED_ALREADY_ACTIVE", currentSession, "active session")
            return
        }
        if (AuraAudioCoordinator.currentOwner() == AuraAudioOwner.HOTWORD) {
            logEvent("HOTWORD_START_SKIPPED_ALREADY_ACTIVE", null, "owner hotword")
            return
        }
        if (!AuraAudioCoordinator.acquire(AuraAudioOwner.HOTWORD)) {
            logEvent("HOTWORD_REARM_REJECTED", null, "audio owner busy")
            return
        }

        logEvent("HOTWORD_REARMED", null, "starting")
        lastOwner = AuraAudioOwner.HOTWORD
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.HOTWORD_LISTENING)
        startListeningInternal(isHotword = true)
    }

    @Synchronized
    fun startListening(owner: AuraAudioOwner = AuraAudioOwner.TAP_TO_TALK) {
        val active = currentSession
        if (active != null && !active.isHotword) {
            logEvent("COMMAND_START_REJECTED", active, "command already active")
            return
        }
        if (active != null && active.isHotword) {
            logEvent("COMMAND_START_REJECTED", active, "hotword still active")
            return
        }
        if (!AuraAudioCoordinator.acquire(owner)) {
            logEvent("COMMAND_START_REJECTED", null, "audio owner busy current=${AuraAudioCoordinator.currentOwner()}")
            onError("The microphone is busy. Please wait a moment and try again.")
            return
        }
        logEvent("COMMAND_LISTENER_START_REQUESTED", null, "owner=$owner")
        lastOwner = owner
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMMAND_LISTENING)
        startListeningInternal(isHotword = false)
    }

    private fun startListeningInternal(isHotword: Boolean) {
        logSpeechServices()
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            AuraAudioCoordinator.release(if (isHotword) AuraAudioOwner.HOTWORD else lastOwner)
            onError("Speech recognition is unavailable on this device.")
            return
        }

        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        } catch (exception: Exception) {
            Log.d(tag, "RECOGNITION_CREATE_FAILED owner=${if (isHotword) AuraAudioOwner.HOTWORD else lastOwner} exception=${exception.javaClass.simpleName}")
            AuraAudioCoordinator.release(if (isHotword) AuraAudioOwner.HOTWORD else lastOwner)
            onError("Voice input could not start. Please try again.")
            return
        }

        val session = RecognitionSession(
            id = nextSessionId.getAndIncrement(),
            owner = if (isHotword) AuraAudioOwner.HOTWORD else lastOwner,
            isHotword = isHotword,
            recognizer = recognizer
        )
        currentSession = session
        hotwordDetectedLatch = false
        logEvent("SESSION_CREATED", session, "recognizer=${System.identityHashCode(recognizer)}")
        if (!isHotword) {
            onListeningStarted()
        }
        recognizer.setRecognitionListener(createRecognitionListener(session.id))
        logEvent("RECOGNITION_LISTENER_ATTACHED", session, "recognizer=${System.identityHashCode(recognizer)}")

        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true) // Always use partial for responsive hotword
            if (!isHotword) putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a command for Aura")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            logEvent(
                if (isHotword) "HOTWORD_RECOGNIZER_STARTED" else "COMMAND_RECOGNIZER_STARTED",
                session,
                "recognizer=${System.identityHashCode(recognizer)}"
            )
            recognizer.startListening(recognizerIntent)
        } catch (exception: Exception) {
            Log.d(tag, "RECOGNITION_START_EXCEPTION session=${session.id} owner=${session.owner} exception=${exception.javaClass.simpleName}")
            completeSession(session.id, destroy = true, reason = "startListening exception")
            onError("I can't access the microphone right now.")
        }
    }

    fun stopListening() {
        val session = currentSession ?: return
        logEvent("RECOGNITION_STOP_REQUESTED", session, "manual stop")
        session.cancelled = true
        hotwordDetectedLatch = false
        try {
            session.recognizer.cancel()
        } catch (exception: Exception) {
            Log.d(tag, "RECOGNITION_STOP_EXCEPTION session=${session.id} owner=${session.owner} exception=${exception.javaClass.simpleName}")
        } finally {
            completeSession(session.id, destroy = true, reason = "stop")
            AuraAudioCoordinator.setHotwordState(
                if (isHotwordEnabled()) AuraHotwordState.IDLE else AuraHotwordState.DISABLED
            )
            if (!session.isHotword) onListeningFinished()
        }
    }

    fun cancelCurrentRecognition() {
        val session = currentSession ?: return
        logEvent(
            if (session.isHotword) "HOTWORD_RECOGNIZER_CANCEL_REQUESTED" else "COMMAND_RECOGNIZER_CANCEL_REQUESTED",
            session,
            "cancelCurrentRecognition"
        )
        session.cancelled = true
        hotwordDetectedLatch = false
        try {
            session.recognizer.cancel()
        } catch (_: Exception) {
        } finally {
            completeSession(session.id, destroy = true, reason = "cancel")
        }
    }

    fun release() {
        Log.d(tag, "VOICE_INPUT_RELEASED timestamp=${System.currentTimeMillis()}")
        currentSession?.let { session ->
            session.cancelled = true
            try {
                session.recognizer.cancel()
            } catch (_: Exception) {
            }
            completeSession(session.id, destroy = true, reason = "release")
        }
        hotwordDetectedLatch = false
        AuraAudioCoordinator.forceRelease()
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.DISABLED)
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun createRecognitionListener(sessionId: Long): RecognitionListener {
        return object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        val session = sessionOrIgnore(sessionId, "onReadyForSpeech") ?: return
                        logEvent(if (session.isHotword) "HOTWORD_ON_READY" else "COMMAND_ON_READY", session, null)
                    }

                    override fun onBeginningOfSpeech() {
                        val session = sessionOrIgnore(sessionId, "onBeginningOfSpeech") ?: return
                        onAudioActivityChanged(true)
                        logEvent(if (session.isHotword) "HOTWORD_ON_BEGINNING_OF_SPEECH" else "COMMAND_ON_BEGINNING_OF_SPEECH", session, null)
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        if (sessionOrIgnore(sessionId, "onRmsChanged") != null) onAudioLevelChanged(rmsdB)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        val session = sessionOrIgnore(sessionId, "onEndOfSpeech") ?: return
                        onAudioActivityChanged(false)
                        onAudioLevelChanged(-2f)
                        logEvent(if (session.isHotword) "HOTWORD_ON_END_OF_SPEECH" else "COMMAND_ON_END_OF_SPEECH", session, null)
                    }

                    override fun onError(error: Int) {
                        val session = sessionOrIgnore(sessionId, "onError") ?: return
                        val wasHotword = session.isHotword
                        val wasCancelled = session.cancelled
                        val errorName = speechErrorName(error)
                        Log.d(
                            tag,
                            "AURA_SPEECH_ERROR timestamp=${System.currentTimeMillis()} errorCode=$error errorName=$errorName sessionId=${session.id} owner=${session.owner} state=${AuraAudioCoordinator.currentHotwordState()} recognizer=${System.identityHashCode(session.recognizer)} cancelled=$wasCancelled"
                        )
                        completeSession(sessionId, destroy = true, reason = "error $error")

                        if (wasCancelled) {
                            return
                        }

                        if (!wasHotword) {
                            onListeningFinished()
                            onError(errorMessage(error))
                        } else {
                            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                                AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                                onHotwordIdle(speechErrorName(error))
                            } else {
                                AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val session = sessionOrIgnore(sessionId, "onResults") ?: return
                        val wasHotword = session.isHotword
                        logEvent(if (wasHotword) "HOTWORD_ON_RESULTS" else "COMMAND_ON_RESULTS", session, null)
                        completeSession(sessionId, destroy = true, reason = "results")

                        if (!wasHotword) onListeningFinished()

                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val transcript = matches.firstOrNull()?.trim().orEmpty()

                        if (wasHotword) {
                            if (isAuraHotword(transcript)) {
                                logEvent("HOTWORD_DETECTED", session, "source=results")
                                AuraAudioCoordinator.setHotwordState(AuraHotwordState.HOTWORD_DETECTED)
                                emitHotwordDetected()
                            } else {
                                AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                                onHotwordIdle("no-hotword-result")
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
                        val session = sessionOrIgnore(sessionId, "onPartialResults") ?: return
                        if (session.isHotword && !hotwordDetectedLatch) {
                            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                            val transcript = matches.firstOrNull()?.trim().orEmpty()
                            if (isAuraHotword(transcript)) {
                                logEvent("HOTWORD_DETECTED", session, "source=partials")
                                AuraAudioCoordinator.setHotwordState(AuraHotwordState.HOTWORD_DETECTED)
                                hotwordDetectedLatch = true
                                session.cancelled = true
                                logEvent("HOTWORD_RECOGNIZER_CANCEL_REQUESTED", session, "hotword partial")
                                try {
                                    session.recognizer.cancel()
                                } catch (_: Exception) {
                                }
                                completeSession(sessionId, destroy = true, reason = "hotword partial")
                                emitHotwordDetected()
                            }
                        }
                    }

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) = Unit
                }
    }

    private fun sessionOrIgnore(sessionId: Long, callback: String): RecognitionSession? {
        val session = currentSession
        if (session == null || session.id != sessionId || session.completed) {
            Log.d(tag, "STALE_CALLBACK timestamp=${System.currentTimeMillis()} callback=$callback sessionId=$sessionId owner=${AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()}")
            return null
        }
        return session
    }

    private fun completeSession(sessionId: Long, destroy: Boolean, reason: String): RecognitionSession? {
        val session = currentSession ?: return null
        if (session.id != sessionId || session.completed) {
            Log.d(tag, "STALE_CALLBACK timestamp=${System.currentTimeMillis()} callback=complete sessionId=$sessionId owner=${AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()}")
            return null
        }
        session.completed = true
        currentSession = null
        onAudioActivityChanged(false)
        onAudioLevelChanged(-2f)
        if (destroy) {
            try {
                session.recognizer.setRecognitionListener(null)
                session.recognizer.destroy()
                logEvent(
                    if (session.isHotword) "HOTWORD_RECOGNIZER_DESTROYED" else "COMMAND_RECOGNIZER_DESTROYED",
                    session,
                    reason
                )
            } catch (exception: Exception) {
                Log.d(tag, "RECOGNITION_DESTROY_FAILED timestamp=${System.currentTimeMillis()} sessionId=${session.id} owner=${session.owner} exception=${exception.javaClass.simpleName}")
            }
        }
        AuraAudioCoordinator.release(session.owner)
        logEvent("SESSION_COMPLETED", session, reason)
        return session
    }

    private fun emitHotwordDetected() {
        if (!isHotwordEnabled()) {
            Log.d(tag, "HOTWORD_IGNORED timestamp=${System.currentTimeMillis()} reason=disabled")
            return
        }
        Log.d(tag, "HOTWORD_DISARMED timestamp=${System.currentTimeMillis()} owner=${AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()}")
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

    private fun speechErrorName(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO"
            SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS"
            SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT"
            SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY"
            SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT"
            10 -> "ERROR_TOO_MANY_REQUESTS"
            else -> "ERROR_UNKNOWN"
        }
    }

    private fun logEvent(event: String, session: RecognitionSession?, reason: String?) {
        Log.d(
            tag,
            "$event timestamp=${System.currentTimeMillis()} sessionId=${session?.id ?: "none"} owner=${session?.owner ?: AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()} recognizer=${session?.recognizer?.let { System.identityHashCode(it) } ?: "none"} reason=${reason ?: "none"}"
        )
    }

    private fun logSpeechServices() {
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        val defaultRecognizer = Settings.Secure.getString(appContext.contentResolver, "voice_recognition_service")
            ?: Settings.Secure.getString(appContext.contentResolver, "recognition_service")
            ?: "unknown"
        val services = appContext.packageManager
            .queryIntentServices(Intent(RecognitionServiceIntent), PackageManager.MATCH_DEFAULT_ONLY)
            .joinToString(limit = 5) { info ->
                "${info.serviceInfo.packageName}/${info.serviceInfo.name}"
            }
            .ifBlank { "none" }
        Log.d(
            tag,
            "RECOGNITION_SERVICE_STATUS timestamp=${System.currentTimeMillis()} available=$available default=$defaultRecognizer services=$services api=${android.os.Build.VERSION.SDK_INT}"
        )
    }

    private companion object {
        const val RecognitionServiceIntent = "android.speech.RecognitionService"
    }
}
