package com.rusty.museecho.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.sin

/**
 * The looping alarm sound. First choice is the system alarm tone
 * (RingtoneManager TYPE_ALARM); if the device has none, the ringtone
 * and notification tones are tried in turn, and if there is no tone
 * at all a synthesized beep loop plays instead — an alarm that makes
 * no noise is worse than an ugly one. Everything loops until
 * [stop] (the page's とめる button, via [AlarmBridge.stopRinging]).
 */
object AlarmSound {
    private var player: MediaPlayer? = null
    private var beep: BeepLoop? = null

    @Synchronized
    fun start(context: Context) {
        stopLocked()
        // Round 76: a chosen music file plays instead of the tone
        // when it is still there; a missing or unplayable file
        // falls through to the ringtone chain below, automatically.
        val fileId = AlarmStore.loadSoundFileId(context)
        if (fileId != null) {
            val file = AlarmSoundFiles.playable(context, fileId)
            if (file != null && tryPlay { mp -> mp.setDataSource(file.absolutePath) }) return
        }
        val uri = alarmUri()
        if (uri != null) {
            val app = context.applicationContext
            if (tryPlay { mp -> mp.setDataSource(app, uri) }) return
        }
        beep = BeepLoop().also { it.start() }
    }

    /** One looping MediaPlayer attempt; false when anything fails. */
    private fun tryPlay(setSource: (MediaPlayer) -> Unit): Boolean {
        val mp = MediaPlayer()
        val started = runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            setSource(mp)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            true
        }.getOrDefault(false)
        if (started) {
            player = mp
        } else {
            runCatching { mp.release() }
        }
        return started
    }

    @Synchronized
    fun stop() = stopLocked()

    private fun stopLocked() {
        player?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        player = null
        beep?.stop()
        beep = null
    }

    private fun alarmUri(): Uri? =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    /** A generated 880 Hz beep every 1.2 s — the no-tone fallback. */
    private class BeepLoop {
        private val handler = Handler(Looper.getMainLooper())

        @Volatile
        private var running = false

        private val tick = object : Runnable {
            override fun run() {
                if (!running) return
                beepOnce()
                handler.postDelayed(this, 1200)
            }
        }

        fun start() {
            running = true
            handler.post(tick)
        }

        fun stop() {
            running = false
            handler.removeCallbacks(tick)
        }

        private fun beepOnce() {
            runCatching {
                val rate = 44100
                val frames = rate * 2 / 5 // 0.4 s
                val buf = ShortArray(frames)
                for (i in 0 until frames) {
                    // Short fade in/out so the beep doesn't click.
                    val env = minOf(1.0, i / 800.0, (frames - i) / 800.0)
                    buf[i] = (sin(2 * PI * 880 * i / rate) * 0.5 * env * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(buf.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, buf.size)
                track.play()
                handler.postDelayed({ runCatching { track.release() } }, 600)
            }
        }
    }
}
