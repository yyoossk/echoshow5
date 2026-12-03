package com.rusty.museecho.gadget

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import java.io.File
import java.security.MessageDigest

/**
 * Round-7 lightweighting (item 9): a speech cache for FIXED
 * phrases only. A handful of announcements are the exact same
 * string every time — the timer countdown's numbers, the voice
 * test line — and the system TTS engine re-synthesises them from
 * scratch on every use. Those, and only those, may be cached:
 * the first time one is spoken it is also synthesised to a cache
 * file (system TTS `synthesizeToFile`); later uses play the file
 * instead of waking the engine. ANY failure — no cached file yet,
 * a synthesis error, a player error — falls back to live TTS, so
 * a phrase is never lost to the cache.
 *
 * The allowlist is EXACT-MATCH on the cleaned spoken text
 * ([isCacheable]): a timer's "〜が終わりました" line carries a
 * user-chosen label and is NOT in it, and conversation replies are
 * never in it — arbitrary text can never enter this cache. The
 * allowlist is pure and unit-tested; the player is best-effort.
 */
object FixedPhrases {
    /** The voice-test line (GadgetService.testSpeak): a constant string by construction. */
    const val TEST_LINE = "こんにちは。ミューズです。この声と速さで読み上げます。"

    /** Every fixed phrase that may be cached: the countdown numbers and the test line. */
    val ALLOWLIST: Set<String> = setOf("三", "二", "一", TEST_LINE)

    /** Exact match only — a longer string that merely contains a fixed phrase is not cacheable. */
    fun isCacheable(spokenText: String): Boolean = spokenText in ALLOWLIST

    /** The cache file name for a phrase: a hash, so no phrase text ever names a file. */
    fun fileNameFor(spokenText: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(spokenText.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24) + ".wav"
    }

    /** The cache file for [spokenText] under [cacheDir] (whether or not it exists yet). */
    fun fileFor(cacheDir: File, spokenText: String): File =
        File(File(cacheDir, DIR_NAME), fileNameFor(spokenText))

    /** The existing, non-empty cache file for [spokenText], or null. */
    fun cachedFile(cacheDir: File, spokenText: String): File? =
        fileFor(cacheDir, spokenText).takeIf { it.isFile && it.length() > 0L }

    const val DIR_NAME = "fixed-phrases"
}

/**
 * Plays cached fixed phrases and records new ones. Owned by
 * [Speaker]; every method is best-effort and reports through its
 * callbacks so the caller can fall back to live TTS.
 */
class FixedPhrasePlayer(context: Context) {
    private val cacheDir: File = context.applicationContext.cacheDir

    /** A MediaPlayer currently playing a cached phrase, if any. */
    private var player: MediaPlayer? = null

    /**
     * Play [text]'s cached file. Returns true when playback
     * started; false when there is no usable file (the caller
     * speaks live instead, and may then call [synthesize]).
     * [onDone] fires when playback finishes or fails.
     */
    fun play(text: String, onDone: () -> Unit): Boolean {
        val file = FixedPhrases.cachedFile(cacheDir, text) ?: return false
        stop()
        return runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener { stop(); onDone() }
            mp.setOnErrorListener { _, _, _ -> stop(); onDone(); true }
            mp.prepare()
            mp.start()
            player = mp
            true
        }.getOrDefault(false)
    }

    /**
     * Synthesise [text] to its cache file with [tts] (the speaker's
     * own engine, already configured). Fire-and-forget: the file
     * simply exists (or not) next time [play] is asked.
     */
    fun synthesize(tts: TextToSpeech, text: String) {
        if (!FixedPhrases.isCacheable(text)) return
        if (FixedPhrases.cachedFile(cacheDir, text) != null) return
        runCatching {
            val file = FixedPhrases.fileFor(cacheDir, text)
            file.parentFile?.mkdirs()
            tts.synthesizeToFile(text, null, file, "fixed-phrase-${FixedPhrases.fileNameFor(text)}")
        }
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }
}
