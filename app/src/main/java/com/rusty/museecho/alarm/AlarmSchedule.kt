package com.rusty.museecho.alarm

import java.time.LocalDateTime

/**
 * One alarm within a weekday (round 87: a weekday holds a LIST of
 * these). [id] is stable and unique within its day — it is how the
 * page and the store address one alarm among several.
 *
 * Round 90: [setId] groups several times into one "time set"
 * (null = a standalone alarm). A set is not a record of its own:
 * it is exactly the entries sharing a setId within one weekday, so
 * deleting a set's last time dissolves the set by itself. Set ids
 * are unique within their day, in their own numbering space.
 */
data class AlarmEntry(
    val id: Int,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val setId: Int? = null,
) {
    val minutesOfDay: Int get() = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)

    fun coerced(): AlarmEntry = copy(
        id = id.coerceAtLeast(1),
        hour = hour.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59),
        setId = setId?.takeIf { it > 0 },
    )
}

/**
 * One time set within a weekday (round 90): the entries sharing a
 * setId, in time order. The set is DISPLAYED by its earliest time
 * ([representative]); every member still fires as an ordinary
 * alarm.
 */
data class AlarmSet(val setId: Int, val entries: List<AlarmEntry>) {
    /** The earliest time in the set — the set's representative. */
    val representative: AlarmEntry
        get() = entries.minWith(compareBy({ it.minutesOfDay }, { it.id }))

    /** True while at least one member is switched on. */
    val anyOn: Boolean get() = entries.any { it.enabled }

    val size: Int get() = entries.size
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

    // ---- Round 90: time sets ----

    /** The members of one set, in time order (empty when the set is gone). */
    fun setMembers(setId: Int): List<AlarmEntry> = alarms.filter { it.setId == setId }

    /** This day's sets, ordered by each set's earliest time. */
    fun sets(): List<AlarmSet> =
        alarms.filter { it.setId != null }
            .groupBy { it.setId!! }
            .map { (setId, members) -> AlarmSet(setId, members) }
            .sortedWith(compareBy({ it.representative.minutesOfDay }, { it.setId }))

    /** The set id a newly created set on this day gets. */
    fun nextSetId(): Int = (alarms.mapNotNull { it.setId }.maxOrNull() ?: 0) + 1

    /**
     * This day plus a new set holding one ENABLED time; returns
     * the day, the new set's id and the created entry.
     */
    fun newSet(hour: Int, minute: Int): Triple<AlarmDay, Int, AlarmEntry> {
        val setId = nextSetId()
        val e = AlarmEntry(nextId(), true, hour, minute, setId).coerced()
        return Triple(AlarmDay(normalized(alarms + e)), setId, e)
    }

    /**
     * This day plus a new ENABLED time inside the set [setId];
     * returns the day and the created entry. Null when the set
     * does not exist on this day (nothing is added then).
     */
    fun addedToSet(setId: Int, hour: Int, minute: Int): Pair<AlarmDay, AlarmEntry>? {
        if (setMembers(setId).isEmpty()) return null
        val e = AlarmEntry(nextId(), true, hour, minute, setId).coerced()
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

        // ---- Persistence form (round 87; set field added round 90) ----
        // Days joined by "|", a day's alarms by ";", one alarm as
        // "id,on,hour,minute" (on = 1/0). An empty day is an empty
        // segment, so a fresh week encodes as "||||||".
        // Round 90: an alarm inside a time set carries a fifth
        // field "s<setId>". Standalone alarms keep the exact
        // round-87 four-field form, so a week without sets encodes
        // byte-identically to before, and round-87 data (which
        // never has the fifth field) decodes as all-standalone.

        fun encode(schedule: AlarmSchedule): String =
            schedule.days.joinToString("|") { day ->
                day.alarms.joinToString(";") { e ->
                    val base = "${e.id},${if (e.enabled) 1 else 0},${e.hour},${e.minute}"
                    if (e.setId != null) "$base,s${e.setId}" else base
                }
            }

        /**
         * Parses the persisted form. Returns null only when
         * [stored] is null (the key has never been written — the
         * caller then tries the legacy keys). Junk segments and
         * entries are dropped, values are coerced into range, and
         * the result is normalised, so a damaged value degrades to
         * fewer alarms instead of crashing. A malformed set field
         * degrades only the membership: the alarm itself survives
         * as a standalone one.
         */
        fun decode(stored: String?): AlarmSchedule? {
            if (stored == null) return null
            val segments = stored.split("|")
            return AlarmSchedule(List(7) { i ->
                val entries = segments.getOrNull(i).orEmpty()
                    .split(";")
                    .mapNotNull { part ->
                        val f = part.split(",")
                        if (f.size != 4 && f.size != 5) return@mapNotNull null
                        val id = f[0].trim().toIntOrNull() ?: return@mapNotNull null
                        val h = f[2].trim().toIntOrNull() ?: return@mapNotNull null
                        val m = f[3].trim().toIntOrNull() ?: return@mapNotNull null
                        val setId = if (f.size == 5) {
                            f[4].trim().removePrefix("s").toIntOrNull()?.takeIf { it > 0 }
                        } else {
                            null
                        }
                        AlarmEntry(id, f[1].trim() == "1", h, m, setId)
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
