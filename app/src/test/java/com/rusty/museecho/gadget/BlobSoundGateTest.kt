package com.rusty.museecho.gadget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The blob's own little sounds (its reaction chirps and the soft UI
 * ticks played through GadgetService.playBlobSound) belong to the
 * muse-echo screen: they may play only while that screen is in front,
 * never while the dashboard is showing. Functional sounds (cues,
 * ringing, spoken replies) never pass through this gate.
 */
class BlobSoundGateTest {

    @Test
    fun audibleWhileTheMuseScreenIsInFront() {
        assertTrue(BlobSoundGate.mayPlay(museForeground = true))
    }

    @Test
    fun silentWhileAnythingElseIsInFront() {
        assertFalse(BlobSoundGate.mayPlay(museForeground = false))
    }
}
