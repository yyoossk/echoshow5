package com.rusty.museecho.gadget

/**
 * How a note's audio crosses to the :stt process (round-4
 * lightweighting). Writing every note and every stream part to a
 * cache file costs flash I/O and leaves files behind on crashes; on
 * API 27+ the audio rides an android.os.SharedMemory region instead —
 * the bytes are mapped, never written to disk. Older devices (and any
 * failure setting the region up) keep the cache-file path, which the
 * round-2 design already made safe.
 */
object SttTransport {
    /** SharedMemory exists from API 27; the app's minSdk is 26. */
    const val MIN_SDK = 27

    /** Whether to try shared memory for a payload of [sizeBytes] on [sdkInt]. */
    fun useSharedMemory(sdkInt: Int, sizeBytes: Int): Boolean =
        sdkInt >= MIN_SDK && sizeBytes > 0

    // -- Reusable staging region (round-10 lightweighting, item 8) ------------
    //
    // Creating a SharedMemory region per note is an ashmem
    // allocation + mapping ioctls on every transcription. The
    // ONE-SHOT path can reuse one preallocated region instead: its
    // caller blocks until the :stt process replies, and the reply
    // is sent only after the decode finished reading the region —
    // so by the time the region is handed back, nobody else can be
    // reading it. The STREAMED path deliberately does NOT reuse:
    // parts are fire-and-forget, the service may still be decoding
    // part N when part N+1 is staged, and overwriting the region
    // would corrupt the in-flight decode. Stream parts keep their
    // per-part region (and the cache-file fallback is untouched).

    /** Capacity of the reusable one-shot staging region: 2 MiB (~64 s of 16 kHz PCM16). */
    const val STAGING_CAPACITY_BYTES = 2 * 1024 * 1024

    /**
     * Whether a payload of [sizeBytes] may ride the reusable
     * region of [capacityBytes]: only when it fits and the region
     * is not checked out. Anything else takes the fresh-allocation
     * path, exactly as before. Pure and unit-tested.
     */
    fun reuseStaging(capacityBytes: Int, sizeBytes: Int, inUse: Boolean): Boolean =
        !inUse && sizeBytes > 0 && sizeBytes <= capacityBytes
}
