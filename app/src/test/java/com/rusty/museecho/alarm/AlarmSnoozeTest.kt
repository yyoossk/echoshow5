package com.rusty.museecho.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 76: the snooze interval rules and the slot separation. */
class AlarmSnoozeTest {

    @Test
    fun snapKeepsLegalValues() {
        assertEquals(5, AlarmSnooze.snap(5))
        assertEquals(10, AlarmSnooze.snap(10))
        assertEquals(30, AlarmSnooze.snap(30))
        assertEquals(60, AlarmSnooze.snap(60))
        assertEquals(10, AlarmSnooze.DEFAULT_MINUTES)
    }

    @Test
    fun snapRoundsToNearestFive() {
        assertEquals(5, AlarmSnooze.snap(7))
        assertEquals(10, AlarmSnooze.snap(8))
        assertEquals(10, AlarmSnooze.snap(12))
        assertEquals(15, AlarmSnooze.snap(13))
    }

    @Test
    fun snapClampsIntoRange() {
        assertEquals(5, AlarmSnooze.snap(0))
        assertEquals(5, AlarmSnooze.snap(-20))
        assertEquals(60, AlarmSnooze.snap(61))
        assertEquals(60, AlarmSnooze.snap(600))
    }

    @Test
    fun everySnappedValueIsAStep() {
        for (m in -10..200) {
            val s = AlarmSnooze.snap(m)
            assertTrue(s in 5..60 && s % 5 == 0)
        }
    }

    @Test
    fun atMsAddsTheSnappedInterval() {
        val now = 1_700_000_000_000L
        assertEquals(now + 10 * 60_000L, AlarmSnooze.atMs(now, 10))
        assertEquals(now + 15 * 60_000L, AlarmSnooze.atMs(now, 13))
        assertEquals(now + 5 * 60_000L, AlarmSnooze.atMs(now, 1))
    }

    @Test
    fun snoozeSlotIsSeparateFromTheWeeklySlot() {
        // The weekly chain keeps its long-standing request code, and
        // the snooze lives on its own code + action, so neither
        // booking can cancel or overwrite the other.
        assertEquals(4213, AlarmScheduler.WEEKLY_REQUEST_CODE)
        assertNotEquals(AlarmScheduler.WEEKLY_REQUEST_CODE, AlarmScheduler.SNOOZE_REQUEST_CODE)
        assertNotEquals(AlarmScheduler.ACTION_WEEKLY, AlarmScheduler.ACTION_SNOOZE)
    }
}
