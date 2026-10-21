package com.auraai.app.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraPreferencesPolicyTest {
    @Test
    fun dedicatedHotwordSettingOverridesLegacyModeAndDefaultsOff() {
        assertFalse(resolveHotwordEnabled(false, false, VoiceActivationMode.HOTWORD))
        assertFalse(resolveHotwordEnabled(true, false, VoiceActivationMode.HOTWORD))
        assertTrue(resolveHotwordEnabled(true, true, VoiceActivationMode.TAP_TO_TALK))
    }

    @Test
    fun hotwordPreferenceRemainsIndependentFromTapToTalk() {
        val hotword = resolveHotwordEnabled(true, true, VoiceActivationMode.TAP_TO_TALK)
        assertTrue(hotword)
        assertFalse(resolveHotwordEnabled(true, false, VoiceActivationMode.HOTWORD))
    }
}
