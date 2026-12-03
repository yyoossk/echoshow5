package com.rusty.museecho.gadget

/**
 * Round-10 lightweighting (item 5): batch consecutive pure-silence
 * frames on their way into the Vosk wake recogniser.
 *
 * The wake loop used to call `acceptWaveForm` once per 100 ms
 * frame, including the run of quiet tail frames the segment gate
 * passes while it waits to close (see [SpeechSegmentGate]: up to
 * [SpeechSegmentGate.CLOSE_QUIET_FRAMES] of them per utterance).
 * Vosk's recogniser is stream-based — it consumes a byte stream,
 * not frame boundaries — so feeding the same silence bytes in one
 * call instead of N calls yields the same recognition state and
 * the same results; it only saves the JNI crossings. Speech frames
 * are never batched: each goes out on the call it arrived on, so
 * endpointing and acceptance timing for real audio are unchanged.
 *
 * A batch is flushed (as one concatenated byte array) when a speech
 * frame arrives, when it reaches [MAX_BATCH_FRAMES] frames (so a
 * long quiet tail still lets the recogniser endpoint within half a
 * second), or when the caller drains at an utterance boundary.
 *
 * "Pure silence" is the caller's call: the wake loop passes its
 * already-computed frame level against the same calibrated bar the
 * segment gate used, so the classification is the existing one
 * (see [PcmEnergy] / [SpeechSegmentGate]), not a new threshold.
 *
 * Pure and unit-tested; frames are copied in (callers reuse their
 * read buffer).
 */
class SilenceBatcher(
    private val maxBatchFrames: Int = MAX_BATCH_FRAMES,
) {
    private val pending = ArrayList<ByteArray>()
    private var pendingBytes = 0

    /** Frames currently held in the batch (tests/diagnostics). */
    val pendingFrames: Int get() = pending.size

    /**
     * Offer one frame. Returns the byte arrays to feed the
     * recogniser NOW, in order: for a speech frame, any held silence
     * batch first (one concatenated array), then the frame itself;
     * for a silence frame, the batch once it is full, else nothing.
     */
    fun offer(frame: ByteArray, length: Int, isSilence: Boolean): List<ByteArray> {
        val copy = frame.copyOf(minOf(length, frame.size))
        if (!isSilence) {
            val out = ArrayList<ByteArray>(2)
            drainInto(out)
            out.add(copy)
            return out
        }
        pending.add(copy)
        pendingBytes += copy.size
        if (pending.size >= maxBatchFrames) {
            val out = ArrayList<ByteArray>(1)
            drainInto(out)
            return out
        }
        return emptyList()
    }

    /** Flush any held silence as one concatenated array (utterance boundary / gate reset). */
    fun drain(): List<ByteArray> {
        if (pending.isEmpty()) return emptyList()
        val out = ArrayList<ByteArray>(1)
        drainInto(out)
        return out
    }

    /** Forget held silence without feeding it (a wake fired; the recogniser is reset anyway). */
    fun clear() {
        pending.clear()
        pendingBytes = 0
    }

    private fun drainInto(out: MutableList<ByteArray>) {
        if (pending.isEmpty()) return
        if (pending.size == 1) {
            out.add(pending[0])
        } else {
            val joined = ByteArray(pendingBytes)
            var off = 0
            for (f in pending) {
                f.copyInto(joined, off)
                off += f.size
            }
            out.add(joined)
        }
        pending.clear()
        pendingBytes = 0
    }

    companion object {
        /** Longest silence run held before a flush: 5 x 100 ms frames. */
        const val MAX_BATCH_FRAMES = 5
    }
}
