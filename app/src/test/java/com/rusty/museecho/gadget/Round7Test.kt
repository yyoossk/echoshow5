package com.rusty.museecho.gadget

import com.rusty.museecho.integrations.WeatherNow
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-7 lightweighting: grammar cache, segment gate, adaptive note boundary, buffer pool, per-path threads, :stt idle priority, startup deferral, fixed phrases, HTTP cache policy, parsed weather, cache sub-caps, wake-model stamp, error-log buffering. */
class Round7Test {

    // -- Item 1: WakeGrammarCache -----------------------------------

    @Test
    fun grammarFingerprintCoversEntriesAndModel() {
        val a = WakeGrammarCache.fingerprint(listOf("ねえ ミューズ", "ストップ", "[unk]"), "stamp1")
        assertEquals(a, WakeGrammarCache.fingerprint(listOf("ねえ ミューズ", "ストップ", "[unk]"), "stamp1"))
        assertNotEquals(a, WakeGrammarCache.fingerprint(listOf("ねえ ミューズ", "[unk]"), "stamp1"))
        assertNotEquals(a, WakeGrammarCache.fingerprint(listOf("ねえ ミューズ", "ストップ", "[unk]"), "stamp2"))
    }

    @Test
    fun grammarCacheRoundTripsAndMissesCleanly() {
        val dir = Files.createTempDirectory("grammar").toFile()
        val fp = WakeGrammarCache.fingerprint(listOf("x"), "s")
        assertEquals(null, WakeGrammarCache.load(dir, fp))
        WakeGrammarCache.store(dir, fp, "[\"x\"]")
        assertEquals("[\"x\"]", WakeGrammarCache.load(dir, fp))
        assertEquals(null, WakeGrammarCache.load(dir, "different"))
        assertEquals(null, WakeGrammarCache.decode("junk without separator"))
        dir.deleteRecursively()
    }

    // -- Item 2: SpeechSegmentGate ----------------------------------

    private fun frame(tag: Byte) = ByteArray(4) { tag }

    @Test
    fun silenceNeverPassesTheSegmentGate() {
        val gate = SpeechSegmentGate()
        repeat(50) { assertTrue(gate.offer(0.0, 100.0, frame(1), 4).isEmpty()) }
        assertFalse(gate.open)
    }

    @Test
    fun aLoneLoudChunkNeverPasses() {
        val gate = SpeechSegmentGate()
        assertTrue(gate.offer(500.0, 100.0, frame(2), 4).isEmpty())
        assertFalse(gate.open)
    }

    @Test
    fun sustainedSpeechPassesWithPreRollPreserved() {
        val gate = SpeechSegmentGate()
        gate.offer(0.0, 100.0, frame(10), 4)
        gate.offer(0.0, 100.0, frame(11), 4)
        gate.offer(0.0, 100.0, frame(12), 4)
        assertTrue(gate.offer(500.0, 100.0, frame(20), 4).isEmpty()) // first loud: not yet sustained
        val flushed = gate.offer(500.0, 100.0, frame(21), 4)
        assertTrue(gate.open)
        assertEquals(5, flushed.size)
        assertEquals(10, flushed.first()[0].toInt()) // the pre-roll's first frame: the onset is not clipped
        assertEquals(21, flushed.last()[0].toInt())
        // Open: frames pass straight through, including the closing quiet tail.
        assertEquals(1, gate.offer(500.0, 100.0, frame(22), 4).size)
        repeat(SpeechSegmentGate.CLOSE_QUIET_FRAMES - 1) {
            assertEquals(1, gate.offer(0.0, 100.0, frame(30), 4).size)
        }
        gate.offer(0.0, 100.0, frame(31), 4)
        assertFalse(gate.open)
    }

    @Test
    fun segmentGateResetClosesAndDropsPreRoll() {
        val gate = SpeechSegmentGate()
        gate.offer(500.0, 100.0, frame(1), 4)
        gate.offer(500.0, 100.0, frame(2), 4)
        assertTrue(gate.open)
        gate.reset()
        assertFalse(gate.open)
        assertTrue(gate.offer(0.0, 100.0, frame(3), 4).isEmpty())
    }

