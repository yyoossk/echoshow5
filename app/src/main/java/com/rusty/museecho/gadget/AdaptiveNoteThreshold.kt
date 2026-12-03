package com.rusty.museecho.gadget

import kotlin.math.roundToInt

/**
 * Round-7 lightweighting (item 4): the [ShortNoteGate] one-shot /
 * streaming boundary, learned instead of fixed. Round 6 fixed it
 * at ~5 s of speech. Whether streaming pays depends on how fast
 * THIS device decodes: when recent one-shot decodes run well under
 * real time (low RTF — decode milliseconds per audio millisecond),
 * one-shot is cheap and the boundary can rise (more notes skip the
 * stream open entirely); when decodes run near or over real time,
 * the boundary falls so long notes start streaming earlier and
 * overlap the recording. The learned boundary is the recent
 * rolling RTF mapped through [thresholdForRtf], clamped to
 * [MIN_SECONDS]..[MAX_SECONDS] of speech (in the gate's byte
 * units, 32,000 bytes/second). With no samples yet the round-6
 * default applies exactly. Pure and unit-tested; persistence is
 * the caller's (it stores [snapshot] / restores [restore]).
 */
class AdaptiveNoteThreshold {
    private val rtfs = ArrayDeque<Double>()

    /** The current boundary, in gate bytes (see [ShortNoteGate]). */
    @Synchronized
    fun currentBytes(): Int {
        if (rtfs.isEmpty()) return ShortNoteGate.THRESHOLD_BYTES
        val avg = rtfs.average()
        return thresholdForRtf(avg)
    }

    /** Learn from one finished one-shot decode: [audioBytes] of PCM took [decodeMs]. Bad samples are ignored. */
    @Synchronized
    fun recordDecode(audioBytes: Int, decodeMs: Long) {
        if (audioBytes <= 0 || decodeMs <= 0) return
        val audioMs = audioBytes / BYTES_PER_MS
        if (audioMs <= 0.0) return
        rtfs.addLast((decodeMs / audioMs).coerceIn(0.01, 10.0))
        while (rtfs.size > WINDOW) rtfs.removeFirst()
    }

    /** The samples, oldest first, for persistence. */
    @Synchronized
    fun snapshot(): List<Double> = rtfs.toList()

    /** Restore persisted samples (additive: malformed entries are dropped by the caller's parse). */
    @Synchronized
    fun restore(samples: List<Double>) {
        rtfs.clear()
        samples.filter { it.isFinite() && it > 0.0 }.takeLast(WINDOW).forEach { rtfs.addLast(it) }
    }

    companion object {
        const val MIN_SECONDS = 2.0
        const val MAX_SECONDS = 10.0
        const val WINDOW = 20

        /** PCM 16 kHz / 16-bit / mono: 32 bytes per millisecond of audio. */
        const val BYTES_PER_MS = 32.0

        /** RTF at which the boundary is exactly the round-6 default (~5 s). */
        const val REFERENCE_RTF = 0.5

        /**
         * The boundary for a rolling [rtf]: inversely proportional
         * (a decode twice as fast doubles how much audio one-shot
         * may take), clamped to [MIN_SECONDS]..[MAX_SECONDS].
         */
        fun thresholdForRtf(rtf: Double): Int {
            if (!rtf.isFinite() || rtf <= 0.0) return ShortNoteGate.THRESHOLD_BYTES
            val seconds = (ShortNoteGate.THRESHOLD_BYTES / BYTES_PER_MS / 1000.0) * (REFERENCE_RTF / rtf)
            val clamped = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)
            return (clamped * BYTES_PER_MS * 1000.0).roundToInt()
        }

        /** Parse a persisted sample list ("0.42,0.5,..."); tolerant of junk. */
        fun parseSamples(text: String?): List<Double> =
            text?.split(',')?.mapNotNull { it.trim().toDoubleOrNull() }.orEmpty()

        /** Encode samples for persistence. */
        fun encodeSamples(samples: List<Double>): String = samples.joinToString(",")
    }
}
