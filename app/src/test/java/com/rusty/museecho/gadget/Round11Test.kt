package com.rusty.museecho.gadget

import com.rusty.museecho.integrations.Exchange
import com.rusty.museecho.integrations.HistoryDisplay
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-11 lightweighting: wake power mode, history display strings, watcher gate, host warming, copy quality, store parallelism. */
class Round11Test {

    // Item 4: the wake path's performance mode.
    @Test
    fun wakePerformanceModeIsPowerSavingFromApi28() {
        assertEquals(2, MicInput.WAKE_PERFORMANCE_MODE) // AudioRecord.PERFORMANCE_MODE_POWER_SAVING
        assertEquals(MicInput.WAKE_PERFORMANCE_MODE, MicInput.wakePerformanceMode(28))
        assertEquals(MicInput.WAKE_PERFORMANCE_MODE, MicInput.wakePerformanceMode(35))
        assertNull(MicInput.wakePerformanceMode(27))
        assertNull(MicInput.wakePerformanceMode(26))
    }

    // Item 8: display strings are stamped at add time and match the panel's formats.
    @Test
    fun historyDisplayStampsLabels() {
        // 2026-12-04 09:05 JST — the exact instant matters less than
        // that the stamped strings are the panel's own formats.
        val at = java.util.GregorianCalendar(2026, 11, 4, 9, 5).timeInMillis
        val e = HistoryDisplay.stamped(Exchange(at, "天気は", "晴れです"))
        assertTrue(e.dayLabel.isNotEmpty())
        assertTrue(e.timeLabel.isNotEmpty())
        assertEquals(HistoryDisplay.dayLabel(at), e.dayLabel)
        assertEquals(HistoryDisplay.timeLabel(at), e.timeLabel)
        assertTrue(e.timeLabel.matches(Regex("""\d{1,2}:\d{2}""")))
        // Idempotent: an already-stamped entry is returned unchanged.
        assertEquals(e, HistoryDisplay.stamped(e))
    }

    // Item 8: a pre-round-11 stored entry (no display fields) still
    // loads, and its labels compute on the spot, identically.
    @Test
    fun historyOldEntriesLoadWithoutDisplayFields() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = """[{"at":1764810300000,"heard":"hi","reply":"hello","source":null}]"""
        val decoded = json.decodeFromString(ListSerializer(Exchange.serializer()), old)
        assertEquals(1, decoded.size)
        assertEquals("", decoded[0].dayLabel)
        assertEquals("", decoded[0].timeLabel)
        assertEquals(HistoryDisplay.dayLabel(decoded[0].at), HistoryDisplay.displayDay(decoded[0]))
        assertEquals(HistoryDisplay.timeLabel(decoded[0].at), HistoryDisplay.displayTime(decoded[0]))
        // And a stamped entry round-trips its strings.
        val stamped = HistoryDisplay.stamped(decoded[0])
        val roundTrip = json.decodeFromString(
            ListSerializer(Exchange.serializer()),
            json.encodeToString(ListSerializer(Exchange.serializer()), listOf(stamped)),
        )
        assertEquals(stamped.dayLabel, roundTrip[0].dayLabel)
        assertEquals(stamped.timeLabel, roundTrip[0].timeLabel)
    }

    // Item 18: the watcher first-check gate.
    @Test
    fun watcherStartGateRemainder() {
        assertEquals(WatcherStartGate.FIRST_CHECK_DELAY_MS, WatcherStartGate.remainingMs(1_000L, 1_000L))
        assertEquals(2_000L, WatcherStartGate.remainingMs(1_000L, 1_000L + WatcherStartGate.FIRST_CHECK_DELAY_MS - 2_000L))
        assertEquals(0L, WatcherStartGate.remainingMs(1_000L, 1_000L + WatcherStartGate.FIRST_CHECK_DELAY_MS))
        assertEquals(0L, WatcherStartGate.remainingMs(1_000L, 1_000L + 60_000L))
        // Bounded: a few seconds, never a minute.
        assertTrue(WatcherStartGate.FIRST_CHECK_DELAY_MS in 1_000L..10_000L)
    }

    // Item 10: the update host is the GitHub API host.
    @Test
    fun hostWarmerUpdateHost() {
        assertEquals("api.github.com", HostWarmer.UPDATE_HOST)
        assertNotEquals(HostWarmer.UPDATE_HOST, FetchCadence.WEATHER_HOST)
    }

    // Item 16: the display-copy quality took exactly one notch down from 82.
    @Test
    fun slideCopyQualityIsOneNotchDown() {
        assertEquals(78, SlideCopies.QUALITY)
    }

    // Item 6: store/copy parallelism is capped at 2.
    @Test
    fun storeDispatcherParallelismIsTwo() {
        assertEquals(2, StoreDispatchers.PARALLELISM)
    }
}
