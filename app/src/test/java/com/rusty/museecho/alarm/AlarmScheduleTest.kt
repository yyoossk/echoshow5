package com.rusty.museecho.alarm

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The weekly alarm's next-occurrence computation. 2026-01-05 is a
 * Monday, so the week below runs Mon 2026-01-05 .. Sun 2026-01-11.
 * Round 87: each weekday holds a LIST of alarms; the single-alarm
 * scenarios are the old suite re-expressed, plus multi-alarm ones.
 */
class AlarmScheduleTest {

    private fun on(hour: Int, minute: Int, id: Int = 1) = AlarmEntry(id, true, hour, minute)
    private fun off(hour: Int, minute: Int, id: Int = 1) = AlarmEntry(id, false, hour, minute)
    private fun day(vararg entries: AlarmEntry) = AlarmDay(entries.toList())

    private fun schedule(vararg days: Pair<Int, AlarmDay>): AlarmSchedule {
        val list = MutableList(7) { AlarmDay() }
        days.forEach { (i, d) -> list[i] = d }
        return AlarmSchedule(list)
    }

    @Test
    fun sameDayLaterTimeFiresToday() {
        val s = schedule(0 to day(on(7, 0))) // Monday 07:00
        val now = LocalDateTime.of(2026, 1, 5, 6, 0) // Monday 06:00
        assertEquals(LocalDateTime.of(2026, 1, 5, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun sameDayEarlierTimeWrapsAFullWeek() {
        val s = schedule(0 to day(on(7, 0))) // Monday 07:00 only
        val now = LocalDateTime.of(2026, 1, 5, 8, 0) // Monday 08:00 — today's slot has passed
        assertEquals(LocalDateTime.of(2026, 1, 12, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun exactlyAtTheMinuteIsAlreadyPast() {
        val s = schedule(0 to day(on(7, 0)))
        val now = LocalDateTime.of(2026, 1, 5, 7, 0) // exactly the slot: strictly-after means next week
        assertEquals(LocalDateTime.of(2026, 1, 12, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun multipleEnabledDaysPickTheEarliest() {
        val s = schedule(
            0 to day(on(7, 0)), // Monday
            2 to day(on(7, 0)), // Wednesday
            4 to day(on(9, 30)), // Friday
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
        val s = schedule(0 to day(on(6, 45))) // Monday 06:45 only
        val now = LocalDateTime.of(2026, 1, 11, 22, 0) // Sunday 22:00
        assertEquals(LocalDateTime.of(2026, 1, 12, 6, 45), s.nextOccurrence(now))
    }

    @Test
    fun disabledDaysAreSkipped() {
        val s = schedule(4 to day(on(9, 30))) // Friday only
        val now = LocalDateTime.of(2026, 1, 7, 12, 0) // Wednesday 12:00
        assertEquals(LocalDateTime.of(2026, 1, 9, 9, 30), s.nextOccurrence(now))
    }

    @Test
    fun laterTodayOnAnotherDayDoesNotBeatEarlierEnabledDay() {
        val s = schedule(
            1 to day(on(23, 0)), // Tuesday 23:00
            3 to day(on(5, 0)), // Thursday 05:00
        )
        val now = LocalDateTime.of(2026, 1, 5, 12, 0) // Monday 12:00
        assertEquals(LocalDateTime.of(2026, 1, 6, 23, 0), s.nextOccurrence(now))
    }

    // ---- Round 87: several alarms on one day ----

    @Test
    fun multipleAlarmsSameDayAllConsideredEarliestWins() {
        // Monday holds 09:00 (added first) and 07:00; both count.
        val s = schedule(0 to day(on(9, 0, id = 1), on(7, 0, id = 2)))
        val now = LocalDateTime.of(2026, 1, 5, 6, 0) // Monday 06:00
        assertEquals(LocalDateTime.of(2026, 1, 5, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun multipleAlarmsSameDayLaterOneStillFiresToday() {
        val s = schedule(0 to day(on(7, 0, id = 1), on(9, 0, id = 2)))
        val now = LocalDateTime.of(2026, 1, 5, 8, 0) // Monday 08:00 — 07:00 has passed
        assertEquals(LocalDateTime.of(2026, 1, 5, 9, 0), s.nextOccurrence(now))
    }

    @Test
    fun multipleAlarmsSameDayAllPassedWrapsToEarliestNextWeek() {
        val s = schedule(0 to day(on(7, 0, id = 1), on(9, 0, id = 2)))
        val now = LocalDateTime.of(2026, 1, 5, 10, 0) // Monday 10:00 — both passed
        assertEquals(LocalDateTime.of(2026, 1, 12, 7, 0), s.nextOccurrence(now))
    }

    @Test
    fun nearestAcrossDaysWinsWithMultipleAlarms() {
        val s = schedule(
            0 to day(on(23, 0, id = 1), on(23, 30, id = 2)), // Monday late pair
            1 to day(on(5, 0)), // Tuesday 05:00
        )
        // Monday noon: Monday's own 23:00 is nearer than Tuesday 05:00.
        assertEquals(
            LocalDateTime.of(2026, 1, 5, 23, 0),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 12, 0)),
        )
        // Monday 23:15: the 23:30 alarm is next, still today.
        assertEquals(
            LocalDateTime.of(2026, 1, 5, 23, 30),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 23, 15)),
        )
        // Monday 23:45: both of Monday's passed — Tuesday 05:00 wins.
        assertEquals(
            LocalDateTime.of(2026, 1, 6, 5, 0),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 23, 45)),
        )
    }

    @Test
    fun disabledAlarmsInAListAreSkipped() {
        // Monday: 07:00 OFF and 09:00 ON — the off one never fires.
        val s = schedule(0 to day(off(7, 0, id = 1), on(9, 0, id = 2)))
        val now = LocalDateTime.of(2026, 1, 5, 6, 0)
        assertEquals(LocalDateTime.of(2026, 1, 5, 9, 0), s.nextOccurrence(now))
    }

    @Test
    fun dayWithOnlyDisabledAlarmsNeverFires() {
        val s = schedule(0 to day(off(7, 0, id = 1), off(8, 0, id = 2)))
        assertNull(s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 6, 0)))
    }

    @Test
    fun emptyDaysAndMixedDaysScanTheWholeWeek() {
        // Only Sunday has alarms; from Monday the scan must reach it.
        val s = schedule(6 to day(on(6, 15, id = 1), on(22, 0, id = 2)))
        val now = LocalDateTime.of(2026, 1, 5, 12, 0) // Monday 12:00
        assertEquals(LocalDateTime.of(2026, 1, 11, 6, 15), s.nextOccurrence(now))
    }

    // ---- Round 90: a time set's members are ordinary alarms ----

    private fun inSet(hour: Int, minute: Int, id: Int, setId: Int, enabled: Boolean = true) =
        AlarmEntry(id, enabled, hour, minute, setId)

    @Test
    fun everySetMemberIsASchedulingCandidate() {
        // Monday holds one set: 8:00 / 8:10 / 8:20, all on.
        val s = schedule(
            0 to day(inSet(8, 0, id = 1, setId = 1), inSet(8, 10, id = 2, setId = 1), inSet(8, 20, id = 3, setId = 1)),
        )
        // Before the set: the earliest member wins.
        assertEquals(
            LocalDateTime.of(2026, 1, 5, 8, 0),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 7, 55)),
        )
        // Between members: the NEXT member fires, not next week's first.
        assertEquals(
            LocalDateTime.of(2026, 1, 5, 8, 10),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 8, 5)),
        )
        assertEquals(
            LocalDateTime.of(2026, 1, 5, 8, 20),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 8, 15)),
        )
        // After the last member: the set wraps to next week's earliest.
        assertEquals(
            LocalDateTime.of(2026, 1, 12, 8, 0),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 8, 25)),
        )
    }

    @Test
    fun disabledSetMembersAreSkippedLikeAnyAlarm() {
        // 8:00 off, 8:10 on, 8:20 off: only 8:10 can fire.
        val s = schedule(
            0 to day(
                inSet(8, 0, id = 1, setId = 1, enabled = false),
                inSet(8, 10, id = 2, setId = 1),
                inSet(8, 20, id = 3, setId = 1, enabled = false),
            ),
        )
        assertEquals(
            LocalDateTime.of(2026, 1, 5, 8, 10),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 7, 0)),
        )
    }

    @Test
    fun setMemberCompetesWithOtherDaysByTimeAlone() {
        // Monday has a standalone 9:00; Tuesday's set starts 8:00.
        val s = schedule(
            0 to day(on(9, 0)),
            1 to day(inSet(8, 0, id = 1, setId = 1), inSet(8, 30, id = 2, setId = 1)),
        )
        // Monday 09:30: Monday's own slot has passed, so Tuesday's
        // set representative is the next firing.
        assertEquals(
            LocalDateTime.of(2026, 1, 6, 8, 0),
            s.nextOccurrence(LocalDateTime.of(2026, 1, 5, 9, 30)),
        )
    }
}
