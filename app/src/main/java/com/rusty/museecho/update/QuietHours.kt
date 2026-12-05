package com.rusty.museecho.update

import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Time-of-day windows that may wrap midnight (22:00 to 07:00).
 * Saturdays and Sundays may use their own window; a blank weekend
 * start/end falls back to the weekday one, field by field.
 *
 * This used to be the gadget's quiet-hours engine; the muse-echo
 * removal left exactly one user, the update-check window
 * ([UpdateWindow]), which needs only the pure window math.
 */
object QuietHours {
    /** Pure window choice, kept separate from any store so it stays unit-testable. */
    fun isQuietAt(
        weekdayStart: String,
        weekdayEnd: String,
        weekendStart: String,
        weekendEnd: String,
        day: DayOfWeek,
        now: LocalTime,
    ): Boolean {
        val weekend = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY
        val start = if (weekend && weekendStart.isNotBlank()) weekendStart else weekdayStart
        val end = if (weekend && weekendEnd.isNotBlank()) weekendEnd else weekdayEnd
        return inWindow(start, end, now)
    }

    fun inWindow(start: String, end: String, now: LocalTime): Boolean {
        val s = parse(start) ?: return false
        val e = parse(end) ?: return false
        return if (s <= e) now >= s && now < e else now >= s || now < e
    }

    fun parse(text: String): LocalTime? = runCatching { LocalTime.parse(text.trim().padStart(5, '0')) }.getOrNull()
}
