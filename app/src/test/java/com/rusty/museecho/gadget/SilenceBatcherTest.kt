package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Silence batching into the wake recogniser (round-10, item 5, see [SilenceBatcher]). */
class SilenceBatcherTest {
    private fun frame(byte: Int, size: Int = 4) = ByteArray(size) { byte.toByte() }

    @Test
    fun speechFramesPassThroughImmediately() {
        val b = SilenceBatcher()
        val out = b.offer(frame(1), 4, isSilence = false)
        assertEquals(1, out.size)
        assertTrue(out[0].contentEquals(frame(1)))
        assertEquals(0, b.pendingFrames)
    }

    @Test
    fun silenceIsHeldAndConcatenatedInOrder() {
        val b = SilenceBatcher()
        assertTrue(b.offer(frame(1), 4, isSilence = true).isEmpty())
        assertTrue(b.offer(frame(2), 4, isSilence = true).isEmpty())
        // The next speech frame flushes the held silence FIRST, as
        // one concatenated array, then goes out itself — byte order
        // (and therefore the recogniser's stream) is unchanged.
        val out = b.offer(frame(3), 4, isSilence = false)
        assertEquals(2, out.size)
        assertTrue(out[0].contentEquals(frame(1) + frame(2)))
        assertTrue(out[1].contentEquals(frame(3)))
    }

    @Test
    fun aFullBatchFlushesOnItsOwn() {
        val b = SilenceBatcher(maxBatchFrames = 3)
        assertTrue(b.offer(frame(1), 4, isSilence = true).isEmpty())
        assertTrue(b.offer(frame(2), 4, isSilence = true).isEmpty())
        val out = b.offer(frame(3), 4, isSilence = true)
        assertEquals(1, out.size)
        assertTrue(out[0].contentEquals(frame(1) + frame(2) + frame(3)))
        assertEquals(0, b.pendingFrames)
    }

    @Test
    fun drainFlushesTheTailAndClearDropsIt() {
        val b = SilenceBatcher()
        b.offer(frame(7), 4, isSilence = true)
        val out = b.drain()
        assertEquals(1, out.size)
        assertTrue(out[0].contentEquals(frame(7)))
        assertTrue(b.drain().isEmpty())

        b.offer(frame(8), 4, isSilence = true)
        b.clear()
        assertEquals(0, b.pendingFrames)
        assertTrue(b.drain().isEmpty())
    }

    @Test
    fun totalBytesArePreservedAcrossAMixedStream() {
        val b = SilenceBatcher(maxBatchFrames = 2)
        val fed = mutableListOf<ByteArray>()
        val inputs = listOf(
            frame(1) to true, frame(2) to true, frame(3) to false,
            frame(4) to true, frame(5) to false, frame(6) to true,
        )
        for ((f, silent) in inputs) fed += b.offer(f, f.size, silent)
        fed += b.drain()
        val all = fed.fold(ByteArray(0)) { acc, a -> acc + a }
        assertTrue(all.contentEquals(frame(1) + frame(2) + frame(3) + frame(4) + frame(5) + frame(6)))
    }
}