    // -- Item 4: AdaptiveNoteThreshold -------------------------------

    @Test
    fun adaptiveThresholdDefaultsToRoundSix() {
        assertEquals(ShortNoteGate.THRESHOLD_BYTES, AdaptiveNoteThreshold().currentBytes())
        assertEquals(ShortNoteGate.THRESHOLD_BYTES, AdaptiveNoteThreshold.thresholdForRtf(AdaptiveNoteThreshold.REFERENCE_RTF))
    }

    @Test
    fun adaptiveThresholdLearnsFromRtfAndClamps() {
        val fast = AdaptiveNoteThreshold()
        fast.recordDecode(160_000, 500) // 5 s of audio decoded in 0.5 s: RTF 0.1
        assertEquals((AdaptiveNoteThreshold.MAX_SECONDS * 32_000).toInt(), fast.currentBytes())
        val slow = AdaptiveNoteThreshold()
        repeat(AdaptiveNoteThreshold.WINDOW) { slow.recordDecode(160_000, 10_000) } // RTF 2.0
        assertEquals((AdaptiveNoteThreshold.MIN_SECONDS * 32_000).toInt(), slow.currentBytes())
        // Junk samples teach nothing.
        val junk = AdaptiveNoteThreshold()
        junk.recordDecode(0, 100)
        junk.recordDecode(100, 0)
        assertEquals(ShortNoteGate.THRESHOLD_BYTES, junk.currentBytes())
    }

    @Test
    fun adaptiveThresholdPersistenceRoundTrips() {
        val a = AdaptiveNoteThreshold()
        a.recordDecode(160_000, 1_000)
        a.recordDecode(160_000, 1_500)
        val b = AdaptiveNoteThreshold()
        b.restore(AdaptiveNoteThreshold.parseSamples(AdaptiveNoteThreshold.encodeSamples(a.snapshot())))
        assertEquals(a.currentBytes(), b.currentBytes())
        assertEquals(emptyList<Double>(), AdaptiveNoteThreshold.parseSamples("junk,,"))
        assertEquals(listOf(0.5), AdaptiveNoteThreshold.parseSamples("0.5,junk"))
    }

    // -- Item 6: SttIdlePriority -------------------------------------

    @Test
    fun sttPriorityDropsOnlyWhenLongIdle() {
        assertEquals(SttIdlePriority.PRIORITY_DECODE, SttIdlePriority.priorityFor(decoding = true, idleMs = 999_999))
        assertEquals(SttIdlePriority.PRIORITY_DECODE, SttIdlePriority.priorityFor(decoding = false, idleMs = 0))
        assertEquals(SttIdlePriority.PRIORITY_IDLE, SttIdlePriority.priorityFor(decoding = false, idleMs = SttIdlePriority.IDLE_AFTER_MS))
    }

    // -- Item 7: BufferPool ------------------------------------------

    @Test
    fun bufferPoolReusesAndStaysBounded() {
        var made = 0
        val pool = BufferPool(2) { made++; ByteArray(8) }
        val a = pool.acquire()
        pool.release(a)
        assertSame(a, pool.acquire())
        assertEquals(1, pool.created)
        assertEquals(1, made)
        pool.acquire()
        assertEquals(2, pool.created)
        // Past capacity, acquire makes a throwaway (created does not
        // grow); the pool itself never holds more than capacity.
        val c = pool.acquire()
        assertEquals(2, pool.created)
        pool.release(c)
        assertTrue(pool.idleCount() <= 2)
    }

    // -- Item 9: FixedPhrases ----------------------------------------

