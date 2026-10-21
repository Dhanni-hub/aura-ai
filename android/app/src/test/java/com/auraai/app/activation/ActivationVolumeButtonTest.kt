package com.auraai.app.activation

import org.junit.Assert.assertFalse
import org.junit.Test

class ActivationVolumeButtonTest {
    @Test
    fun volumeButtonsAreNotAdvertisedAsAuraActivationSources() {
        assertFalse(ActivationSource.values().any { it.name.contains("VOLUME") })
        assertFalse(ActivationManager.supportedSources().any { it.source.name.contains("VOLUME") })
    }
}
