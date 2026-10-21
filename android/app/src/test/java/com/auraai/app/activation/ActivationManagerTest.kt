package com.auraai.app.activation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationManagerTest {
    @Test
    fun hotwordRemainsPreferredActivationSourceWhenAvailable() {
        val supported = ActivationManager.supportedSources()
        assertTrue(supported.any { it.source == ActivationSource.HOTWORD && it.available })
        assertEquals(ActivationSource.HOTWORD, ActivationManager.defaultPreferredSource())
    }
}
