package com.rusty.museecho.alarm

import java.time.LocalDateTime

/** One weekday's alarm slot: whether it rings, and at what time of day. */
data class AlarmDay(val enabled: Boolean, val hour: Int, val minute: Int)

/**
 * The weekly alarm schedule: one slot per weekday, index 0 = Monday
 * through 6 = Sunday. Pure, so the next-occurrence computation is
 * unit-tested.
 */
class AlarmSchedule(val days: List<AlarmDay>) {
    init {
        require(days.size == 7) { "a weekly schedule has exactly 7 days" }
    }

    /**
     * The next time any enabled day fires, strictly after [now], or
     * null when nothing is enabled. A slot whose time today has
     * already passed fires on its next enabled weekday — up to a
     * full week later when it is the only one enabled.
     */
    fun nextOccurrence(now: LocalDateTime): LocalDateTime? {
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            // DayOfWeek.value: MONDAY = 1 .. SUNDAY = 7 → index 0..6.
            val day = days[date.dayOfWeek.value - 1]
            if (!day.enabled) continue
            val at = date.atTime(day.hour, day.minute)
            if (at.isAfter(now)) return at
        }
        return null
    }

    companion object {
        /** Nothing set: every day off, 07:00 as the editable starting time. */
        fun default(): AlarmSchedule = AlarmSchedule(List(7) { AlarmDay(false, 7, 0) })
    }
}
