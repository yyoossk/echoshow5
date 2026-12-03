package com.rusty.museecho.gadget

/**
 * Round-9 lightweighting (item 2): how many sealed frames the
 * recorder accumulates before handing a stream part over. Under
 * thermal pressure or critical memory the device is already
 * struggling, so parts go out in bigger, rarer batches (fewer
 * file writes, IPC crossings and decode starts per note); the
 * total audio and the seams are unchanged — [VoiceChunks] still
 * cuts an overlong head at the same quiet frame. Pure and
 * unit-tested.
 */
object StreamBatchPolicy {
    /** The normal batch: [VoiceChunks.BATCH_FRAMES] (2 s of frames). */
    const val NORMAL = VoiceChunks.BATCH_FRAMES

    /** The enlarged batch under load: 5 s of frames. */
    const val ENLARGED = 100

    fun batchFrames(thermalStatus: Int, memoryCritical: Boolean): Int =
        if (thermalStatus >= ThermalPolicy.STATUS_MODERATE || memoryCritical) ENLARGED else NORMAL
}
