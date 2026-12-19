package com.rusty.museecho.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 87: the alarm-list persistence form (encode/decode), the
 * migration from the pre-round-87 per-day keys, and the per-alarm
 * mutations the store performs (add / delete / toggle / retime).
 */
class AlarmWeekCodecTest {

    private fun on(id: Int, hour: Int, minute: Int) = AlarmEntry(id, true, hour, minute)
    private fun off(id: Int, hour: Int, minute: Int) = AlarmEntry(id, false, hour, minute)

    private fun week(vararg days: Pair<Int, AlarmDay>): AlarmSchedule {
        val list = MutableList(7) { AlarmDay() }
        days.forEach { (i, d) -> list[i] = d }
        return AlarmSchedule(list)
    }

    @Test
    fun encodeDecodeRoundTripsMultipleAlarmsAndEmptyDays() {
        val s = week(
            0 to AlarmDay(listOf(on(1, 7, 0), off(2, 8, 30), on(3, 21, 45))),
            3 to AlarmDay(listOf(off(1, 6, 15))),
        )
        val back = AlarmSchedule.decode(AlarmSchedule.encode(s))!!
        assertEquals(s.days, back.days)
    }

    @Test
    fun freshWeekEncodesAsEmptySegmentsAndDecodesBack() {
        val s = AlarmSchedule.default()
        assertEquals("||||||", AlarmSchedule.encode(s))
        assertEquals(s.days, AlarmSchedule.decode("||||||")!!.days)
    }

    @Test
    fun decodeOfNullIsNullSoTheCallerCanMigrate() {
        assertNull(AlarmSchedule.decode(null))
    }

    @Test
    fun decodeDropsJunkAndCoercesRanges() {
        // Day 0: one good entry, one junk entry, one out-of-range
        // entry (coerced). Day 1: junk segment. Rest: missing.
        val back = AlarmSchedule.decode("1,1,7,0;junk;2,0,25,99|xyz")!!
        assertEquals(listOf(on(1, 7, 0), off(2, 23, 59)), back.days[0].alarms)
        assertTrue(back.days[1].alarms.isEmpty())
        assertTrue(back.days[6].alarms.isEmpty())
    }

    @Test
    fun decodeSortsByTimeAndDropsDuplicateIds() {
        val back = AlarmSchedule.decode("2,1,9,0;1,1,7,0;2,1,10,0||||||")!!
        assertEquals(listOf(on(1, 7, 0), on(2, 9, 0)), back.days[0].alarms)
    }

    // ---- Migration from the legacy per-day slots ----

    @Test
    fun migrationTurnsEachLegacySlotIntoOneAlarmWithSameTimeAndState() {
        val legacy = List(7) { i ->
            when (i) {
                0 -> AlarmSchedule.LegacyDay(true, 7, 30)
                2 -> AlarmSchedule.LegacyDay(false, 6, 15)
                else -> AlarmSchedule.LegacyDay(false, 7, 0)
            }
        }
        val s = AlarmSchedule.fromLegacy(legacy)
        assertEquals(listOf(on(1, 7, 30)), s.days[0].alarms)
        assertEquals(listOf(off(1, 6, 15)), s.days[2].alarms)
        assertEquals(listOf(off(1, 7, 0)), s.days[5].alarms)
        // …and the migrated week survives the new persistence form.
        assertEquals(s.days, AlarmSchedule.decode(AlarmSchedule.encode(s))!!.days)
    }

    @Test
    fun migratedEnabledAlarmStillFires() {
        val legacy = List(7) { i ->
            AlarmSchedule.LegacyDay(i == 4, if (i == 4) 9 else 7, if (i == 4) 30 else 0)
        }
        val s = AlarmSchedule.fromLegacy(legacy)
        assertEquals(
            java.time.LocalDateTime.of(2026, 1, 9, 9, 30), // Friday
            s.nextOccurrence(java.time.LocalDateTime.of(2026, 1, 7, 12, 0)),
        )
    }

    // ---- Per-alarm mutations (what AlarmStore persists) ----

    @Test
    fun addedAlarmIsEnabledAndGetsAFreshId() {
        val d = AlarmDay(listOf(on(1, 7, 0), on(3, 9, 0)))
        val (day2, created) = d.added(8, 0)
        assertEquals(4, created.id)
        assertTrue(created.enabled)
        // Sorted by time: 7:00, 8:00 (new), 9:00.
        assertEquals(listOf(1, 4, 3), day2.alarms.map { it.id })
    }

    @Test
    fun deleteRemovesOnlyThatAlarm() {
        val d = AlarmDay(listOf(on(1, 7, 0), on(2, 8, 0), off(3, 9, 0)))
        val day2 = d.removed(2)
        assertEquals(listOf(on(1, 7, 0), off(3, 9, 0)), day2.alarms)
        // Deleting an absent id changes nothing.
        assertEquals(day2.alarms, day2.removed(99).alarms)
    }

    @Test
    fun toggleChangesOnlyThatAlarmsFlag() {
        val d = AlarmDay(listOf(on(1, 7, 0), on(2, 8, 0)))
        val day2 = d.withEnabled(2, false)
        assertEquals(listOf(on(1, 7, 0), off(2, 8, 0)), day2.alarms)
    }

