package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Test

/** Round-5: the decoded-image cache adapts to the device's memory class. */
class ImageCachePolicyTest {
    private fun mb(v: Long) = v * 1024 * 1024

    @Test
    fun scalesWithTheClass() {
        assertEquals(mb(8), ImageCachePolicy.capacityBytes(128))
        assertEquals(mb(12), ImageCachePolicy.capacityBytes(192))
        assertEquals(mb(16), ImageCachePolicy.capacityBytes(256))
    }

    @Test
    fun entryCapScalesAndClamps() {
        // ~48 KB of capacity per entry, clamped to [64, 512].
        assertEquals(64, ImageCachePolicy.maxEntries(1024L))
        assertEquals(85, ImageCachePolicy.maxEntries(ImageCachePolicy.MIN_BYTES))
        assertEquals(256, ImageCachePolicy.maxEntries(12L * 1024 * 1024))
        assertEquals(512, ImageCachePolicy.maxEntries(ImageCachePolicy.MAX_BYTES))
        assertEquals(512, ImageCachePolicy.maxEntries(1024L * 1024 * 1024))
    }

    @Test
    fun clampsAtBothEnds() {
        assertEquals(ImageCachePolicy.MIN_BYTES, ImageCachePolicy.capacityBytes(16))
        assertEquals(ImageCachePolicy.MIN_BYTES, ImageCachePolicy.capacityBytes(0))
        assertEquals(ImageCachePolicy.MAX_BYTES, ImageCachePolicy.capacityBytes(512))
        assertEquals(ImageCachePolicy.MAX_BYTES, ImageCachePolicy.capacityBytes(4096))
    }
}
