package com.rusty.museecho.gadget

/**
 * Round-9 lightweighting (item 1): whether a whole streaming
 * segment is silence. A streamed part whose every frame sits
 * below the speech floor carries nothing the recogniser could
 * turn into text, so the decode (and, on the recorder side, the
 * stream hand-off itself) is skipped outright. The floor is
 * [VoiceTrim.SPEECH_RMS_MIN] — the same floor the live trim
 * counts speech at — so a segment with ANY frame at or above it
 * is never skipped. An empty map is all-silent by definition.
 * Pure and unit-tested.
 */
object StreamSilence {
    fun allSilent(rms: DoubleArray, floor: Double = VoiceTrim.SPEECH_RMS_MIN): Boolean =
        rms.all { it < floor }
}
