package com.rusty.museecho.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Round 76: the alarm sound picker reads the same folder the music
 * screen plays from, and a chosen file that has vanished resolves
 * to null — the fire-time fallback to the ringtone.
 */
class AlarmSoundFilesTest {

    private fun tempDir(): File = Files.createTempDirectory("alarm-sounds").toFile()

    @Test
    fun listShowsFilesWithDisplayNamesSorted() {
        val dir = tempDir()
        File(dir, "1700000000000_B Song.mp3").writeBytes(byteArrayOf(1))
        File(dir, "1699999999999_A Song.mp3").writeBytes(byteArrayOf(1))
        File(dir, "plain.flac").writeBytes(byteArrayOf(1))
        File(dir, "subdir").mkdir()
        val entries = AlarmSoundFiles.list(dir)
        assertEquals(
            listOf("1699999999999_A Song.mp3", "1700000000000_B Song.mp3", "plain.flac"),
            entries.map { it.id },
        )
        assertEquals(listOf("A Song.mp3", "B Song.mp3", "plain.flac"), entries.map { it.name })
    }

    @Test
    fun listOfMissingDirIsEmpty() {
        assertTrue(AlarmSoundFiles.list(File("/nonexistent-dir-r76")).isEmpty())
    }

    @Test
    fun playableReturnsTheFileWhenItExists() {
        val dir = tempDir()
        File(dir, "song.mp3").writeBytes(byteArrayOf(1))
        assertEquals("song.mp3", AlarmSoundFiles.playable(dir, "song.mp3")?.name)
    }

    @Test
    fun playableIsNullForAMissingFileSoTheRingtoneFallbackApplies() {
        val dir = tempDir()
        assertNull(AlarmSoundFiles.playable(dir, "gone.mp3"))
    }

    @Test
    fun playableReturnsAFileWhoseNameContainsConsecutiveDots() {
        /* round 85: alarm-sound ids are phone-track ids; a name like
           "God knows....mp3" must resolve here exactly like it does
           for music playback (the shared UploadServer.trackFile). */
        val dir = tempDir()
        File(dir, "1700000002000_God knows....mp3").writeBytes(byteArrayOf(1))
        assertEquals(
            "1700000002000_God knows....mp3",
            AlarmSoundFiles.playable(dir, "1700000002000_God knows....mp3")?.name,
        )
    }

    @Test
    fun playableRefusesPathLikeIds() {
        val dir = tempDir()
        File(dir, "song.mp3").writeBytes(byteArrayOf(1))
        assertNull(AlarmSoundFiles.playable(dir, "../song.mp3"))
        assertNull(AlarmSoundFiles.playable(dir, "a/b.mp3"))
        assertNull(AlarmSoundFiles.playable(dir, ""))
    }
}
