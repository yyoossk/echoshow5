package com.rusty.museecho.gadget

/**
 * When the :stt process may exit outright (round-8 lightweighting).
 *
 * Releasing the resident recogniser (the round-2 idle release)
 * hands back the model, but the process itself — sherpa's native
 * libraries, its thread pools, a heap fragmented by hundreds of
 * decodes — stays resident forever. After a longer idle the whole
 * process now exits instead: the binding's death is a path the
 * client already handles (a note in flight at that moment fails
 * over to audio, and the client rebinds — restarting the process —
 * for the next request; a request whose send lands mid-shutdown
 * is retried once against the fresh binding, see [SenseVoice]).
 *
 * The exit is deliberately conservative, and every condition is
 * required:
 *  - No activity for [IDLE_EXIT_MS] — far longer than the
 *    recogniser's own idle release (3 minutes, see
 *    [SenseVoiceMemory.IDLE_RELEASE_MS]), so the exit only ever
 *    follows an idle release, never pre-empts one.
 *  - The recogniser is already released (nothing of value would
 *    be thrown away).
 *  - No streamed transcription is open (a stream's parts live in
 *    this process; exiting would orphan the note being recorded).
 *  - The process has served at least one request (a just-bound
 *    process awaiting its first request is never killed).
 *
 * Pure and unit-tested; [SttService]'s ticker evaluates it.
 */
object SttIdleExit {
    /** Idle bound after which the whole process may exit (the recogniser releases at 3 min). */
    const val IDLE_EXIT_MS = 10 * 60_000L

    /** Bounds for the adaptive idle (round-9, item 24): never sooner than 3 min, never later than 20. */
    const val MIN_IDLE_MS = 3 * 60_000L
    const val MAX_IDLE_MS = 20 * 60_000L

    /**
     * The idle bound adapted to how the device is actually used
     * (round-9, item 24): [gapsMs] are the recent gaps between
     * transcription activities. A device used in bursts (small
     * median gap) keeps its :stt process longer — the next note
     * is probably close, and a process restart costs more than
     * the residency saves — while a device used rarely (huge
     * median gap) lets the process go sooner. No history keeps
     * the historical fixed [IDLE_EXIT_MS].
     */
    fun adaptiveIdleMs(gapsMs: List<Long>): Long {
        if (gapsMs.isEmpty()) return IDLE_EXIT_MS
        val sorted = gapsMs.sorted()
        val median = sorted[sorted.size / 2]
        return (MAX_IDLE_MS - median).coerceIn(MIN_IDLE_MS, MAX_IDLE_MS)
    }

    fun shouldExit(
        lastActivityMs: Long,
        nowMs: Long,
        recognizerResident: Boolean,
        streamsOpen: Boolean,
        idleMs: Long = IDLE_EXIT_MS,
    ): Boolean {
        if (lastActivityMs <= 0L) return false
        if (recognizerResident) return false
        if (streamsOpen) return false
        return nowMs - lastActivityMs >= idleMs
    }
}
