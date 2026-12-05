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
}
