package com.auraai.app.tools.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotwordRecoveryPolicyTest {
    @Test
    fun retryBackoffIsBoundedAndStopsAfterFiveFailures() {
        assertEquals(1_000L, hotwordRetryDelayMs(1))
        assertEquals(2_000L, hotwordRetryDelayMs(2))
        assertEquals(16_000L, hotwordRetryDelayMs(5))
        assertNull(hotwordRetryDelayMs(6))
    }

    @Test
    fun permissionAndIndependentTapActivationAreNotGatedByLegacyMode() {
        assertTrue(isHotwordListeningAllowed(enabled = true, microphonePermissionGranted = true))
        assertFalse(isHotwordListeningAllowed(enabled = true, microphonePermissionGranted = false))
        assertFalse(isHotwordListeningAllowed(enabled = false, microphonePermissionGranted = true))
    }
}
