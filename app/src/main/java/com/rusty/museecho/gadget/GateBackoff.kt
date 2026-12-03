package com.rusty.museecho.gadget

/**
 * Round-9 lightweighting (item 3): false-trigger backoff for the
 * wake listener's input-side segment gate. A room that keeps
 * tripping the wake word without anyone actually speaking (a TV
 * left on, a fan) makes the listener feed the recogniser all
 * evening. After [THRESHOLD] consecutive no-speech wakes, the
 * gate's sustained-energy requirement is raised by [BOOST]
 * frames for [WINDOW_MS] — wake words themselves and the base
 * requirement are untouched, and the tightening is strictly
 * temporary: it lapses on its own (auto-relax, the count resets
 * with it), any further no-speech wake inside the window extends
 * it, and real speech heard on a turn resets it immediately.
 * Pure and unit-tested.
 */
class GateBackoff {
    private var consecutiveNoSpeech = 0
    private var tightenedUntilMs = 0L

    /** One more wake after which nobody spoke. */
    @Synchronized
    fun onNoSpeechWake(nowMs: Long) {
        expire(nowMs)
        consecutiveNoSpeech++
        if (consecutiveNoSpeech >= THRESHOLD) {
            tightenedUntilMs = nowMs + WINDOW_MS
        }
    }

    /** The extra sustained frames the gate must require at [nowMs]; 0 outside the window. */
    @Synchronized
    fun sustainedBoost(nowMs: Long): Int {
        expire(nowMs)
        return if (tightenedUntilMs > 0L) BOOST else 0
    }

    /** Speech was actually heard: the streak and any tightening end now. */
    @Synchronized
    fun onSpeech() {
        consecutiveNoSpeech = 0
        tightenedUntilMs = 0L
    }

    /** A lapsed window relaxes on its own and forgets the streak that earned it. */
    private fun expire(nowMs: Long) {
        if (tightenedUntilMs > 0L && nowMs >= tightenedUntilMs) {
            tightenedUntilMs = 0L
            consecutiveNoSpeech = 0
        }
    }

    companion object {
        /** Consecutive no-speech wakes that earn the tightening. */
        const val THRESHOLD = 2

        /** How long one tightening lasts (extended by further no-speech wakes). */
        const val WINDOW_MS = 5 * 60_000L

        /** Extra sustained frames required while tightened. */
        const val BOOST = 2
    }
}
