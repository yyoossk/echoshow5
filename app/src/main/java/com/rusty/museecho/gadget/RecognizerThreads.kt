package com.rusty.museecho.gadget

/**
 * Round-7 lightweighting (item 29): decode-thread counts per
 * transcription PATH. One-shot decoding is latency work — the user
 * has stopped talking and is waiting — so it gets the device's
 * full share (the [SenseVoiceConfig] sizing). Streamed decoding
 * runs DURING the recording, competing with the capture thread and
 * the UI for the same cores, and each part is short, so it gets
 * fewer: enough to keep up with real time, no more. The thermal
 * cap ([ThermalPolicy.threadCap]) still applies on top of both at
 * recogniser build time, exactly as before. Pure, unit-tested.
 */
object RecognizerThreads {
    /** Streamed parts never get more than this, however many cores there are. */
    const val STREAMING_MAX = 3

    /** One-shot: the full device share, as [SenseVoiceConfig.threadsFor] sizes it. */
    fun oneShot(cores: Int, seconds: Int): Int = SenseVoiceConfig.threadsFor(cores, seconds)

    /** Streamed: the one-shot sizing for a short part, capped at [STREAMING_MAX]. */
    fun streaming(cores: Int): Int =
        minOf(SenseVoiceConfig.threadsFor(cores, 0), STREAMING_MAX).coerceAtLeast(1)

    /** The count for a decode on the given path, before the thermal cap. */
    fun forPath(cores: Int, seconds: Int, streaming: Boolean): Int =
        if (streaming) streaming(cores) else oneShot(cores, seconds)
}
