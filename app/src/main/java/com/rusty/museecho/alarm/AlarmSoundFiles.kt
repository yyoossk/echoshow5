package com.rusty.museecho.alarm

import android.content.Context
import com.rusty.museecho.dashboard.PhoneUpload
import com.rusty.museecho.dashboard.UploadServer
import java.io.File

/**
 * The music files the alarm sound picker offers (round 76): exactly
 * the files the music screen lists and plays — the contents of the
 * phone-tracks folder, with the same id (the file name) and the
 * same display name ([UploadServer.displayName]) the music side
 * uses. No separate library is kept for the alarm.
 */
object AlarmSoundFiles {
    data class Entry(val id: String, val name: String)

    /** Every regular file in [dir], sorted by id like the track list. */
    fun list(dir: File): List<Entry> =
        (dir.listFiles() ?: emptyArray())
            .filter { it.isFile }
            .map { Entry(it.name, UploadServer.displayName(it.name)) }
            .sortedBy { it.id }

    /**
     * The file for [id] when it is still there and playable, else
     * null (the caller falls back to the ringtone). Uses the track
     * store's own resolver ([UploadServer.trackFile]): alarm-sound
     * ids are phone-track ids, so a track whose name contains
     * consecutive dots must resolve here exactly like it does for
     * music playback (round 85).
     */
    fun playable(dir: File, id: String): File? {
        val f = UploadServer.trackFile(dir, id) ?: return null
        return if (f.isFile) f else null
    }

    fun list(context: Context): List<Entry> = list(PhoneUpload.tracksDir(context))

    fun playable(context: Context, id: String): File? = playable(PhoneUpload.tracksDir(context), id)
}
