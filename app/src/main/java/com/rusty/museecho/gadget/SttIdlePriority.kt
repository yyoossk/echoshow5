package com.rusty.museecho.gadget

/**
 * Round-7 lightweighting (item 6): the :stt decode thread's
 * priority policy. Round 5 pinned the thread at audio priority for
 * the whole process lifetime — right while a decode runs, wasteful
 * while it sits idle for hours between notes (an audio-priority
 * thread that wakes for housekeeping still pre-empts ordinary
 * work). Now the thread drops to background priority once it has
 * been idle for [IDLE_AFTER_MS], and any decode restores audio
 * priority first. The values mirror android.os.Process constants
 * (THREAD_PRIORITY_AUDIO = -16, THREAD_PRIORITY_BACKGROUND = 10)
 * so the policy stays pure and unit-tested; SttService applies it.
 */
object SttIdlePriority {
    const val PRIORITY_DECODE = -16
    const val PRIORITY_IDLE = 10
    const val IDLE_AFTER_MS = 30_000L

    /** The priority for a thread whose last decode ended [idleMs] ago (or is decoding when [decoding]). */
    fun priorityFor(decoding: Boolean, idleMs: Long): Int = when {
        decoding -> PRIORITY_DECODE
        idleMs >= IDLE_AFTER_MS -> PRIORITY_IDLE
        else -> PRIORITY_DECODE
    }
}