    @Test
    fun retimeKeepsTheFlagAndResorts() {
        val d = AlarmDay(listOf(off(1, 7, 0), on(2, 8, 0)))
        val day2 = d.withTime(1, 9, 30)
        assertEquals(listOf(on(2, 8, 0), off(1, 9, 30)), day2.alarms)
    }

    // ---- Round 90: time sets ----

    private fun inSet(id: Int, on: Boolean, hour: Int, minute: Int, setId: Int) =
        AlarmEntry(id, on, hour, minute, setId)

    @Test
    fun encodeDecodeRoundTripsSets() {
        val s = week(
            0 to AlarmDay(
                listOf(
                    on(1, 6, 30),
                    inSet(2, true, 8, 0, 1), inSet(3, false, 8, 10, 1), inSet(4, true, 8, 20, 1),
                    inSet(5, true, 21, 0, 2),
                ),
            ),
        )
        val back = AlarmSchedule.decode(AlarmSchedule.encode(s))!!
        assertEquals(s.days, back.days)
    }

    @Test
    fun weekWithoutSetsEncodesExactlyAsRound87() {
        val s = week(0 to AlarmDay(listOf(on(1, 7, 0), off(2, 8, 30))))
        assertEquals("1,1,7,0;2,0,8,30||||||", AlarmSchedule.encode(s))
    }

    @Test
    fun decodeOfRound87FormHasNoSetMembership() {
        // Pre-round-90 data never carries the fifth field: every
        // alarm reads back as a standalone one, nothing is lost.
        val back = AlarmSchedule.decode("1,1,7,0;2,0,8,30|3,1,6,15|||||")!!
        assertEquals(listOf(on(1, 7, 0), off(2, 8, 30)), back.days[0].alarms)
        assertTrue(back.days.all { d -> d.sets().isEmpty() })
    }

    @Test
    fun decodeDropsMalformedSetFieldButKeepsTheAlarm() {
        val back = AlarmSchedule.decode("1,1,8,0,sx;2,1,8,10,s0;3,1,8,20,s2||||||")!!
        assertEquals(
            listOf(on(1, 8, 0), on(2, 8, 10), inSet(3, true, 8, 20, 2)),
            back.days[0].alarms,
        )
    }

    @Test
    fun migrationProducesNoSets() {
        val legacy = List(7) { AlarmSchedule.LegacyDay(it == 0, 7, 0) }
        val s = AlarmSchedule.fromLegacy(legacy)
        assertTrue(s.days.all { d -> d.alarms.all { it.setId == null } && d.sets().isEmpty() })
    }

    @Test
    fun newSetCreatesAFreshSetWithOneEnabledTime() {
        val d = AlarmDay(listOf(on(1, 6, 30), inSet(2, true, 9, 0, 1)))
        val (day2, setId, created) = d.newSet(8, 0)
        assertEquals(2, setId) // set 1 is taken on this day
        assertTrue(created.enabled)
        assertEquals(setId, created.setId)
        assertEquals(listOf(created), day2.setMembers(setId))
        assertEquals(2, day2.sets().size)
    }

    @Test
    fun addedToSetJoinsTheSameSetAndUnknownSetAddsNothing() {
        val d = AlarmDay(listOf(inSet(1, true, 8, 0, 1)))
        val (day2, created) = d.addedToSet(1, 8, 10)!!
        assertEquals(1, created.setId)
        assertEquals(listOf(8 * 60, 8 * 60 + 10), day2.setMembers(1).map { it.minutesOfDay })
        assertNull(d.addedToSet(99, 8, 10))
        assertEquals(1, d.alarms.size)
    }

    @Test
    fun deletingTheLastMemberDissolvesTheSet() {
        var d = AlarmDay(listOf(on(1, 6, 30), inSet(2, true, 8, 0, 1), inSet(3, true, 8, 10, 1)))
        d = d.removed(2)
        assertEquals(1, d.sets().size) // one member still holds the set
        d = d.removed(3)
        assertTrue(d.sets().isEmpty()) // the set is gone with its last time
        assertEquals(listOf(on(1, 6, 30)), d.alarms)
    }

    @Test
    fun representativeIsTheEarliestTimeAndSetsSortByIt() {
        val d = AlarmDay(
            listOf(
                inSet(1, true, 21, 0, 2),
                inSet(2, false, 8, 20, 1), inSet(3, true, 8, 0, 1),
                inSet(4, true, 21, 30, 2),
            ),
        )
        val sets = d.sets()
        assertEquals(listOf(1, 2), sets.map { it.setId }) // 8:00's set first
        assertEquals(8 * 60, sets[0].representative.minutesOfDay)
        assertEquals(2, sets[0].size)
        assertTrue(sets[0].anyOn)
        assertEquals(21 * 60, sets[1].representative.minutesOfDay)
    }

    @Test
    fun setWithEveryMemberOffReportsAnyOnFalse() {
        val d = AlarmDay(listOf(inSet(1, false, 8, 0, 1), inSet(2, false, 8, 10, 1)))
        assertEquals(false, d.sets().single().anyOn)
    }
}
