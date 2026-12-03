package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-10 policy pieces: partial model verification, the watcher grid, HTTP caps, cache age cap, archive retention, staging reuse. */
class Round10PoliciesTest {

    // -- Item 7: partial verification (ModelCheck) -----------------------------

    @Test
    fun chunkRangesCoverHeadAndTail() {
        val chunk = ModelCheck.CHUNK_BYTES
        // Small file: one whole-file range.
        assertEquals(listOf(0L to 100), ModelCheck.chunkRanges(100))
        // Exactly two chunks: still one range.
        assertEquals(listOf(0L to 2 * chunk), ModelCheck.chunkRanges(2L * chunk))
        // Big file: head + tail, tail ending exactly at EOF.
        val ranges = ModelCheck.chunkRanges(10L * chunk)
        assertEquals(listOf(0L to chunk, 9L * chunk to chunk), ranges)
        assertTrue(ModelCheck.chunkRanges(0).isEmpty())
    }

    @Test
    fun partialFingerprintIncludesSizeAndChunkHashes() {
        val fp = ModelCheck.partialFingerprint(5_000_000L) { off, _ -> "h$off" }
        assertEquals("5000000:h0:h${5_000_000L - ModelCheck.CHUNK_BYTES}", fp)
    }

    @Test
    fun verdictMatchesOnlyCurrentV2Stamps() {
        val fp = ModelCheck.partialFingerprint(100L) { _, _ -> "abc" }
        assertEquals(ModelCheck.Verdict.MATCH, ModelCheck.verdict(ModelCheck.STAMP_V2_PREFIX + fp, fp))
        // A v2 mismatch escalates to the full check — it is NOT a corruption verdict.
        assertEquals(ModelCheck.Verdict.NEEDS_FULL, ModelCheck.verdict(ModelCheck.STAMP_V2_PREFIX + "other", fp))
        // Legacy / missing stamps likewise: one full check, never a false corruption.
        assertEquals(ModelCheck.Verdict.NEEDS_FULL, ModelCheck.verdict("123:456:78:90", fp))
        assertEquals(ModelCheck.Verdict.NEEDS_FULL, ModelCheck.verdict(null, fp))
        assertEquals(ModelCheck.Verdict.NEEDS_FULL, ModelCheck.verdict("", fp))
    }

    // -- Item 15: the shared watcher grid (WatcherCadence) ----------------------

    @Test
    fun gridDelayRunsToTheNextBoundary() {
        val min = 60_000L
        assertEquals(min, WatcherCadence.gridDelayMs(0L, min))
        assertEquals(min - 1, WatcherCadence.gridDelayMs(1L, min))
        assertEquals(1L, WatcherCadence.gridDelayMs(min - 1, min))
        assertEquals(min, WatcherCadence.gridDelayMs(min, min))
        // Two cadences share boundaries where the grid says: 4 min
        // and 5 min watchers both land on the 20-minute mark.
        val t = 19 * min + 30_000L
        assertEquals(30_000L, WatcherCadence.gridDelayMs(t, 4 * min))
        assertEquals(30_000L, WatcherCadence.gridDelayMs(t, 5 * min))
        // Quiet hours keep the re-check rhythm, off-grid.
        assertEquals(WatcherCadence.QUIET_POLL_MS, WatcherCadence.gridDelayFor(t, quiet = true, normalMs = 5 * min))
        assertEquals(30_000L, WatcherCadence.gridDelayFor(t, quiet = false, normalMs = 5 * min))
    }

    // -- Item 17: HTTP concurrency cap (SharedHttp) ------------------------------

    @Test
    fun perHostCapDropsToOneOnlyOnLowRam() {
        assertEquals(2, SharedHttp.MAX_REQUESTS)
        assertEquals(1, SharedHttp.maxRequestsPerHost(lowRam = true))
        assertEquals(5, SharedHttp.maxRequestsPerHost(lowRam = false))
    }

    // -- Item 23: HTTP cache age cap (HttpCachePolicy) ---------------------------

    @Test
    fun capMaxAgeCapsAndFillsIn() {
        val cap = HttpCachePolicy.MAX_AGE_SECONDS
        assertEquals(7L * 24 * 3600, cap)
        assertEquals("max-age=$cap", HttpCachePolicy.capMaxAge(null))
        assertEquals("max-age=$cap", HttpCachePolicy.capMaxAge("max-age=31536000"))
        assertEquals("max-age=60", HttpCachePolicy.capMaxAge("max-age=60"))
        assertEquals("public, max-age=$cap", HttpCachePolicy.capMaxAge("public"))
        assertEquals("public, max-age=$cap", HttpCachePolicy.capMaxAge("public, max-age=99999999"))
        assertEquals("no-store, max-age=$cap", HttpCachePolicy.capMaxAge("no-store"))
    }

    // -- Item 22: archive retention (ArchiveRetention) ---------------------------

    @Test
    fun retentionKeepsTheNewestThreeArchivesOnly() {
        fun e(name: String, t: Long) = ArchiveRetention.Entry(name, t)
        val entries = listOf(
            e("pre-update-backup-1.json", 100), e("pre-update-backup-2.json", 200),
            e("pre-update-backup-3.json", 300), e("pre-update-backup-4.json", 400),
            e("pre-update-backup-5.json", 500),
            // Never archives, however old: pairing/identity material
            // and unrelated files are untouchable.
            e("identity.json", 1), e("pairing.json", 2), e("sdk_token", 3), e("notes.txt", 4),
        )
        val doomed = ArchiveRetention.toDelete(entries, keep = 3) {
            it.startsWith("pre-update-backup-") && it.endsWith(".json")
        }
        assertEquals(listOf("pre-update-backup-2.json", "pre-update-backup-1.json"), doomed)
    }

    @Test
    fun retentionNeverDeletesTheNewestEvenAtKeepZero() {
        val entries = listOf(
            ArchiveRetention.Entry("a-1.zip", 100),
            ArchiveRetention.Entry("a-2.zip", 200),
        )
        val doomed = ArchiveRetention.toDelete(entries, keep = 0) { it.endsWith(".zip") }
        assertEquals(listOf("a-1.zip"), doomed)
        assertTrue(ArchiveRetention.toDelete(entries, keep = 3) { it.endsWith(".zip") }.isEmpty())
    }

    // -- Item 8: staging reuse decision (SttTransport) ----------------------------

    @Test
    fun stagingReuseOnlyWhenFreeAndFitting() {
        val cap = SttTransport.STAGING_CAPACITY_BYTES
        assertTrue(SttTransport.reuseStaging(cap, 32_000, inUse = false))
        assertTrue(SttTransport.reuseStaging(cap, cap, inUse = false))
        assertFalse(SttTransport.reuseStaging(cap, cap + 1, inUse = false))
        assertFalse(SttTransport.reuseStaging(cap, 32_000, inUse = true))
        assertFalse(SttTransport.reuseStaging(cap, 0, inUse = false))
    }
}
