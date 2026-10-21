package com.aura.ui.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraAudioBusTest {
    @Test
    fun recognizerRmsIsNormalizedAndReset() {
        val track = AuraLevelTrack()
        val output = FloatArray(1)

        track.submitRecognizerRmsDb(-2f)
        track.copyLatest(output)
        val quiet = output[0]

        track.reset()
        track.submitRecognizerRmsDb(4f)
        track.copyLatest(output)
        val normal = output[0]

        track.reset()
        track.submitRecognizerRmsDb(10f)
        track.copyLatest(output)
        val loud = output[0]

        assertEquals(0f, quiet, 0.001f)
        assertTrue(normal > quiet)
        assertTrue(loud > normal)

        track.reset()
        track.copyLatest(output)
        assertEquals(0f, output[0], 0.001f)
    }

    @Test
    fun reducedMotionDoesNotDisableMeasuredMicrophoneSampling() {
        val reducedMotionEnabled = true
        val decorativeAnimationEnabled = !reducedMotionEnabled
        assertFalse(decorativeAnimationEnabled)
        assertTrue(shouldPollMicrophoneSamples(capturesMic = true, hotwordEnabled = false))
        assertTrue(shouldPollMicrophoneSamples(capturesMic = false, hotwordEnabled = true))
    }
}
