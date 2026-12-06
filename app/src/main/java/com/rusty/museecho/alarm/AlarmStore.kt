package com.rusty.museecho.alarm

import android.content.Context

/** Persists the weekly schedule to its own SharedPreferences file ("alarm"). */
object AlarmStore {
    private const val FILE = "alarm"

    fun load(context: Context): AlarmSchedule {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return AlarmSchedule(List(7) { i ->
            AlarmDay(
                enabled = p.getBoolean("day_${i}_on", false),
                hour = p.getInt("day_${i}_h", 7).coerceIn(0, 23),
                minute = p.getInt("day_${i}_m", 0).coerceIn(0, 59),
            )
        })
    }

    fun saveDay(context: Context, index: Int, day: AlarmDay) {
        if (index !in 0..6) return
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("day_${index}_on", day.enabled)
            .putInt("day_${index}_h", day.hour.coerceIn(0, 23))
            .putInt("day_${index}_m", day.minute.coerceIn(0, 59))
            .apply()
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
