package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-9, item 3: false-trigger backoff for the segment gate. */
class GateBackoffTest {
    private val t0 = 1_000_000L

    @Test
    fun oneNoSpeechWakeDoesNotTighten() {
        val b = GateBackoff()
        b.onNoSpeechWake(t0)
        assertEquals(0, b.sustainedBoost(t0))
    }

    @Test
    fun twoConsecutiveNoSpeechWakesTighten() {
        val b = GateBackoff()
        b.onNoSpeechWake(t0)
        b.onNoSpeechWake(t0 + 1_000)
        assertEquals(GateBackoff.BOOST, b.sustainedBoost(t0 + 1_000))
        assertEquals(GateBackoff.BOOST, b.sustainedBoost(t0 + 1_000 + GateBackoff.WINDOW_MS - 1))
    }

    @Test
    fun windowExpiryRelaxesAndResetsTheCount() {
        val b = GateBackoff()
        b.onNoSpeechWake(t0)
        b.onNoSpeechWake(t0)
        val after = t0 + GateBackoff.WINDOW_MS + 1
        assertEquals(0, b.sustainedBoost(after))
        // The streak was forgotten with the window: one more
        // no-speech wake alone does not re-tighten.
        b.onNoSpeechWake(after)
        assertEquals(0, b.sustainedBoost(after))
    }

    @Test
    fun furtherNoSpeechWakesExtendTheWindow() {
        val b = GateBackoff()
        b.onNoSpeechWake(t0)
        b.onNoSpeechWake(t0)
        val late = t0 + GateBackoff.WINDOW_MS - 1_000
        b.onNoSpeechWake(late)
        assertEquals(GateBackoff.BOOST, b.sustainedBoost(t0 + GateBackoff.WINDOW_MS + 1))
        assertEquals(0, b.sustainedBoost(late + GateBackoff.WINDOW_MS + 1))
    }

    @Test
    fun speechResetsImmediately() {
        val b = GateBackoff()
        b.onNoSpeechWake(t0)
        b.onNoSpeechWake(t0)
        assertEquals(GateBackoff.BOOST, b.sustainedBoost(t0))
        b.onSpeech()
        assertEquals(0, b.sustainedBoost(t0))
        b.onNoSpeechWake(t0)
        assertEquals(0, b.sustainedBoost(t0))
    }

    @Test
    fun boostedGateNeedsTheExtraSustainedFrames() {
        fun frame(tag: Byte) = ByteArray(4) { tag }
        val gate = SpeechSegmentGate()
        gate.sustainedBoost = GateBackoff.BOOST
        // Base requirement is 2 loud frames; boosted it is 4.
        assertTrue(gate.offer(500.0, 100.0, frame(1), 4).isEmpty())
        assertTrue(gate.offer(500.0, 100.0, frame(2), 4).isEmpty())
        assertFalse(gate.open)
        assertTrue(gate.offer(500.0, 100.0, frame(3), 4).isEmpty())
        val flushed = gate.offer(500.0, 100.0, frame(4), 4)
        assertTrue(gate.open)
        assertEquals(4, flushed.size)
    }

    @Test
    fun unboostedGateKeepsTheBaseRequirement() {
        fun frame(tag: Byte) = ByteArray(4) { tag }
        val gate = SpeechSegmentGate()
        assertEquals(0, gate.sustainedBoost)
        assertTrue(gate.offer(500.0, 100.0, frame(1), 4).isEmpty())
        assertTrue(gate.offer(500.0, 100.0, frame(2), 4).isNotEmpty())
        assertTrue(gate.open)
    }

    @Test
    fun boostIsCapped() {
        fun frame(tag: Byte) = ByteArray(4) { tag }
        val gate = SpeechSegmentGate()
        gate.sustainedBoost = 100
        repeat(SpeechSegmentGate.MAX_EFFECTIVE_FRAMES - 1) {
            assertTrue(gate.offer(500.0, 100.0, frame(1), 4).isEmpty())
        }
        assertTrue(gate.offer(500.0, 100.0, frame(1), 4).isNotEmpty())
        assertTrue(gate.open)
    }
}
