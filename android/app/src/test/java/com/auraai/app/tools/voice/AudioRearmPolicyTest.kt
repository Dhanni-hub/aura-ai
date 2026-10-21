package com.auraai.app.tools.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioRearmPolicyTest {
    @Test
    fun onlyIdleUnownedNonCompanionSessionMayRearmHotword() {
        assertTrue(mayRearmHotword(AuraAudioOwner.NONE, AuraHotwordState.IDLE, false))
        assertFalse(mayRearmHotword(AuraAudioOwner.HOTWORD, AuraHotwordState.IDLE, false))
        assertFalse(mayRearmHotword(AuraAudioOwner.COMMAND, AuraHotwordState.IDLE, false))
        assertFalse(mayRearmHotword(AuraAudioOwner.NONE, AuraHotwordState.STOPPING, false))
        assertFalse(mayRearmHotword(AuraAudioOwner.NONE, AuraHotwordState.SPEAKING_ACTIVATION, false))
        assertFalse(mayRearmHotword(AuraAudioOwner.NONE, AuraHotwordState.PROCESSING, false))
        assertFalse(mayRearmHotword(AuraAudioOwner.NONE, AuraHotwordState.SPEAKING_RESPONSE, false))
        assertFalse(mayRearmHotword(AuraAudioOwner.NONE, AuraHotwordState.IDLE, true))
    }
}