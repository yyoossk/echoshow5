package com.rusty.museecho.gadget

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-12 lightweighting, native items (Muse Home tree). */
class Round12Test {

    // -- Item 9: grammar variant precompilation ---------------------

    private fun variants(
        stamp: String,
        phrases: List<List<String>>,
    ): List<Pair<String, () -> String>> =
        (0..2).map { mode ->
            val entries = WakeWord.entriesForMode(mode, phrases, WakeWord.Sensitivity.HIGH)
            WakeGrammarCache.fingerprint(entries, stamp) to
                { entries.joinToString(",", "[", "]") }
        }

    @Test
    fun allGrammarVariantsPresentAfterWordSetChange() {
        val dir = Files.createTempDirectory("grammar-r12").toFile()
        val stamp = "r12-stamp-a"
        val phrases = listOf(listOf("ねえ", "ミューズ"))
        val vs = variants(stamp, phrases)
        // Three distinct variants, three distinct fingerprints.
        assertEquals(3, vs.map { it.first }.distinct().size)
        assertEquals(3, WakeGrammarCache.precompile(dir, vs))
        // Every variant is now a cache hit.
        for ((fp, _) in vs) {
            assertTrue(WakeGrammarCache.load(dir, fp) != null)
        }
        WakeGrammarCache.clear(dir)
        dir.deleteRecursively()
    }

    @Test
    fun switchingVariantsAfterPrecompileDoesNotRecompile() {
        val dir = Files.createTempDirectory("grammar-r12b").toFile()
        val stamp = "r12-stamp-b"
        val phrases = listOf(listOf("おい", "ミューズ"))
        val vs = variants(stamp, phrases)
        assertEquals(3, WakeGrammarCache.precompile(dir, vs))
        // A playback / quiet-hours flip is a getOrBuild per mode:
        // after the precompile none of them builds anything.
        var builds = 0
        for ((fp, build) in vs) {
            val (_, built) = WakeGrammarCache.getOrBuild(dir, fp) { builds++; build() }
            assertEquals(false, built)
        }
        assertEquals(0, builds)
        // A word-set change produces new fingerprints for the two
        // phrase-bearing variants, whose variants the next precompile
        // builds (invalidation intact). The stop-only variant contains
        // no wake phrases, so its fingerprint is unchanged by a word-set
        // change and it is correctly served from the cache: 2 builds.
        val changed = variants(stamp, listOf(listOf("ねえ", "ミューズ")))
        assertEquals(2, WakeGrammarCache.precompile(dir, changed))
        WakeGrammarCache.clear(dir)
        dir.deleteRecursively()
    }

    @Test
    fun grammarVariantShapesAreThePreRound12Ones() {
        val phrases = listOf(listOf("ねえ", "ミューズ"))
        val full = WakeWord.entriesForMode(0, phrases, WakeWord.Sensitivity.HIGH)
        val narrowed = WakeWord.entriesForMode(1, phrases, WakeWord.Sensitivity.HIGH)
        val stopOnly = WakeWord.entriesForMode(2, phrases, WakeWord.Sensitivity.HIGH)
        // Full == the old grammarEntriesMulti default; narrowed drops distractors; stop-only is the stop family + [unk].
        assertEquals(WakeWord.grammarEntriesMulti(phrases, WakeWord.Sensitivity.HIGH), full)
        assertEquals(
            WakeWord.grammarEntriesMulti(phrases, WakeWord.Sensitivity.HIGH, includeDistractors = false),
            narrowed,
        )
        assertEquals((WakeWord.STOP_FAMILY + "[unk]").distinct(), stopOnly)
        assertTrue(full.size > narrowed.size)
    }
}
