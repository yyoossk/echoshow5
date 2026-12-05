package com.rusty.museecho.alarm

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The weekly alarm's next-occurrence computation. 2026-01-05 is a
 * Monday, so the week below runs Mon 2026-01-05 .. Sun 2026-01-11.
 */
class AlarmScheduleTest {

    private fun schedule(vararg enabled: Pair<Int, AlarmDay>): AlarmSchedule {
        val days = MutableList(7) { AlarmDay(false, 7, 0) }
        enabled.forEach { (i, d) -> days[i] = d }
        return AlarmSchedule(days)
    }

    @Test
    fun sameDayLaterTimeFiresToday() {
        val s = schedule(0 to AlarmDay(true, 7, 0)) // Monday 07:00
        val now = LocalDateTime.of(2026, 1, 5, 6, 0) // Monday 06:00
        assertEquals(LocalDateTime.of(2026, 1, 5, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun sameDayEarlierTimeWrapsAFullWeek() {
        val s = schedule(0 to AlarmDay(true, 7, 0)) // Monday 07:00 only
        val now = LocalDateTime.of(2026, 1, 5, 8, 0) // Monday 08:00 — today's slot has passed
        assertEquals(LocalDateTime.of(2026, 1, 12, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun exactlyAtTheMinuteIsAlreadyPast() {
        val s = schedule(0 to AlarmDay(true, 7, 0))
        val now = LocalDateTime.of(2026, 1, 5, 7, 0) // exactly the slot: strictly-after means next week
        assertEquals(LocalDateTime.of(2026, 1, 12, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun multipleEnabledDaysPickTheEarliest() {
        val s = schedule(
            0 to AlarmDay(true, 7, 0), // Monday
            2 to AlarmDay(true, 7, 0), // Wednesday
            4 to AlarmDay(true, 9, 30), // Friday
        )
        val now = LocalDateTime.of(2026, 1, 5, 8, 0) // Monday 08:00
        assertEquals(LocalDateTime.of(2026, 1, 7, 7, 0), s.nextOccurrence(now)) // Wednesday
    }

    @Test
    fun noneEnabledNeverFires() {
        val s = AlarmSchedule.default()
        assertNull(s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 6, 0)))
    }

    @Test
    fun weekWrapFromSundayToMonday() {
        val s = schedule(0 to AlarmDay(true, 6, 45)) // Monday 06:45 only
        val now = LocalDateTime.of(2026, 1, 11, 22, 0) // Sunday 22:00
        assertEquals(LocalDateTime.of(2026, 1, 12, 6, 45), s.nextOccurrence(now))
    }

    @Test
    fun disabledDaysAreSkipped() {
        val s = schedule(4 to AlarmDay(true, 9, 30)) // Friday only
        val now = LocalDateTime.of(2026, 1, 7, 12, 0) // Wednesday 12:00
        assertEquals(LocalDateTime.of(2026, 1, 9, 9, 30), s.nextOccurrence(now))
    }

    @Test
    fun laterTodayOnAnotherDayDoesNotBeatEarlierEnabledDay() {
        val s = schedule(
            1 to AlarmDay(true, 23, 0), // Tuesday 23:00
            3 to AlarmDay(true, 5, 0), // Thursday 05:00
        )
        val now = LocalDateTime.of(2026, 1, 5, 12, 0) // Monday 12:00
        assertEquals(LocalDateTime.of(2026, 1, 6, 23, 0), s.nextOccurrence(now))
    }
}
