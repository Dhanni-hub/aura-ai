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
            Log.d(TAG, "AUDIO_OWNER_CHANGED timestamp=${System.currentTimeMillis()} previousOwner=NONE newOwner=$requester reason=acquire")
            owner = requester
            return true
        }
        val now = System.currentTimeMillis()
        if (now - lastBusyLogAt > 2_000L) {
            Log.d(TAG, "AUDIO_OWNER_REJECTED timestamp=$now currentOwner=$owner requester=$requester reason=busy")
            lastBusyLogAt = now
        }
        return false
    }

    @Synchronized
    fun release(requester: AuraAudioOwner) {
        if (owner == requester) {
            Log.d(TAG, "AUDIO_OWNER_CHANGED timestamp=${System.currentTimeMillis()} previousOwner=$requester newOwner=NONE reason=release")
            owner = AuraAudioOwner.NONE
        } else if (requester != AuraAudioOwner.NONE) {
            Log.d(TAG, "AUDIO_OWNER_RELEASE_IGNORED timestamp=${System.currentTimeMillis()} currentOwner=$owner requester=$requester reason=owner-mismatch")
        }
    }

    @Synchronized
    fun forceRelease() {
        if (owner != AuraAudioOwner.NONE) {
            Log.d(TAG, "AUDIO_OWNER_CHANGED timestamp=${System.currentTimeMillis()} previousOwner=$owner newOwner=NONE reason=forceRelease")
        }
        owner = AuraAudioOwner.NONE
    }

    @Synchronized
    fun currentOwner(): AuraAudioOwner = owner

    @Synchronized
    fun setHotwordState(state: AuraHotwordState) {
        if (hotwordState != state) {
            Log.d("AuraHotword", "AUDIO_STATE_CHANGED timestamp=${System.currentTimeMillis()} previousState=$hotwordState newState=$state owner=$owner")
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
