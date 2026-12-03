package com.rusty.museecho.gadget

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Round-9, item 19: the wake grammar's in-memory layer over the disk cache. */
class WakeGrammarCacheMemoryTest {
    @Test
    fun secondLoadIsServedFromMemoryAfterTheFileGoes() {
        val dir = Files.createTempDirectory("grammar-mem").toFile()
        val fp = "round9-memory-test-fp"
        WakeGrammarCache.store(dir, fp, "[\"memgrammar\"]")
        // The disk copy is gone; the memory layer still serves it.
        assertEquals(true, java.io.File(dir, WakeGrammarCache.FILE_NAME).delete())
        assertEquals("[\"memgrammar\"]", WakeGrammarCache.load(dir, fp))
        // clear() drops the memory layer too.
        WakeGrammarCache.clear(dir)
        assertNull(WakeGrammarCache.load(dir, fp))
        dir.deleteRecursively()
    }

    @Test
    fun fileOnlyEntryIsLoadedAndThenMemorised() {
        val dir = Files.createTempDirectory("grammar-mem2").toFile()
        val fp = "round9-file-first-fp"
        // Write a cache file directly (as a previous process would).
        java.io.File(dir, WakeGrammarCache.FILE_NAME)
            .writeText(WakeGrammarCache.encode(fp, "[\"fromfile\"]"))
        assertEquals("[\"fromfile\"]", WakeGrammarCache.load(dir, fp))
        java.io.File(dir, WakeGrammarCache.FILE_NAME).delete()
        assertEquals("[\"fromfile\"]", WakeGrammarCache.load(dir, fp))
        WakeGrammarCache.clear(dir)
        dir.deleteRecursively()
    }
}
