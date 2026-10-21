package com.auraai.app.tools.voice

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLeaseRegistryTest {
    @Test
    fun rejectsCompetingOwnersAndDoesNotReleaseAnotherSessionsLease() {
        val registry = AuraAudioLeaseRegistry()
        val first = registry.acquire(AuraAudioOwner.HOTWORD)
        assertNotNull(first)
        assertNull(registry.acquire(AuraAudioOwner.TAP_TO_TALK))
        assertEquals(AuraAudioOwner.HOTWORD, registry.currentOwner())

        val staleLease = AuraAudioLease(AuraAudioOwner.HOTWORD, first!!.id + 100)
        assertFalse(registry.release(staleLease))
        assertEquals(AuraAudioOwner.HOTWORD, registry.currentOwner())
        assertTrue(registry.release(first))
        assertEquals(AuraAudioOwner.NONE, registry.currentOwner())
    }

    @Test
    fun concurrentAcquisitionAllowsOnlyOneActiveMicrophoneOwner() {
        val registry = AuraAudioLeaseRegistry()
        val ready = CountDownLatch(8)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(8)
        try {
            val results = (0 until 8).map { index ->
                executor.submit<AuraAudioLease?> {
                    ready.countDown()
                    start.await()
                    registry.acquire(if (index % 2 == 0) AuraAudioOwner.COMMAND else AuraAudioOwner.TAP_TO_TALK)
                }
            }
            assertTrue(ready.await(2, TimeUnit.SECONDS))
            start.countDown()
            val leases = results.map { it.get(2, TimeUnit.SECONDS) }.filterNotNull()
            assertEquals(1, leases.size)
            assertEquals(leases.single().owner, registry.currentOwner())
        } finally {
            executor.shutdownNow()
        }
    }
}
