package com.rusty.museecho.alarm

/**
 * The alarm editor's registered times (presets): a set of times of
 * day the user has committed with the editor's register button,
 * offered back as a pickable list. Pure logic (the store in
 * [AlarmStore] only persists the encoded form), so the
 * add/dedupe/delete/seed rules are unit-tested.
 *
 * Times are minutes of day (0..1439); lists are always distinct
 * and sorted ascending.
 */
object AlarmPresets {

    /** Minutes of day for a wall-clock time, coerced into range. */
    fun of(hour: Int, minute: Int): Int =
        hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)

    /**
     * The first-use seed: the distinct times currently on the
     * week's schedule (round 87: across every alarm in every
     * day's list), so a user upgrading from the chip editor
     * keeps exactly the times that editor offered.
     */
    fun seedFrom(schedule: AlarmSchedule): List<Int> =
        schedule.days.flatMap { d -> d.alarms.map { of(it.hour, it.minute) } }
            .distinct().sorted()

    /** [times] plus the given time (a no-op when already present). */
    fun add(times: List<Int>, hour: Int, minute: Int): List<Int> =
        (times + of(hour, minute)).distinct().sorted()

    /** [times] without the given time (a no-op when absent). */
    fun remove(times: List<Int>, hour: Int, minute: Int): List<Int> =
        times.filter { it != of(hour, minute) }

    /** The persisted form: comma-joined minutes of day ("" when empty). */
    fun encode(times: List<Int>): String = times.joinToString(",")

    /**
     * Parses the persisted form. Returns null when [stored] is null
     * (the key has never been written — the caller seeds instead);
     * a written-but-empty value decodes to an empty list, so a user
     * who deleted every preset is not re-seeded. Junk entries are
     * dropped and the result is normalised (distinct, sorted,
     * in-range).
     */
    fun decode(stored: String?): List<Int>? {
        if (stored == null) return null
        return stored.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..1439 }
            .distinct()
            .sorted()
    }
}
