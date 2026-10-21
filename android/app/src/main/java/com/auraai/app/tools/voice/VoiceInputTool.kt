package com.auraai.app.tools.voice

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.auraai.app.tools.AuraResponseCopy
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
    private val onHotwordStatusChanged: () -> Unit = {},
    private val onAudioLevelChanged: (Float) -> Unit = {},
    private val onAudioActivityChanged: (Boolean) -> Unit = {},
    private val onPartialTranscriptReceived: (String) -> Unit = {},
    private val isHotwordEnabled: () -> Boolean = { true }
) {
    private val tag = "AuraSpeech"
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class RecognitionSession(
        val id: Long,
        val lease: AuraAudioLease,
        val isHotword: Boolean,
        val recognizer: SpeechRecognizer,
        var cancelled: Boolean = false,
        var completed: Boolean = false
    ) {
        val owner: AuraAudioOwner get() = lease.owner
    }

    private var currentSession: RecognitionSession? = null
    private var hotwordDetectedLatch = false
    private var lastOwner = AuraAudioOwner.NONE
    private var hotwordTransientErrorCount = 0
    private var hotwordRetryRunnable: Runnable? = null
    private var lastRmsDiagnosticAt = 0L
    private val nextSessionId = AtomicLong(1L)

    @Synchronized
    fun startHotwordListening() {
        logEvent("HOTWORD_START_REQUEST", null, "startHotwordListening")
        if (!isHotwordEnabled()) {
            logEvent("HOTWORD_DISABLED", null, "not enabled")
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.DISABLED)
            return
        }
        if (appContext.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.UNAVAILABLE)
            logEvent("HOTWORD_PERMISSION_REQUIRED", null, null)
            onHotwordStatusChanged()
            return
        }
        val state = AuraAudioCoordinator.currentHotwordState()
        val currentOwner = AuraAudioCoordinator.currentOwner()
        if (!AuraAudioCoordinator.canRearmHotword()) {
            logEvent("HOTWORD_REARM_SKIPPED_STATE", currentSession, "owner=$currentOwner state=$state")
            return
        }
        if (state != AuraHotwordState.IDLE) {
            logEvent("HOTWORD_REARM_SKIPPED_STATE", currentSession, "state=$state")
            return
        }
        if (currentSession != null) {
            logEvent("HOTWORD_START_SKIPPED_ALREADY_ACTIVE", currentSession, "owner=$currentOwner state=$state")
            return
        }
        if (currentOwner != AuraAudioOwner.NONE) {
            logEvent("HOTWORD_START_SKIPPED_OWNER_BUSY", null, "owner=$currentOwner state=$state")
            return
        }
        val lease = AuraAudioCoordinator.acquireLease(AuraAudioOwner.HOTWORD)
        if (lease == null) {
            logEvent("HOTWORD_REARM_REJECTED", null, "audio owner busy currentOwner=$currentOwner")
            return
        }

        logEvent("HOTWORD_REARMED", null, "starting")
        lastOwner = AuraAudioOwner.HOTWORD
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.HOTWORD_LISTENING)
        startListeningInternal(lease, isHotword = true)
    }

    @Synchronized
    fun startListening(owner: AuraAudioOwner = AuraAudioOwner.TAP_TO_TALK) {
        val active = currentSession
        val currentOwner = AuraAudioCoordinator.currentOwner()
        if (active != null) {
            logEvent("COMMAND_START_REJECTED", active, "session already active currentOwner=$currentOwner")
            return
        }
        if (currentOwner != AuraAudioOwner.NONE) {
            logEvent("COMMAND_START_REJECTED", null, "audio owner busy current=$currentOwner requested=$owner")
            onError(audioOwnerConflictMessage(currentOwner))
            return
        }
        if (appContext.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
            onError(AuraResponseCopy.PERMISSION_REQUIRED)
            onHotwordIdle("command-permission-denied")
            return
        }
        val lease = AuraAudioCoordinator.acquireLease(owner)
        if (lease == null) {
            val actualOwner = AuraAudioCoordinator.currentOwner()
            logEvent("COMMAND_START_REJECTED", null, "audio owner busy current=$actualOwner")
            onError(audioOwnerConflictMessage(actualOwner))
            return
        }
        logEvent("COMMAND_LISTENER_START_REQUESTED", null, "owner=$owner")
        lastOwner = owner
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMMAND_LISTENING)
        startListeningInternal(lease, isHotword = false)
    }

    private fun startListeningInternal(lease: AuraAudioLease, isHotword: Boolean) {
        val activeSession = currentSession
        if (activeSession != null) {
            logEvent("RECOGNITION_START_BLOCKED", activeSession, "owner=${activeSession.owner} isHotword=${activeSession.isHotword}")
            AuraAudioCoordinator.release(lease)
            return
        }

        logSpeechServices()
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            AuraAudioCoordinator.release(
                lease,
                if (isHotword) AuraHotwordState.UNAVAILABLE else AuraHotwordState.IDLE,
            )
            if (isHotword) {
                logEvent("HOTWORD_RECOGNITION_UNAVAILABLE", null, null)
                onHotwordStatusChanged()
            }
            else {
                onError("Speech recognition is unavailable on this device.")
                onHotwordIdle("recognition-unavailable")
            }
            return
        }

        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        } catch (exception: Exception) {
            Log.d(tag, "RECOGNITION_CREATE_FAILED owner=${if (isHotword) AuraAudioOwner.HOTWORD else lastOwner} exception=${exception.javaClass.simpleName}")
            AuraAudioCoordinator.release(
                lease,
                if (isHotword && exception is SecurityException) AuraHotwordState.UNAVAILABLE
                else if (isHotword) AuraHotwordState.ERROR_BACKOFF
                else AuraHotwordState.IDLE,
            )
            if (isHotword && exception is SecurityException) {
                logEvent("HOTWORD_PERMISSION_ERROR", null, exception.javaClass.simpleName)
                onHotwordStatusChanged()
            } else if (isHotword) scheduleHotwordRetry("recognizer-create-failed")
            else {
                onError(
                    if (exception is SecurityException) AuraResponseCopy.PERMISSION_REQUIRED
                    else "Aura couldn't initialize speech recognition. Please try again.",
                )
                onHotwordIdle("recognizer-create-failed")
            }
            return
        }

        val session = RecognitionSession(
            id = nextSessionId.getAndIncrement(),
            lease = lease,
            isHotword = isHotword,
            recognizer = recognizer
        )
        currentSession = session
        hotwordDetectedLatch = false
        logEvent("SESSION_CREATED", session, "recognizer=${System.identityHashCode(recognizer)}")
        try {
            if (!isHotword) onListeningStarted()
            recognizer.setRecognitionListener(createRecognitionListener(session.id))
            logEvent("RECOGNITION_LISTENER_ATTACHED", session, "recognizer=${System.identityHashCode(recognizer)}")

            val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            Log.d(tag, "AUDIO_CAPTURE_PROVIDER=android.speech.SpeechRecognizer waveformSource=recognizer-rms rawPcmAvailable=false sessionId=${session.id}")
            logEvent(
                if (isHotword) "HOTWORD_RECOGNIZER_STARTED" else "COMMAND_RECOGNIZER_STARTED",
                session,
                "recognizer=${System.identityHashCode(recognizer)}"
            )
            recognizer.startListening(recognizerIntent)
        } catch (exception: Exception) {
            Log.d(tag, "RECOGNITION_START_EXCEPTION session=${session.id} owner=${session.owner} exception=${exception.javaClass.simpleName}")
            completeSession(
                session.id,
                destroy = true,
                reason = "startListening exception",
                stateAfterRelease = when {
                    isHotword && exception is SecurityException -> AuraHotwordState.UNAVAILABLE
                    isHotword -> AuraHotwordState.ERROR_BACKOFF
                    else -> AuraHotwordState.IDLE
                },
            )
            if (isHotword && exception is SecurityException) {
                logEvent("HOTWORD_PERMISSION_ERROR", null, exception.javaClass.simpleName)
                onHotwordStatusChanged()
            } else if (isHotword) scheduleHotwordRetry("recognizer-start-failed")
            else {
                onError(
                    if (exception is SecurityException) AuraResponseCopy.PERMISSION_REQUIRED
                    else "Aura couldn't start microphone speech recognition. Please try again.",
                )
                AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                onHotwordIdle("recognizer-start-failed")
            }
        }
    }

    @Synchronized
    fun stopListening() {
        val session = currentSession ?: return
        logEvent("RECOGNITION_STOP_REQUESTED", session, "manual stop")
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.STOPPING)
        session.cancelled = true
        hotwordDetectedLatch = false
        try {
            session.recognizer.cancel()
        } catch (exception: Exception) {
            Log.d(tag, "RECOGNITION_STOP_EXCEPTION session=${session.id} owner=${session.owner} exception=${exception.javaClass.simpleName}")
        } finally {
            completeSession(
                session.id,
                destroy = true,
                reason = "stop",
                stateAfterRelease = if (session.isHotword) AuraHotwordState.STOPPING else AuraHotwordState.IDLE,
            )
            if (!session.isHotword) {
                onListeningFinished()
                onHotwordIdle("command-stopped")
            }
        }
    }

    @Synchronized
    fun stopHotwordListening() {
        hotwordRetryRunnable?.let(mainHandler::removeCallbacks)
        hotwordRetryRunnable = null
        currentSession?.takeIf { it.isHotword }?.let { session ->
            session.cancelled = true
            try {
                session.recognizer.cancel()
            } catch (exception: Exception) {
                Log.d(tag, "HOTWORD_STOP_EXCEPTION session=${session.id} exception=${exception.javaClass.simpleName}")
            } finally {
                completeSession(session.id, destroy = true, reason = "hotword disabled")
            }
        }
        hotwordDetectedLatch = false
        AuraAudioCoordinator.setHotwordStateIfUnowned(AuraHotwordState.DISABLED)
    }

    @Synchronized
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

    @Synchronized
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
        hotwordTransientErrorCount = 0
        hotwordRetryRunnable?.let(mainHandler::removeCallbacks)
        hotwordRetryRunnable = null
        AuraAudioCoordinator.setHotwordStateIfUnowned(
            if (isHotwordEnabled()) AuraHotwordState.IDLE else AuraHotwordState.DISABLED
        )
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun createRecognitionListener(sessionId: Long): RecognitionListener {
        return object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        val session = sessionOrIgnore(sessionId, "onReadyForSpeech") ?: return
                        logEvent(if (session.isHotword) "HOTWORD_ON_READY" else "COMMAND_ON_READY", session, null)
                        if (session.isHotword) onHotwordStatusChanged()
                    }

                    override fun onBeginningOfSpeech() {
                        val session = sessionOrIgnore(sessionId, "onBeginningOfSpeech") ?: return
                        onAudioActivityChanged(true)
                        logEvent(if (session.isHotword) "HOTWORD_ON_BEGINNING_OF_SPEECH" else "COMMAND_ON_BEGINNING_OF_SPEECH", session, null)
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        if (sessionOrIgnore(sessionId, "onRmsChanged") != null && rmsdB.isFinite()) {
                            onAudioLevelChanged(rmsdB)
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastRmsDiagnosticAt >= RMS_DIAGNOSTIC_INTERVAL_MS) {
                                lastRmsDiagnosticAt = now
                                Log.d(tag, "AUDIO_RMS_SAMPLE sessionId=$sessionId rmsDb=${"%.1f".format(Locale.US, rmsdB)}")
                            }
                        }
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
                        val releaseState = when {
                            wasHotword && error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                AuraHotwordState.UNAVAILABLE
                            wasHotword -> AuraHotwordState.ERROR_BACKOFF
                            else -> AuraHotwordState.IDLE
                        }
                        completeSession(
                            sessionId,
                            destroy = true,
                            reason = "error $error",
                            stateAfterRelease = releaseState,
                        )

                        if (wasCancelled) {
                            return
                        }

                        if (!wasHotword) {
                            onListeningFinished()
                            onError(errorMessage(error))
                            onHotwordIdle("command-error-${speechErrorName(error)}")
                        } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            logEvent("HOTWORD_TERMINAL_PERMISSION_ERROR", session, errorName)
                            onHotwordStatusChanged()
                            onHotwordIdle("permission-error")
                        } else {
                            scheduleHotwordRetry(errorName)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val session = sessionOrIgnore(sessionId, "onResults") ?: return
                        val wasHotword = session.isHotword
                        logEvent(if (wasHotword) "HOTWORD_ON_RESULTS" else "COMMAND_ON_RESULTS", session, null)
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val transcript = matches.firstOrNull()?.trim().orEmpty()
                        val hotwordMatch = wasHotword && isAuraHotword(transcript)
                        val commandMatch = !wasHotword && transcript.isNotBlank()
                        completeSession(
                            sessionId,
                            destroy = true,
                            reason = "results",
                            stateAfterRelease = when {
                                hotwordMatch -> AuraHotwordState.HOTWORD_DETECTED
                                commandMatch -> AuraHotwordState.PROCESSING
                                else -> AuraHotwordState.IDLE
                            },
                        )

                        if (wasHotword) {
                            if (hotwordMatch) {
                                hotwordTransientErrorCount = 0
                                logEvent("HOTWORD_DETECTED", session, "source=results")
                                emitHotwordDetected()
                            } else {
                                scheduleHotwordRetry("no-hotword-result")
                            }
                        } else {
                            onListeningFinished()
                            if (transcript.isBlank()) {
                                onError(AuraResponseCopy.NO_SPEECH)
                                onHotwordIdle("command-empty-result")
                                return
                            }
                            onTranscriptReceived(transcript)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val session = sessionOrIgnore(sessionId, "onPartialResults") ?: return
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val transcript = matches.firstOrNull()?.trim().orEmpty()
                        if (session.isHotword) {
                            if (!hotwordDetectedLatch && isAuraHotword(transcript)) {
                                    logEvent("HOTWORD_DETECTED", session, "source=partials")
                                    hotwordTransientErrorCount = 0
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
                        } else if (transcript.isNotBlank()) {
                            onPartialTranscriptReceived(transcript)
                        }
                    }

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) = Unit
                }
    }

    @Synchronized
    private fun sessionOrIgnore(sessionId: Long, callback: String): RecognitionSession? {
        val session = currentSession
        if (session == null || session.id != sessionId || session.completed) {
            Log.d(tag, "STALE_CALLBACK timestamp=${System.currentTimeMillis()} callback=$callback sessionId=$sessionId owner=${AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()}")
            return null
        }
        return session
    }

    @Synchronized
    private fun completeSession(
        sessionId: Long,
        destroy: Boolean,
        reason: String,
        stateAfterRelease: AuraHotwordState? = null,
    ): RecognitionSession? {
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
        AuraAudioCoordinator.release(session.lease, stateAfterRelease)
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

    @Synchronized
    private fun scheduleHotwordRetry(reason: String) {
        hotwordTransientErrorCount += 1
        val delayMs = hotwordRetryDelayMs(hotwordTransientErrorCount)
        if (delayMs == null) {
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.UNAVAILABLE)
            logEvent("HOTWORD_RECOVERY_EXHAUSTED", null, "reason=$reason attempts=$hotwordTransientErrorCount")
            onHotwordStatusChanged()
            onHotwordIdle("recovery-exhausted")
            return
        }
        hotwordRetryRunnable?.let(mainHandler::removeCallbacks)
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
        onHotwordStatusChanged()
        logEvent("HOTWORD_RETRY_SCHEDULED", currentSession, "reason=$reason attempt=$hotwordTransientErrorCount delayMs=$delayMs")
        hotwordRetryRunnable = Runnable {
            val state = AuraAudioCoordinator.currentHotwordState()
            val owner = AuraAudioCoordinator.currentOwner()
            if (state == AuraHotwordState.ERROR_BACKOFF && owner == AuraAudioOwner.NONE && isHotwordEnabled()) {
                AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                hotwordRetryRunnable = null
                logEvent("HOTWORD_RETRY_READY", null, "reason=$reason")
                onHotwordStatusChanged()
                onHotwordIdle("retry-$reason")
            } else {
                logEvent("HOTWORD_RETRY_SKIPPED", null, "reason=$reason owner=$owner state=$state enabled=${isHotwordEnabled()}")
            }
        }.also { mainHandler.postDelayed(it, delayMs) }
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
        return speechErrorMessage(speechErrorName(error))
    }

    internal fun speechErrorMessage(errorName: String): String = when (errorName) {
        "ERROR_INSUFFICIENT_PERMISSIONS" -> AuraResponseCopy.PERMISSION_REQUIRED
        "ERROR_NO_MATCH" -> AuraResponseCopy.UNCLEAR_SPEECH
        "ERROR_SPEECH_TIMEOUT" -> AuraResponseCopy.NO_SPEECH
        "ERROR_RECOGNIZER_BUSY" ->
            "Android's speech recognizer is busy, possibly because another app is using audio. Close other voice-input sessions and try again."
        "ERROR_AUDIO" ->
            "Android could not initialize microphone capture. Check whether another app is using the microphone, then try again."
        else -> AuraResponseCopy.EXECUTION_FAILED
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
        const val RMS_DIAGNOSTIC_INTERVAL_MS = 5_000L
        const val RecognitionServiceIntent = "android.speech.RecognitionService"
    }
}
