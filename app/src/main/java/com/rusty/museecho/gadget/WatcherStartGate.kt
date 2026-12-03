package com.rusty.museecho.gadget

/**
 * The watchers' first check waits for the first screen
 * (round-11 lightweighting, item 18).
 *
 * Stage two (round 4) already starts the watcher loops a beat
 * after onCreate — [STAGE_TWO_DELAY_MS] in GadgetService — but
 * that beat is measured from service creation, and on a cold boot
 * the first frame can still be fighting the SenseVoice preload
 * and the wake model's expansion when the watchers fire their
 * first polls together. Now the watchers' FIRST check is gated
 * on a bounded startup delay of [FIRST_CHECK_DELAY_MS] from
 * service start: long enough for the first screen to be displayed
 * (the dashboard's first frame is on its way within stage two on
 * this hardware), short enough that a watcher's first result is
 * never meaningfully late — every watcher cadence is a minute or
 * more, so a few seconds at the start changes nothing it watches.
 *
 * Only the first check moves: each loop's cadence afterwards is
 * exactly its established one (WatcherCadence / FetchCadence /
 * the update loop's own delay are untouched), and the non-watcher
 * stage-two work (sweeps, model checks, life/chores starts) keeps
 * the round-4 timing.
 *
 * Pure and unit-tested.
 */
object WatcherStartGate {
    /** Bounded delay from service start before any watcher's first check. */
    const val FIRST_CHECK_DELAY_MS = 5_000L

    /**
     * How long a watcher starting at [startedAtMs] (service start)
     * still has to wait at [nowMs] before its first check: the
     * remainder of the gate, or 0 once it has passed (a watcher
     * that starts late — a restart of one loop — never waits).
     */
    fun remainingMs(startedAtMs: Long, nowMs: Long): Long =
        (startedAtMs + FIRST_CHECK_DELAY_MS - nowMs).coerceAtLeast(0L)
}
