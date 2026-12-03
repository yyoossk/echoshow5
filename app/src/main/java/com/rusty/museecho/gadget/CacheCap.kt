package com.rusty.museecho.gadget

import java.io.File

/**
 * An overall size cap for the app's cache directory (round-5
 * lightweighting). Individual caches had their own discipline — the
 * image cache is byte-bounded in memory, the :stt staging files are
 * swept when stale, the slideshow's downscaled copies (also this
 * round) live here — but nothing bounded the directory as a whole:
 * resumable download parts, staging leftovers and copies could in
 * principle accumulate past any one feature's view.
 *
 * The sweep is conservative on purpose. It only runs over the cap,
 * it only ever deletes files at least [MIN_AGE_MS] old (a live
 * download's parts or a note being staged are minutes old at most,
 * and are untouchable), and it deletes oldest-first, stopping as
 * soon as the total is back under the cap. The eviction choice is
 * pure ([evictions]) so the policy is unit-testable; [sweep] is the
 * thin filesystem walk that feeds it, run from the housekeeping loop.
 */
object CacheCap {
    /** Total cache budget: the SenseVoice staged download alone is ~239 MB at its peak. */
    const val CAP_BYTES = 512L * 1024 * 1024

    /**
     * Sub-caps (round-7 lightweighting, item 26): the total stays
     * [CAP_BYTES], but images and everything else now each get half,
     * so a flood of slideshow copies can no longer evict the model
     * staging (or the other way round). [sweep] applies
     * [evictionsSplit]; the plain [evictions] total-cap policy is
     * unchanged for its existing callers/tests.
     */
    const val IMAGE_CAP_BYTES = CAP_BYTES / 2
    const val OTHER_CAP_BYTES = CAP_BYTES - IMAGE_CAP_BYTES

    enum class Category { IMAGE, OTHER }

    /** Which sub-cap a cache path belongs to: the slideshow copies and the decoded-image staging are images. */
    fun categoryOf(path: String): Category = when {
        path.contains(SlideCopies.DIR_NAME) || path.contains("/images/") || path.contains("fixed-phrases") -> Category.IMAGE
        path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") || path.endsWith(".webp") -> Category.IMAGE
        else -> Category.OTHER
    }

    /**
     * Evictions under the sub-caps: each category is brought under
     * its own cap (oldest first, same [MIN_AGE_MS] protection as
     * [evictions]), and if the total still exceeds [capBytes]
     * afterwards, the plain total-cap policy runs over what remains.
     */
    fun evictionsSplit(
        entries: List<Entry>,
        nowMs: Long,
        imageCapBytes: Long = IMAGE_CAP_BYTES,
        otherCapBytes: Long = OTHER_CAP_BYTES,
        capBytes: Long = CAP_BYTES,
    ): List<String> {
        val out = mutableListOf<String>()
        val gone = mutableSetOf<String>()
        for ((category, cap) in listOf(Category.IMAGE to imageCapBytes, Category.OTHER to otherCapBytes)) {
            val sub = entries.filter { categoryOf(it.path) == category }
            for (path in evictions(sub, nowMs, cap)) {
                out += path
                gone += path
            }
        }
        val rest = entries.filter { it.path !in gone }
        for (path in evictions(rest, nowMs, capBytes)) out += path
        return out
    }

    /** Nothing younger than this is ever evicted: in-flight work is untouchable. */
    const val MIN_AGE_MS = 60L * 60_000L

    /** One cache file's facts, as the policy sees them. */
    data class Entry(val path: String, val sizeBytes: Long, val modifiedMs: Long)

    /**
     * Which of [entries] to delete so the total fits [capBytes]:
     * none while the total is under the cap; otherwise the oldest
     * entries first (never one younger than [MIN_AGE_MS] at [nowMs]),
     * stopping as soon as the remainder fits. If even deleting every
     * eligible file cannot reach the cap, all eligible files go —
     * the young remainder is what it is.
     */
    fun evictions(entries: List<Entry>, nowMs: Long, capBytes: Long = CAP_BYTES): List<String> {
        var total = entries.sumOf { it.sizeBytes }
        if (total <= capBytes) return emptyList()
        val out = mutableListOf<String>()
        for (e in entries.sortedBy { it.modifiedMs }) {
            if (total <= capBytes) break
            if (nowMs - e.modifiedMs < MIN_AGE_MS) continue
            out += e.path
            total -= e.sizeBytes
        }
        return out
    }

    /**
     * Walk [cacheDir] (recursively; the slideshow copies live in a
     * subfolder) and delete what [evictions] chooses. Returns the
     * bytes freed. Best-effort throughout: a file that won't delete
     * is left for the next pass.
     */
    fun sweep(cacheDir: File, nowMs: Long): Long {
        val files = mutableListOf<File>()
        runCatching {
            cacheDir.walkTopDown().forEach { f -> if (f.isFile) files += f }
        }
        if (files.isEmpty()) return 0L
        val entries = files.map { Entry(it.absolutePath, it.length(), it.lastModified()) }
        var freed = 0L
        for (path in evictionsSplit(entries, nowMs)) {
            val f = File(path)
            val size = f.length()
            if (runCatching { f.delete() }.getOrDefault(false)) freed += size
        }
        return freed
    }
}
