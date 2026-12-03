package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Test

/** Round-9, item 2: stream parts batch larger under load. */
class StreamBatchPolicyTest {
    @Test
    fun normalConditionsKeepTheNormalBatch() {
        assertEquals(VoiceChunks.BATCH_FRAMES, StreamBatchPolicy.NORMAL)
        assertEquals(StreamBatchPolicy.NORMAL, StreamBatchPolicy.batchFrames(ThermalPolicy.STATUS_NONE, memoryCritical = false))
        assertEquals(StreamBatchPolicy.NORMAL, StreamBatchPolicy.batchFrames(ThermalPolicy.STATUS_LIGHT, memoryCritical = false))
    }

    @Test
    fun thermalPressureEnlarges() {
        assertEquals(StreamBatchPolicy.ENLARGED, StreamBatchPolicy.batchFrames(ThermalPolicy.STATUS_MODERATE, memoryCritical = false))
        assertEquals(StreamBatchPolicy.ENLARGED, StreamBatchPolicy.batchFrames(ThermalPolicy.STATUS_SEVERE, memoryCritical = false))
        assertEquals(StreamBatchPolicy.ENLARGED, StreamBatchPolicy.batchFrames(ThermalPolicy.STATUS_CRITICAL, memoryCritical = false))
    }

    @Test
    fun criticalMemoryEnlarges() {
        assertEquals(StreamBatchPolicy.ENLARGED, StreamBatchPolicy.batchFrames(ThermalPolicy.STATUS_NONE, memoryCritical = true))
    }

    @Test
    fun enlargedBatchDrainsFewerLargerPartsWithTheSameTotal() {
        val frameSamples = VoiceTrim.FRAME_SAMPLES
        fun drains(batch: Int): List<Int> {
            // Simulate the recorder: sealed frames grow one by one;
            // each drain decision uses the given batch size.
            val out = mutableListOf<Int>()
            var sealed = 0
            var produced = 0
            var guard = 0
            while (produced < 300 && guard++ < 10_000) {
                produced++
                sealed++
                val rms = DoubleArray(sealed) { 100.0 }
                val d = VoiceChunks.streamDrainFrames(sealed, rms, frameSamples, trailingSilenceFrames = 0, batchFrames = batch)
                if (d > 0) {
                    out.add(d)
                    sealed -= d
                }
            }
            if (sealed > 0) out.add(sealed)
            return out
        }
        val normal = drains(StreamBatchPolicy.NORMAL)
        val enlarged = drains(StreamBatchPolicy.ENLARGED)
        assertEquals(300, normal.sum())
        assertEquals(300, enlarged.sum())
        assertEquals(true, enlarged.size < normal.size)
        assertEquals(true, enlarged.all { it >= StreamBatchPolicy.NORMAL })
    }
}