    @Test
    fun fixedPhrasesAreExactMatchOnly() {
        assertTrue(FixedPhrases.isCacheable("三"))
        assertTrue(FixedPhrases.isCacheable("二"))
        assertTrue(FixedPhrases.isCacheable("一"))
        assertTrue(FixedPhrases.isCacheable(FixedPhrases.TEST_LINE))
        // Anything carrying user/arbitrary text is never cacheable.
        assertFalse(FixedPhrases.isCacheable("タイマー が終わりました"))
        assertFalse(FixedPhrases.isCacheable("三 "))
        assertFalse(FixedPhrases.isCacheable("三、二、一"))
        assertFalse(FixedPhrases.isCacheable(""))
        assertNotEquals(FixedPhrases.fileNameFor("三"), FixedPhrases.fileNameFor("二"))
        assertEquals(FixedPhrases.fileNameFor("三"), FixedPhrases.fileNameFor("三"))
    }

    // -- Item 10: HttpCachePolicy -------------------------------------

    @Test
    fun httpCacheExcludesCredentialsAndNonGets() {
        assertTrue(HttpCachePolicy.isCacheable("GET", hasAuthorization = false, queryParamNames = listOf("latitude", "longitude")))
        assertFalse(HttpCachePolicy.isCacheable("POST", hasAuthorization = false, queryParamNames = emptyList()))
        assertFalse(HttpCachePolicy.isCacheable("GET", hasAuthorization = true, queryParamNames = emptyList()))
        assertFalse(HttpCachePolicy.isCacheable("GET", hasAuthorization = false, queryParamNames = listOf("k")))
        assertFalse(HttpCachePolicy.isCacheable("GET", hasAuthorization = false, queryParamNames = listOf("token")))
        assertEquals(10L * 1024 * 1024, HttpCachePolicy.CACHE_BYTES)
    }

    // -- Item 11: ParsedWeatherStore ----------------------------------

    @Test
    fun parsedWeatherRoundTripsAndAges() {
        val w = WeatherNow(70, 82, 61, "Clear", atMs = 1_000_000L, tomorrowSummary = "Rain", windMph = 5)
        assertEquals(w, ParsedWeatherStore.decode(ParsedWeatherStore.encode(w)))
        assertEquals(null, ParsedWeatherStore.decode("not json"))
        assertEquals(null, ParsedWeatherStore.decode(null))
        assertFalse(ParsedWeatherStore.isStale(1_000_000L, 1_000_000L + ParsedWeatherStore.STALE_MS))
        assertTrue(ParsedWeatherStore.isStale(1_000_000L, 1_000_000L + ParsedWeatherStore.STALE_MS + 1))
        val dir = Files.createTempDirectory("weather").toFile()
        val file = File(dir, ParsedWeatherStore.FILE_NAME)
        ParsedWeatherStore.store(file, w)
        assertEquals(w, ParsedWeatherStore.load(file))
        dir.deleteRecursively()
    }

    // -- Item 21: StartupDeferral --------------------------------------

    @Test
    fun startupDeferralKeepsOnlyClockEssentialsOnFirstFrame() {
        assertTrue(StartupDeferral.isFirstFrame(StartupDeferral.Work.WAKE_LISTENER))
        assertTrue(StartupDeferral.isFirstFrame(StartupDeferral.Work.STATE_MIRRORS))
        assertTrue(StartupDeferral.isDeferred(StartupDeferral.Work.STAGING_SWEEP))
        assertTrue(StartupDeferral.isDeferred(StartupDeferral.Work.ERROR_PRUNE))
        assertTrue(StartupDeferral.isDeferred(StartupDeferral.Work.MODEL_CHECK))
        assertTrue(StartupDeferral.isDeferred(StartupDeferral.Work.WATCHERS))
    }

    // -- Item 24: WakeModel stamp ---------------------------------------

    @Test
    fun wakeModelStampValidatesAndInvalidates() {
        val dir = Files.createTempDirectory("wakemodel").toFile()
        File(dir, "am").mkdirs()
        File(dir, "graph").mkdirs()
        assertFalse(WakeModel.verifiedIn(dir))
        WakeModel.writeStamp(dir)
        assertTrue(WakeModel.verifiedIn(dir))
        // Replacing part of the model (a new file inside am changes
        // its stamp) invalidates the proof.
        Thread.sleep(10)
        File(dir, "am/new-file").writeText("changed")
        assertFalse(WakeModel.verifiedIn(dir))
        dir.deleteRecursively()
    }

