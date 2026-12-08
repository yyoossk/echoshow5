package com.rusty.museecho.alarm

import java.time.LocalDateTime

/**
 * One alarm within a weekday (round 87: a weekday holds a LIST of
 * these). [id] is stable and unique within its day — it is how the
 * page and the store address one alarm among several.
 */
data class AlarmEntry(val id: Int, val enabled: Boolean, val hour: Int, val minute: Int) {
    val minutesOfDay: Int get() = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)

    fun coerced(): AlarmEntry = copy(
        id = id.coerceAtLeast(1),
        hour = hour.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59),
    )
}

/**
 * One weekday's alarms, kept sorted by time of day (then id) so
 * the stored order is the display order. The mutation helpers are
 * pure and return new values; [AlarmStore] persists the result.
 */
data class AlarmDay(val alarms: List<AlarmEntry> = emptyList()) {

    fun entry(id: Int): AlarmEntry? = alarms.firstOrNull { it.id == id }

    /** The id a newly added alarm on this day gets. */
    fun nextId(): Int = (alarms.maxOfOrNull { it.id } ?: 0) + 1

    /** This day plus a new ENABLED alarm; returns the day and the created entry. */
    fun added(hour: Int, minute: Int): Pair<AlarmDay, AlarmEntry> {
        val e = AlarmEntry(nextId(), true, hour, minute).coerced()
        return AlarmDay(normalized(alarms + e)) to e
    }

    /** This day without the alarm [id] (a no-op when absent). */
    fun removed(id: Int): AlarmDay = AlarmDay(alarms.filter { it.id != id })

    /** One alarm's on/off changed; every other alarm is untouched. */
    fun withEnabled(id: Int, enabled: Boolean): AlarmDay =
        AlarmDay(alarms.map { if (it.id == id) it.copy(enabled = enabled) else it })

    /** One alarm's time changed (its on/off is kept); the list re-sorts. */
    fun withTime(id: Int, hour: Int, minute: Int): AlarmDay =
        AlarmDay(
            normalized(
                alarms.map {
                    if (it.id == id) {
                        it.copy(
                            hour = hour.coerceIn(0, 23),
                            minute = minute.coerceIn(0, 59),
                        )
                    } else {
                        it
                    }
                },
            ),
        )

    companion object {
        /** In-range entries, duplicate ids dropped, sorted by time then id. */
        fun normalized(list: List<AlarmEntry>): List<AlarmEntry> =
            list.map { it.coerced() }
                .distinctBy { it.id }
                .sortedWith(compareBy({ it.minutesOfDay }, { it.id }))
    }
}

/**
 * The weekly alarm schedule: 7 weekdays (index 0 = Monday through
 * 6 = Sunday), each holding a list of alarms. Pure, so the
 * next-occurrence computation, the persistence form and the legacy
 * migration are unit-tested.
 */
class AlarmSchedule(val days: List<AlarmDay>) {
    init {
        require(days.size == 7) { "a weekly schedule has exactly 7 days" }
    }

    /**
     * The next time any enabled alarm on any day fires, strictly
     * after [now], or null when nothing is enabled anywhere. A day
     * can contribute several alarms; the earliest one still ahead
     * today wins, otherwise the search moves to the next day — up
     * to a full week later.
     */
    fun nextOccurrence(now: LocalDateTime): LocalDateTime? {
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            // DayOfWeek.value: MONDAY = 1 .. SUNDAY = 7 → index 0..6.
            val day = days[date.dayOfWeek.value - 1]
            var best: LocalDateTime? = null
            for (e in day.alarms) {
                if (!e.enabled) continue
                val at = date.atTime(e.hour, e.minute)
                if (at.isAfter(now) && (best == null || at.isBefore(best))) best = at
            }
            if (best != null) return best
        }
        return null
    }

    /** This schedule with one weekday replaced. */
    fun withDay(index: Int, day: AlarmDay): AlarmSchedule =
        AlarmSchedule(days.mapIndexed { i, d -> if (i == index) day else d })

    /** One pre-round-87 weekday slot (the old per-day keys). */
    data class LegacyDay(val enabled: Boolean, val hour: Int, val minute: Int)

    companion object {
        /** Nothing set: every day has no alarms at all. */
        fun default(): AlarmSchedule = AlarmSchedule(List(7) { AlarmDay() })

        // ---- Persistence form (round 87) ----
        // Days joined by "|", a day's alarms by ";", one alarm as
        // "id,on,hour,minute" (on = 1/0). An empty day is an empty
        // segment, so a fresh week encodes as "||||||".

        fun encode(schedule: AlarmSchedule): String =
            schedule.days.joinToString("|") { day ->
                day.alarms.joinToString(";") { e ->
                    "${e.id},${if (e.enabled) 1 else 0},${e.hour},${e.minute}"
                }
            }

        /**
         * Parses the persisted form. Returns null only when
         * [stored] is null (the key has never been written — the
         * caller then tries the legacy keys). Junk segments and
         * entries are dropped, values are coerced into range, and
         * the result is normalised, so a damaged value degrades to
         * fewer alarms instead of crashing.
         */
        fun decode(stored: String?): AlarmSchedule? {
            if (stored == null) return null
            val segments = stored.split("|")
            return AlarmSchedule(List(7) { i ->
                val entries = segments.getOrNull(i).orEmpty()
                    .split(";")
                    .mapNotNull { part ->
                        val f = part.split(",")
                        if (f.size != 4) return@mapNotNull null
                        val id = f[0].trim().toIntOrNull() ?: return@mapNotNull null
                        val h = f[2].trim().toIntOrNull() ?: return@mapNotNull null
                        val m = f[3].trim().toIntOrNull() ?: return@mapNotNull null
                        AlarmEntry(id, f[1].trim() == "1", h, m)
                    }
                AlarmDay(AlarmDay.normalized(entries))
            })
        }

        /**
         * The migration: each legacy weekday slot becomes ONE alarm
         * in that day's list, with the same time and the same
         * on/off state — an existing install loses nothing.
         */
        fun fromLegacy(legacy: List<LegacyDay>): AlarmSchedule {
            require(legacy.size == 7) { "legacy migration needs exactly 7 days" }
            return AlarmSchedule(legacy.map { d ->
                AlarmDay(listOf(AlarmEntry(1, d.enabled, d.hour, d.minute).coerced()))
            })
        }
    }
}
