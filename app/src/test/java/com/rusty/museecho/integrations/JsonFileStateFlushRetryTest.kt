package com.rusty.museecho.integrations

import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * A flush whose write cannot land (here the target path is a
 * directory, so the tmp file's rename onto it fails) must keep the
 * update pending: the next flush retries it. Before the fix,
 * flush() cleared its dirty flag before writing, so a failed flush
 * dropped the update permanently — no later flush would ever write
 * it, and the store stayed stale on disk.
 */
class JsonFileStateFlushRetryTest {

    @Test
    fun aFailedFlushKeepsTheUpdatePendingForTheNextOne() {
        val dir = Files.createTempDirectory("jfs-retry").toFile()
        val file = File(dir, "store.json")
        // A directory where the store file belongs: reads fail (the
        // store loads its default) and the flush's rename fails too.
        check(file.mkdir())
        val s = JsonFileState(file, String.serializer(), "default")
        s.update { "one" }
        s.flush()
        assertFalse(file.isFile)

        // The obstruction goes away; the SAME update must still land
        // on a later flush, with no new update in between.
        check(file.delete())
        s.flush()
        assertEquals("\"one\"", file.readText())
    }
}
