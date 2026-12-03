package com.rusty.museecho.gadget

/**
 * Round-7 lightweighting (item 2): the INPUT-side speech-segment
 * gate in front of the Vosk wake listener. The listener used to
 * feed Vosk every chunk once a single loud chunk tripped the
 * volume gate — including long stretches of a television or a fan
 * that happened to be loud. This gate only lets audio through
 * once energy has stayed above the calibrated threshold for
 * [REQUIRED_LOUD_FRAMES] consecutive frames (sustained speech-like
 * energy, not a click or a door), and it keeps a short pre-roll
 * ring so the onset of that speech is not clipped: when the gate
 * opens, the frames it held back — [PRE_ROLL_FRAMES] before the
 * loud run plus the loud run itself — are handed over first, in
 * order. While open, frames pass straight through; the gate
 * closes again after [CLOSE_QUIET_FRAMES] quiet frames (those
 * closing frames are passed too, so a phrase's tail reaches Vosk).
 *
 * This is deliberately distinct from [WakeAcceptance]: that judges
 * a finished DETECTION's confidence; this decides what audio the
 * recogniser ever sees. Wake words and acceptance thresholds are
 * untouched. Frames are copied into the ring (callers reuse their
 * read buffer). Pure and unit-tested.
 */
class SpeechSegmentGate(
    private val preRollFrames: Int = PRE_ROLL_FRAMES,
    private val requiredLoudFrames: Int = REQUIRED_LOUD_FRAMES,
    private val closeQuietFrames: Int = CLOSE_QUIET_FRAMES,
) {
    private val ring = ArrayDeque<ByteArray>()
    private var loudRun = 0
    private var quietRun = 0

    /** True while speech is being passed to the recogniser. */
    var open: Boolean = false
        private set

    /**
     * Extra sustained frames currently required on top of the
     * base requirement (round-9, item 3, see [GateBackoff]): a
     * run of no-speech wakes temporarily tightens the gate. Zero
     * — the default, and the state whenever the backoff is not
     * active — reproduces the base behaviour exactly. The
     * effective requirement is capped at [MAX_EFFECTIVE_FRAMES]
     * so a boost can never make the gate unreachable.
     */
    @Volatile
    var sustainedBoost: Int = 0

    /** The sustained loud run currently required to open: base + boost, capped. */
    private fun effectiveRequired(): Int = (requiredLoudFrames + sustainedBoost).coerceAtMost(MAX_EFFECTIVE_FRAMES)

    /**
     * Offer one frame ([frame]/[length], RMS [rms] against the
     * caller's calibrated [threshold]). Returns the frames to feed
     * the recogniser now, oldest first — empty while the gate is
     * closed and the loud run has not yet proven sustained.
     */
    @Synchronized
    fun offer(rms: Double, threshold: Double, frame: ByteArray, length: Int): List<ByteArray> {
        val copy = frame.copyOf(minOf(length, frame.size))
        if (open) {
            if (rms >= threshold) {
                quietRun = 0
            } else {
                quietRun++
                if (quietRun >= closeQuietFrames) {
                    open = false
                    loudRun = 0
                    quietRun = 0
                    ring.clear()
                }
            }
            return listOf(copy)
        }
        ring.addLast(copy)
        while (ring.size > preRollFrames + effectiveRequired()) ring.removeFirst()
        if (rms >= threshold) {
            loudRun++
            if (loudRun >= effectiveRequired()) {
                open = true
                quietRun = 0
                val out = ring.toList()
                ring.clear()
                return out
            }
        } else {
            loudRun = 0
        }
        return emptyList()
    }

    /** Forget all held audio and close (a wake fired, listening paused, a new run started). */
    @Synchronized
    fun reset() {
        ring.clear()
        loudRun = 0
        quietRun = 0
        open = false
    }

    companion object {
        /** Frames held back before a loud run: 8 x 100 ms = 0.8 s of onset protection. */
        const val PRE_ROLL_FRAMES = 8

        /** Sustained energy needed to open: 2 x 100 ms — a click or a bang alone never opens it. */
        const val REQUIRED_LOUD_FRAMES = 2

        /** Quiet frames passed before closing: 10 x 100 ms = 1 s of tail. */
        const val CLOSE_QUIET_FRAMES = 10

        /** Hard cap on the effective requirement, boost included (see [sustainedBoost]). */
        const val MAX_EFFECTIVE_FRAMES = 8
    }
}
