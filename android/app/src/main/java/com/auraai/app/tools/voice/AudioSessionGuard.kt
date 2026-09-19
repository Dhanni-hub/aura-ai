package com.auraai.app.tools.voice

import android.util.Log

enum class AuraAudioOwner {
    NONE,
    HOTWORD,
    COMMAND,
    TAP_TO_TALK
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
    STOPPING
}

object AuraAudioCoordinator {
    private const val TAG = "AuraAudio"
    private var owner: AuraAudioOwner = AuraAudioOwner.NONE
    private var hotwordState: AuraHotwordState = AuraHotwordState.DISABLED
    private var lastBusyLogAt = 0L

    @Synchronized
    fun acquire(requester: AuraAudioOwner): Boolean {
        if (owner == AuraAudioOwner.NONE) {
            Log.d(TAG, "audio owner changed: NONE -> $requester")
            owner = requester
            return true
        }
        if (owner == requester) return true
        val now = System.currentTimeMillis()
        if (now - lastBusyLogAt > 2_000L) {
            Log.d(TAG, "microphone acquisition rejected: owner=$owner requester=$requester")
            lastBusyLogAt = now
        }
        return false
    }

    @Synchronized
    fun release(requester: AuraAudioOwner) {
        if (owner == requester) {
            Log.d(TAG, "audio owner changed: $requester -> NONE")
            owner = AuraAudioOwner.NONE
        }
    }

    @Synchronized
    fun forceRelease() {
        if (owner != AuraAudioOwner.NONE) {
            Log.d(TAG, "audio owner changed: $owner -> NONE")
        }
        owner = AuraAudioOwner.NONE
    }

    @Synchronized
    fun currentOwner(): AuraAudioOwner = owner

    @Synchronized
    fun setHotwordState(state: AuraHotwordState) {
        if (hotwordState != state) {
            Log.d("AuraHotword", "hotword state: $hotwordState -> $state")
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
