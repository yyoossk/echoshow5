package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The :stt idle exit, including round-9 item 24's adaptive bound. */
class SttIdleExitTest {
    private val min = 60_000L

    @Test
    fun noHistoryKeepsTheFixedBound() {
        assertEquals(SttIdleExit.IDLE_EXIT_MS, SttIdleExit.adaptiveIdleMs(emptyList()))
    }

    @Test
    fun smallMedianGapKeepsTheProcessNearTheMax() {
        // Notes a minute apart: the next one is probably close.
        assertEquals(19 * min, SttIdleExit.adaptiveIdleMs(listOf(1 * min, 2 * min, 1 * min)))
        // A zero median gap saturates at the max.
        assertEquals(SttIdleExit.MAX_IDLE_MS, SttIdleExit.adaptiveIdleMs(listOf(0L, 0L, 0L)))
    }

    @Test
    fun hugeMedianGapDropsToTheMin() {
        assertEquals(SttIdleExit.MIN_IDLE_MS, SttIdleExit.adaptiveIdleMs(listOf(60 * min, 90 * min, 120 * min)))
    }

    @Test
    fun medianIsUsedNotTheMean() {
        // One overnight gap among minute-apart uses: the median
        // stays 1 min (the mean would be ~4 h and clamp to the min).
        assertEquals(19 * min, SttIdleExit.adaptiveIdleMs(listOf(1 * min, 1 * min, 1 * min, 1 * min, 20 * 60 * min)))
    }

    @Test
    fun shouldExitHonoursTheGivenIdleMs() {
        val last = 1_000_000L
        assertFalse(SttIdleExit.shouldExit(last, last + 5 * min, recognizerResident = false, streamsOpen = false, idleMs = 10 * min))
        assertTrue(SttIdleExit.shouldExit(last, last + 10 * min, recognizerResident = false, streamsOpen = false, idleMs = 10 * min))
        // The guards still win over any idle bound.
        assertFalse(SttIdleExit.shouldExit(last, last + 60 * min, recognizerResident = true, streamsOpen = false, idleMs = 3 * min))
        assertFalse(SttIdleExit.shouldExit(last, last + 60 * min, recognizerResident = false, streamsOpen = true, idleMs = 3 * min))
        assertFalse(SttIdleExit.shouldExit(0L, last + 60 * min, recognizerResident = false, streamsOpen = false, idleMs = 3 * min))
    }

    @Test
    fun defaultIdleMsIsTheHistoricalBound() {
        val last = 1_000_000L
        assertFalse(SttIdleExit.shouldExit(last, last + SttIdleExit.IDLE_EXIT_MS - 1, recognizerResident = false, streamsOpen = false))
        assertTrue(SttIdleExit.shouldExit(last, last + SttIdleExit.IDLE_EXIT_MS, recognizerResident = false, streamsOpen = false))
    }
}
