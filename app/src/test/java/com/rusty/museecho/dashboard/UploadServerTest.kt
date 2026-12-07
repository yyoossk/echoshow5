package com.rusty.museecho.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Round 85: the phone-track store. Track ids are plain file names in
 * the tracks dir ("<millis>_<original name>"); an original name may
 * legitimately contain consecutive dots ("God knows....mp3"). The
 * store's guards must refuse path traversal without refusing such
 * names — the shipped ".." substring check refused them, which made
 * the track unplayable (the /f/ handler answered 404) and its delete
 * silently fail (the entry resurrected on the next merge, and
 * sending the file again produced a duplicate list entry).
 */
class UploadServerTest {

    private fun tempDir(): File = Files.createTempDirectory("upload-server").toFile()

    private fun server(dir: File) = UploadServer(0, "tok", dir)

    @Test
    fun deleteTrackRemovesAFileWhoseNameContainsConsecutiveDots() {
        val dir = tempDir()
        val id = "1700000002000_God knows....mp3"
        File(dir, id).writeBytes(byteArrayOf(1, 2, 3))
        val srv = server(dir)
        assertTrue(srv.deleteTrack(id))
        assertFalse(File(dir, id).exists())
        assertTrue(srv.listTracks().isEmpty())
    }

    @Test
    fun deleteTrackRefusesTraversalIdsAndLeavesOutsideFilesAlone() {
        val dir = tempDir()
        val outside = File(dir.parentFile, "outside-r85.mp3")
        outside.writeBytes(byteArrayOf(9))
        try {
            val srv = server(dir)
            assertFalse(srv.deleteTrack("../outside-r85.mp3"))
            assertFalse(srv.deleteTrack("a/b.mp3"))
            assertFalse(srv.deleteTrack(".."))
            assertFalse(srv.deleteTrack("."))
            assertFalse(srv.deleteTrack(""))
            assertFalse(srv.deleteTrack(null))
            assertTrue(outside.exists())
        } finally {
            outside.delete()
        }
    }

    @Test
    fun trackFileResolvesPlainNamesAndRefusesTraversal() {
        val dir = tempDir()
        val id = "1700000002000_God knows....mp3"
        File(dir, id).writeBytes(byteArrayOf(1))
        assertEquals(File(dir, id), UploadServer.trackFile(dir, id))
        assertEquals(File(dir, "plain.mp3"), UploadServer.trackFile(dir, "plain.mp3"))
        assertEquals(null, UploadServer.trackFile(dir, "../outside.mp3"))
        assertEquals(null, UploadServer.trackFile(dir, "a/b.mp3"))
        assertEquals(null, UploadServer.trackFile(dir, "a\\b.mp3"))
        assertEquals(null, UploadServer.trackFile(dir, ".."))
        assertEquals(null, UploadServer.trackFile(dir, "."))
        assertEquals(null, UploadServer.trackFile(dir, ""))
        assertEquals(null, UploadServer.trackFile(dir, null))
    }

    @Test
    fun tracksJsonListsConsecutiveDotNames() {
        val dir = tempDir()
        val id = "1700000002000_God knows....mp3"
        File(dir, id).writeBytes(byteArrayOf(1))
        val json = server(dir).tracksJson()
        assertTrue(json.contains("\"id\":\"$id\""))
        assertTrue(json.contains("\"name\":\"God knows....mp3\""))
        assertEquals(1, server(dir).listTracks().size)
    }
}
