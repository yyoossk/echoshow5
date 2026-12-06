package com.rusty.museecho.alarm

/**
 * The snooze interval rules (round 76): one global setting for the
 * whole alarm (not per-weekday), adjustable in 5-minute steps from
 * the alarm page. Pure, so the snapping is unit-tested.
 */
object AlarmSnooze {
    const val DEFAULT_MINUTES = 10
    const val MIN_MINUTES = 5
    const val MAX_MINUTES = 60
    const val STEP_MINUTES = 5

    /** The nearest legal value: a multiple of 5 inside 5..60. */
    fun snap(minutes: Int): Int {
        val stepped = Math.round(minutes.toDouble() / STEP_MINUTES).toInt() * STEP_MINUTES
        return stepped.coerceIn(MIN_MINUTES, MAX_MINUTES)
    }

    /** When a snooze booked at [nowMs] fires. */
    fun atMs(nowMs: Long, minutes: Int): Long = nowMs + snap(minutes) * 60_000L
}
