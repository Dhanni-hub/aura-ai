package com.auraai.app.tools.voice

import android.util.Log

enum class AuraAudioOwner {
    NONE,
    HOTWORD,
    COMMAND,
    TAP_TO_TALK
}

internal data class AuraAudioLease(
    val owner: AuraAudioOwner,
    val id: Long,
)

internal class AuraAudioLeaseRegistry {
    private var activeLease: AuraAudioLease? = null
    private var nextLeaseId = 1L

    @Synchronized
    fun acquire(owner: AuraAudioOwner): AuraAudioLease? {
        if (owner == AuraAudioOwner.NONE || activeLease != null) return null
        return AuraAudioLease(owner, nextLeaseId++).also { activeLease = it }
    }

    @Synchronized
    fun release(lease: AuraAudioLease): Boolean {
        if (activeLease != lease) return false
        activeLease = null
        return true
    }

    @Synchronized
    fun owns(lease: AuraAudioLease): Boolean = activeLease == lease

    @Synchronized
    fun currentOwner(): AuraAudioOwner = activeLease?.owner ?: AuraAudioOwner.NONE
}

enum class AuraHotwordState {
    DISABLED,
    IDLE,
    HOTWORD_LISTENING,
    HOTWORD_DETECTED,
    SPEAKING_ACTIVATION,
    COMMAND_LISTENING,
    PROCESSING,
    SPEAKING_RESPONSE,
    ERROR_BACKOFF,
    UNAVAILABLE,
    STOPPING
    ,COMPANION_LISTENING,
    COMPANION_PAUSED
}

fun mayRearmHotword(owner: AuraAudioOwner, state: AuraHotwordState, companionModeActive: Boolean): Boolean =
    owner == AuraAudioOwner.NONE && state == AuraHotwordState.IDLE && !companionModeActive

internal fun audioOwnerConflictMessage(owner: AuraAudioOwner): String = when (owner) {
    AuraAudioOwner.HOTWORD -> "Aura is using the microphone for wake-word detection. Try again in a moment."
    AuraAudioOwner.COMMAND, AuraAudioOwner.TAP_TO_TALK ->
        "Aura is already listening. Wait for the current voice session to finish or stop it before trying again."
    AuraAudioOwner.NONE -> "Aura could not reserve the microphone. Please try again."
}

internal fun isHotwordListeningAllowed(enabled: Boolean, microphonePermissionGranted: Boolean): Boolean =
    enabled && microphonePermissionGranted

internal fun hotwordRetryDelayMs(failureCount: Int): Long? {
    if (failureCount !in 1..5) return null
    return minOf(1_000L * (1L shl (failureCount - 1)), 30_000L)
}

object AuraAudioCoordinator {
    private const val TAG = "AuraAudio"
    private val leaseRegistry = AuraAudioLeaseRegistry()
    private var hotwordState: AuraHotwordState = AuraHotwordState.DISABLED
    private var lastBusyLogAt = 0L
    private val legacyLeases = mutableMapOf<AuraAudioOwner, AuraAudioLease>()

    @Synchronized
    internal fun acquireLease(requester: AuraAudioOwner): AuraAudioLease? {
        val lease = leaseRegistry.acquire(requester)
        if (lease != null) {
            Log.d(TAG, "AUDIO_OWNER_CHANGED timestamp=${System.currentTimeMillis()} previousOwner=NONE newOwner=$requester lease=${lease.id} reason=acquire")
            return lease
        }
        val now = System.currentTimeMillis()
        if (now - lastBusyLogAt > 2_000L) {
            Log.d(TAG, "AUDIO_OWNER_REJECTED timestamp=$now currentOwner=${leaseRegistry.currentOwner()} requester=$requester reason=busy")
            lastBusyLogAt = now
        }
        return null
    }

    @Synchronized
    internal fun release(lease: AuraAudioLease, stateAfterRelease: AuraHotwordState? = null): Boolean {
        if (!leaseRegistry.release(lease)) {
            Log.d(TAG, "AUDIO_OWNER_RELEASE_IGNORED timestamp=${System.currentTimeMillis()} currentOwner=${leaseRegistry.currentOwner()} requester=${lease.owner} lease=${lease.id} reason=lease-mismatch")
            return false
        }
        Log.d(TAG, "AUDIO_OWNER_CHANGED timestamp=${System.currentTimeMillis()} previousOwner=${lease.owner} newOwner=NONE lease=${lease.id} reason=release")
        if (stateAfterRelease != null) setHotwordState(stateAfterRelease)
        return true
    }

    @Synchronized
    fun setHotwordStateIfUnowned(state: AuraHotwordState): Boolean {
        if (leaseRegistry.currentOwner() != AuraAudioOwner.NONE) return false
        setHotwordState(state)
        return true
    }

    @Synchronized
    fun acquire(requester: AuraAudioOwner): Boolean {
        if (legacyLeases.containsKey(requester)) return false
        return acquireLease(requester)?.let { lease ->
            legacyLeases[requester] = lease
            true
        } ?: false
    }

    @Synchronized
    fun release(requester: AuraAudioOwner) {
        legacyLeases.remove(requester)?.let(::release)
    }

    @Synchronized
    fun currentOwner(): AuraAudioOwner = leaseRegistry.currentOwner()

    @Synchronized
    internal fun owns(lease: AuraAudioLease): Boolean = leaseRegistry.owns(lease)

    @Synchronized
    fun canRearmHotword(companionModeActive: Boolean = false): Boolean =
        mayRearmHotword(leaseRegistry.currentOwner(), hotwordState, companionModeActive)

    @Synchronized
    fun setHotwordState(state: AuraHotwordState) {
        if (hotwordState != state) {
            Log.d("AuraHotword", "AUDIO_STATE_CHANGED timestamp=${System.currentTimeMillis()} previousState=$hotwordState newState=$state owner=${leaseRegistry.currentOwner()}")
            hotwordState = state
        }
    }

    @Synchronized
    fun currentHotwordState(): AuraHotwordState = hotwordState
}

object AudioSessionGuard {
    fun acquire(requester: String): Boolean {
        val owner = when (requester) {
            "hotword" -> AuraAudioOwner.HOTWORD
            "voice-command" -> AuraAudioOwner.COMMAND
            "tap-to-talk" -> AuraAudioOwner.TAP_TO_TALK
            else -> AuraAudioOwner.COMMAND
        }
        return AuraAudioCoordinator.acquire(owner)
    }

    fun release(requester: String) {
        val owner = when (requester) {
            "hotword" -> AuraAudioOwner.HOTWORD
            "voice-command" -> AuraAudioOwner.COMMAND
            "tap-to-talk" -> AuraAudioOwner.TAP_TO_TALK
            else -> AuraAudioOwner.COMMAND
        }
        AuraAudioCoordinator.release(owner)
    }

    fun currentOwner(): String? = AuraAudioCoordinator.currentOwner().takeUnless { it == AuraAudioOwner.NONE }?.name
}
