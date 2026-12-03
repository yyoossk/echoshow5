package com.rusty.museecho.gadget

import android.media.ToneGenerator
import java.util.concurrent.TimeUnit

/**
 * Round-9 lightweighting (item 22): the service's cue beeps
 * (thinking / error / soft chime / wake beep) each used to build
 * a fresh [ToneGenerator], start one tone, and release it from a
 * delayed coroutine — a native object churned per cue, all day.
 * Generators are now created lazily and REUSED, one per
 * (stream, volume) pair: the volume is a constructor argument of
 * ToneGenerator, so keying by it keeps every cue at exactly the
 * loudness it has today while the steady state creates nothing.
 * A construction failure falls back to the old one-shot
 * create + delayed release, so a cue is never lost to the cache.
 * [release] (service shutdown) hands every generator back.
 */
object CueTones {
    private val generators = HashMap<Pair<Int, Int>, ToneGenerator>()

    fun beep(stream: Int, tone: Int, durationMs: Int, volume: Int) {
        val key = stream to volume
        val gen = synchronized(generators) {
            generators[key] ?: runCatching { ToneGenerator(stream, volume) }
                .getOrNull()?.also { generators[key] = it }
        }
        if (gen == null) {
            oneShot(stream, tone, durationMs, volume)
            return
        }
        val ok = runCatching { gen.startTone(tone, durationMs) }.isSuccess
        if (!ok) {
            synchronized(generators) { if (generators[key] === gen) generators.remove(key) }
            runCatching { gen.release() }
            oneShot(stream, tone, durationMs, volume)
        }
    }

    /** The pre-round-9 shape, kept as the failure fallback: create, beep, release shortly after. */
    private fun oneShot(stream: Int, tone: Int, durationMs: Int, volume: Int) {
        val gen = runCatching { ToneGenerator(stream, volume) }.getOrNull() ?: return
        runCatching { gen.startTone(tone, durationMs) }
        runCatching {
            AppExecutors.scheduler.schedule(
                { runCatching { gen.release() } },
                durationMs + 300L, TimeUnit.MILLISECONDS,
            )
        }.onFailure { runCatching { gen.release() } }
    }

    fun release() {
        synchronized(generators) {
            generators.values.forEach { runCatching { it.release() } }
            generators.clear()
        }
    }
}
