package com.rusty.museecho.integrations

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round-9, item 20: the per-entry encode cache must produce
 * byte-identical output to the whole-list encode it replaces —
 * including quotes, unicode and escapes — or the wiring would
 * have been reverted instead of shipped.
 */
class EntryEncoderTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun historyEncodingIsByteIdentical() {
        val entries = listOf(
            Exchange(1L, "聞いた \"言葉\" \\ 改行\nタブ\t", "返事 🎵 é", "voice"),
            Exchange(2L, "", "", null),
            Exchange(3L, "plain", "reply", "text"),
        )
        val encoder = EntryEncoder<Exchange> { e -> json.encodeToString(Exchange.serializer(), e) }
        val expected = json.encodeToString(ListSerializer(Exchange.serializer()), entries)
        assertEquals(expected, encoder.encodeList(entries))
        assertEquals(3, encoder.encodeCount())
        // Second encode of the same list: all cache hits.
        assertEquals(expected, encoder.encodeList(entries))
        assertEquals(3, encoder.encodeCount())
        // One changed entry: exactly one new encode.
        val changed = entries + Exchange(4L, "new", "entry", null)
        assertEquals(
            json.encodeToString(ListSerializer(Exchange.serializer()), changed),
            encoder.encodeList(changed),
        )
        assertEquals(4, encoder.encodeCount())
    }

    @Test
    fun quickActionEncodingIsByteIdentical() {
        val entries = listOf(
            QuickAction("おやすみ", "プロンプト \"quoted\" 🎵"),
            QuickAction("label", "prompt"),
        )
        val encoder = EntryEncoder<QuickAction> { q -> json.encodeToString(QuickAction.serializer(), q) }
        assertEquals(
            json.encodeToString(ListSerializer(QuickAction.serializer()), entries),
            encoder.encodeList(entries),
        )
    }

    @Test
    fun emptyListEncodesAsEmptyArray() {
        val encoder = EntryEncoder<Exchange> { e -> json.encodeToString(Exchange.serializer(), e) }
        assertEquals("[]", encoder.encodeList(emptyList()))
        assertEquals(
            json.encodeToString(ListSerializer(Exchange.serializer()), emptyList()),
            encoder.encodeList(emptyList()),
        )
    }
}