    // -- Item 26: CacheCap sub-caps --------------------------------------

    @Test
    fun cacheSubCapsEvictPerCategory() {
        val now = 10L * 60 * 60_000L
        fun e(path: String, mb: Long, ageH: Long) = CacheCap.Entry(path, mb * 1024 * 1024, now - ageH * 3_600_000L)
        val entries = listOf(
            e("/cache/slide-copies/a.jpg", 60, 9),
            e("/cache/slide-copies/b.jpg", 60, 2),
            e("/cache/staging.bin", 60, 9),
            e("/cache/other.bin", 60, 2),
        )
        val out = CacheCap.evictionsSplit(
            entries, now,
            imageCapBytes = 100L * 1024 * 1024, otherCapBytes = 100L * 1024 * 1024,
        )
        // Each category sheds only its own oldest file to fit its sub-cap.
        assertEquals(setOf("/cache/slide-copies/a.jpg", "/cache/staging.bin"), out.toSet())
        assertEquals(CacheCap.CAP_BYTES, CacheCap.IMAGE_CAP_BYTES + CacheCap.OTHER_CAP_BYTES)
        assertEquals(CacheCap.Category.IMAGE, CacheCap.categoryOf("/x/slide-copies/y.jpg"))
        assertEquals(CacheCap.Category.OTHER, CacheCap.categoryOf("/x/model.part"))
    }

    // -- Item 29: RecognizerThreads ---------------------------------------

    @Test
    fun recognizerThreadsDifferPerPath() {
        assertEquals(4, RecognizerThreads.oneShot(8, 25))
        assertEquals(2, RecognizerThreads.oneShot(8, 5))
        assertTrue(RecognizerThreads.streaming(8) <= RecognizerThreads.STREAMING_MAX)
        assertTrue(RecognizerThreads.streaming(8) <= RecognizerThreads.oneShot(8, 25))
        assertEquals(RecognizerThreads.streaming(4), RecognizerThreads.forPath(4, 25, streaming = true))
        assertEquals(RecognizerThreads.oneShot(4, 25), RecognizerThreads.forPath(4, 25, streaming = false))
        // The thermal cap still applies on top (existing policy, unchanged).
        assertEquals(2, ThermalPolicy.threadCap(ThermalPolicy.STATUS_SEVERE, RecognizerThreads.oneShot(8, 25)))
    }

    // -- Item 30: ErrorLog buffering ---------------------------------------

    @Test
    fun errorLogBuffersUntilFlushPoint() {
        val file = Files.createTempFile("errors", ".json").toFile()
        file.delete()
        val log = ErrorLog(file)
        log.add("just a note")
        // Buffered: readable at once, not yet on disk.
        assertEquals(1, log.read().size)
        assertFalse(file.exists() && file.length() > 0)
        log.flush()
        assertTrue(file.length() > 0)
        assertEquals(1, ErrorLog(file).read().size)
        file.delete()
    }

    @Test
    fun errorLogFlushesImmediatelyOnSevere() {
        val file = Files.createTempFile("errors", ".json").toFile()
        file.delete()
        val log = ErrorLog(file)
        log.add("ダウンロードに失敗しました")
        // A failure entry is severe (see ErrorSeverity): it lands at once.
        assertTrue(file.length() > 0)
        assertEquals(1, ErrorLog(file).read().size)
        file.delete()
    }

    @Test
    fun errorLogFlushDecision() {
        val log = ErrorLog(Files.createTempFile("errors", ".json").toFile())
        assertFalse(log.shouldFlush(1, 0, severe = false))
        assertTrue(log.shouldFlush(ErrorLog.FLUSH_COUNT, 0, severe = false))
        assertTrue(log.shouldFlush(1, ErrorLog.FLUSH_MS, severe = false))
        assertTrue(log.shouldFlush(1, 0, severe = true))
        assertTrue(log.isSevere("x CRASH y"))
        assertFalse(log.isSevere("just a note"))
    }
}
