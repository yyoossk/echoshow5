package com.rusty.museecho.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The alarm editor's registered-time set: seeding from the week,
 * add/dedupe, delete, and the persisted form's round trip. Times
 * are minutes of day.
 */
class AlarmPresetsTest {

    private fun schedule(vararg times: Pair<Int, Int>): AlarmSchedule {
        // One (disabled) alarm per day at the given time, round 87 model.
        val days = MutableList(7) { AlarmDay(listOf(AlarmEntry(1, false, 7, 0))) }
        times.forEachIndexed { i, (h, m) -> days[i] = AlarmDay(listOf(AlarmEntry(1, false, h, m))) }
        return AlarmSchedule(days)
    }

    @Test
    fun seedFromWeekIsDistinctAndSorted() {
        // 7:00 on five days, 6:30 and 21:15 once each.
        val s = schedule(7 to 0, 6 to 30, 7 to 0, 21 to 15, 7 to 0, 7 to 0, 7 to 0)
        assertEquals(listOf(390, 420, 1275), AlarmPresets.seedFrom(s))
    }

    @Test
    fun seedFromDefaultWeekIsEmpty() {
        // A fresh week (round 87) holds no alarms, so there is
        // nothing to seed. (A migrated week holds one alarm per
        // day and seeds from those, as the test above shows.)
        assertEquals(emptyList<Int>(), AlarmPresets.seedFrom(AlarmSchedule.default()))
    }

    @Test
    fun seedFromDayWithSeveralAlarmsIncludesEveryTime() {
        val days = MutableList(7) { AlarmDay() }
        days[0] = AlarmDay(
            listOf(
                AlarmEntry(1, true, 7, 0),
                AlarmEntry(2, false, 7, 0), // same time again: deduped
                AlarmEntry(3, true, 21, 15),
            ),
        )
        days[3] = AlarmDay(listOf(AlarmEntry(1, true, 6, 30)))
        assertEquals(listOf(390, 420, 1275), AlarmPresets.seedFrom(AlarmSchedule(days)))
    }

    @Test
    fun addAppendsAndSorts() {
        assertEquals(listOf(390, 420, 480), AlarmPresets.add(listOf(420, 480), 6, 30))
    }

    @Test
    fun addExistingTimeIsANoOp() {
        assertEquals(listOf(390, 420), AlarmPresets.add(listOf(390, 420), 7, 0))
    }

    @Test
    fun addCoercesOutOfRangeTimes() {
        assertEquals(listOf(420, 1439), AlarmPresets.add(listOf(420), 25, 90))
    }

    @Test
    fun removeDeletesTheTime() {
        assertEquals(listOf(390), AlarmPresets.remove(listOf(390, 420), 7, 0))
    }

    @Test
    fun removeMissingTimeIsANoOp() {
        assertEquals(listOf(390, 420), AlarmPresets.remove(listOf(390, 420), 8, 0))
    }

    @Test
    fun removeLastPresetLeavesEmpty() {
        assertEquals(emptyList<Int>(), AlarmPresets.remove(listOf(420), 7, 0))
    }

    @Test
    fun decodeNeverWrittenIsNull() {
        assertNull(AlarmPresets.decode(null))
    }

    @Test
    fun decodeWrittenEmptyIsEmptyList() {
        // The key exists (the user deleted every preset): no re-seed.
        assertEquals(emptyList<Int>(), AlarmPresets.decode(""))
    }

    @Test
    fun encodeDecodeRoundTrips() {
        val times = listOf(390, 420, 1275)
        assertEquals("390,420,1275", AlarmPresets.encode(times))
        assertEquals(times, AlarmPresets.decode(AlarmPresets.encode(times)))
    }

    @Test
    fun decodeDropsJunkAndNormalises() {
        assertEquals(listOf(390, 420), AlarmPresets.decode("420, x ,390,420,9999,-5"))
    }
}
