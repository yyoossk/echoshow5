package com.rusty.museecho.alarm

import android.content.Context
import android.content.SharedPreferences

/** Persists the weekly schedule to its own SharedPreferences file ("alarm"). */
object AlarmStore {
    private const val FILE = "alarm"

    /**
     * Round 87: the week's alarm LISTS live under this one key (see
     * [AlarmSchedule.encode]). The pre-round-87 per-day keys
     * (day_<i>_on/_h/_m) are read only when this key is absent, and
     * the migrated form is written immediately, so the old keys are
     * never consulted again afterwards.
     */
    private const val LISTS_KEY = "alarm_lists"

    fun load(context: Context): AlarmSchedule {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (p.contains(LISTS_KEY)) {
            return AlarmSchedule.decode(p.getString(LISTS_KEY, null))
                ?: AlarmSchedule.default()
        }
        if (!hasLegacy(p)) return AlarmSchedule.default()
        val migrated = AlarmSchedule.fromLegacy(List(7) { i ->
            AlarmSchedule.LegacyDay(
                enabled = p.getBoolean("day_${i}_on", false),
                hour = p.getInt("day_${i}_h", 7).coerceIn(0, 23),
                minute = p.getInt("day_${i}_m", 0).coerceIn(0, 59),
            )
        })
        save(context, migrated)
        return migrated
    }

    private fun hasLegacy(p: SharedPreferences): Boolean =
        (0..6).any { i ->
            p.contains("day_${i}_on") || p.contains("day_${i}_h") || p.contains("day_${i}_m")
        }

    fun save(context: Context, schedule: AlarmSchedule) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(LISTS_KEY, AlarmSchedule.encode(schedule))
            .apply()
    }

    /**
     * Adds a new ENABLED alarm to one weekday and returns the
     * created entry (its id is how the page addresses it from now
     * on). Null on a bad weekday index.
     */
    fun addAlarm(context: Context, dayIndex: Int, hour: Int, minute: Int): AlarmEntry? {
        if (dayIndex !in 0..6) return null
        val s = load(context)
        val (day, entry) = s.days[dayIndex].added(hour, minute)
        save(context, s.withDay(dayIndex, day))
        return entry
    }

    /**
     * Round 90: creates a new time set on one weekday holding one
     * ENABLED time, and returns the created entry (its setId names
     * the set from now on). Null on a bad weekday index.
     */
    fun createSet(context: Context, dayIndex: Int, hour: Int, minute: Int): AlarmEntry? {
        if (dayIndex !in 0..6) return null
        val s = load(context)
        val (day, _, entry) = s.days[dayIndex].newSet(hour, minute)
        save(context, s.withDay(dayIndex, day))
        return entry
    }

    /**
     * Round 90: adds a new ENABLED time to the existing set
     * [setId] on one weekday and returns the created entry. Null
     * when the weekday is bad or the set does not exist there.
     * Deleting a set's times one by one needs no set operation:
     * once the last member is gone the set is gone with it.
     */
    fun addToSet(context: Context, dayIndex: Int, setId: Int, hour: Int, minute: Int): AlarmEntry? {
        if (dayIndex !in 0..6) return null
        val s = load(context)
        val (day, entry) = s.days[dayIndex].addedToSet(setId, hour, minute) ?: return null
        save(context, s.withDay(dayIndex, day))
        return entry
    }

    /** Deletes exactly the one alarm [id] on one weekday. */
    fun deleteAlarm(context: Context, dayIndex: Int, id: Int) {
        if (dayIndex !in 0..6) return
        val s = load(context)
        save(context, s.withDay(dayIndex, s.days[dayIndex].removed(id)))
    }

    /** Sets exactly one alarm's on/off. */
    fun setAlarmEnabled(context: Context, dayIndex: Int, id: Int, enabled: Boolean) {
        if (dayIndex !in 0..6) return
        val s = load(context)
        save(context, s.withDay(dayIndex, s.days[dayIndex].withEnabled(id, enabled)))
    }

    /** Sets exactly one alarm's time (its on/off is kept). */
    fun setAlarmTime(context: Context, dayIndex: Int, id: Int, hour: Int, minute: Int) {
        if (dayIndex !in 0..6) return
        val s = load(context)
        save(context, s.withDay(dayIndex, s.days[dayIndex].withTime(id, hour, minute)))
    }

    private const val PRESET_KEY = "preset_times"

    /**
     * The editor's registered times (minutes of day, sorted). The
     * set lives in this same file so it survives with the rest of
     * the alarm state. On first use — the key has never been
     * written — it is seeded from the week's current distinct
     * times and the seed is persisted, so later deletions (even
     * deleting every preset) are never undone by a re-seed.
     */
    fun loadPresets(context: Context): List<Int> {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (!p.contains(PRESET_KEY)) {
            val seed = AlarmPresets.seedFrom(load(context))
            savePresets(context, seed)
            return seed
        }
        return AlarmPresets.decode(p.getString(PRESET_KEY, "")) ?: emptyList()
    }

    fun addPreset(context: Context, hour: Int, minute: Int) {
        savePresets(context, AlarmPresets.add(loadPresets(context), hour, minute))
    }

    fun removePreset(context: Context, hour: Int, minute: Int) {
        savePresets(context, AlarmPresets.remove(loadPresets(context), hour, minute))
    }

    private fun savePresets(context: Context, times: List<Int>) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(PRESET_KEY, AlarmPresets.encode(times))
            .apply()
    }

    // ---- Round 76: alarm sound choice + snooze interval ----

    private const val SOUND_FILE_KEY = "sound_file"
    private const val SNOOZE_KEY = "snooze_min"

    /**
     * The chosen music file's id (its file name in the phone-tracks
     * folder), or null for the default ringtone behaviour. The file
     * itself is re-checked at fire time; a vanished file falls back
     * to the ringtone (see AlarmSound).
     */
    fun loadSoundFileId(context: Context): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(SOUND_FILE_KEY, null)?.takeIf { it.isNotEmpty() }

    fun saveSoundFileId(context: Context, id: String?) {
        val e = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        if (id.isNullOrEmpty()) e.remove(SOUND_FILE_KEY) else e.putString(SOUND_FILE_KEY, id)
        e.apply()
    }

    /** The global snooze interval in minutes (5-minute steps). */
    fun loadSnoozeMinutes(context: Context): Int = AlarmSnooze.snap(
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(SNOOZE_KEY, AlarmSnooze.DEFAULT_MINUTES)
    )

    fun saveSnoozeMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putInt(SNOOZE_KEY, AlarmSnooze.snap(minutes))
            .apply()
    }
}
