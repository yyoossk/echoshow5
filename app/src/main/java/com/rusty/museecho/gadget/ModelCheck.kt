package com.rusty.museecho.gadget

/**
 * A light integrity check for the downloaded models (the wake-word model
 * and the built-in voice pack), run at startup: not a hash verification —
 * the downloads already verify themselves — just "is everything that
 * should be in the folder actually there". A folder that was never
 * downloaded is not corrupt, just absent; a folder with some parts
 * missing is a broken install the user should be told to redo. Pure
 * logic, unit-tested.
 */
object ModelCheck {
    /** The names in [required] that are not among [present]. */
    fun missing(present: Collection<String>, required: List<String>): List<String> =
        required.filter { it !in present }

    /** Something is there, but not everything: a partial or broken install. */
    fun isCorrupt(present: Collection<String>, required: List<String>): Boolean =
        present.isNotEmpty() && missing(present, required).isNotEmpty()

    /**
     * A cheap fingerprint of a model's on-disk state — each part's
     * (name, length, last-modified), with -1 for an absent part —
     * used to skip the startup scan when nothing it reads has
     * changed (round-5 lightweighting). Any install, replacement or
     * truncation of a part changes the fingerprint; the scan itself
     * stays the authority on corruption.
     */
    fun fingerprint(parts: List<Triple<String, Long, Long>>): String =
        parts.sortedBy { it.first }
            .joinToString("|") { (name, length, mtime) -> "$name:$length:$mtime" }

    // -- Partial verification (round-10 lightweighting, item 7) ----------------
    //
    // A full SHA-256 of the 239 MB SenseVoice model is the right
    // check right after a download and when a stamp is first
    // created — but as the recurring "is the installed model still
    // intact" check it reads the whole file every time. The partial
    // check hashes only the head and tail chunks ([CHUNK_BYTES]
    // each, or the whole file when it is smaller than two chunks):
    // a truncated, replaced or bit-rotted file changes its size or
    // one of the two chunk hashes with overwhelming probability,
    // at ~1/100th of the read cost.
    //
    // The verdict flow is deliberately conservative:
    //  - a partial MATCH lets the model be used;
    //  - a partial MISMATCH never declares corruption by itself —
    //    it escalates to the full hash ([Verdict.NEEDS_FULL]), and
    //    only the full hash's verdict deletes or re-downloads;
    //  - a stamp in an older/unknown format is neither a match nor
    //    a mismatch: it also escalates to one full check
    //    ([Verdict.NEEDS_FULL]), after which a current-format stamp
    //    is written. An old stamp can therefore never produce a
    //    false corruption verdict.

    /** Bytes hashed at each end of a file by the partial check (1 MiB). */
    const val CHUNK_BYTES = 1024 * 1024

    /** Prefix of the current (v2) stamp format; anything else is a legacy stamp. */
    const val STAMP_V2_PREFIX = "v2:"

    /** What a verification pass concluded (see the section doc). */
    enum class Verdict { MATCH, NEEDS_FULL }

    /**
     * The byte ranges the partial check hashes for a file of
     * [fileSize] bytes: (offset, length) pairs — head then tail,
     * merged into one whole-file range when the file fits in two
     * chunks. Pure, so the chunking is unit-tested.
     */
    fun chunkRanges(fileSize: Long, chunkBytes: Int = CHUNK_BYTES): List<Pair<Long, Int>> {
        if (fileSize <= 0L) return emptyList()
        if (fileSize <= 2L * chunkBytes) return listOf(0L to fileSize.toInt())
        return listOf(0L to chunkBytes, (fileSize - chunkBytes) to chunkBytes)
    }

    /**
     * The partial fingerprint of one file: its size plus the
     * SHA-256 hex of each hashed chunk, in [chunkRanges] order.
     * [hashChunk] supplies the hash of the chunk at (offset, length).
     */
    fun partialFingerprint(fileSize: Long, hashChunk: (offset: Long, length: Int) -> String): String {
        val hashes = chunkRanges(fileSize).map { (off, len) -> hashChunk(off, len) }
        return (listOf(fileSize.toString()) + hashes).joinToString(":")
    }

    /** A v2 stamp for a model file: the v2 prefix + its [partialFingerprint]. */
    fun stampV2(fileSize: Long, hashChunk: (offset: Long, length: Int) -> String): String =
        STAMP_V2_PREFIX + partialFingerprint(fileSize, hashChunk)

    /**
     * Judge [stamp] (the stored stamp content, or null) against the
     * file's current partial fingerprint [currentPartial] (the part
     * after the v2 prefix). A v2 stamp that equals it is a MATCH;
     * everything else — a v2 mismatch, a legacy stamp, no stamp —
     * is NEEDS_FULL (see the section doc for why a mismatch is not
     * a corruption verdict).
     */
    fun verdict(stamp: String?, currentPartial: String): Verdict {
        val s = stamp?.trim() ?: return Verdict.NEEDS_FULL
        if (!s.startsWith(STAMP_V2_PREFIX)) return Verdict.NEEDS_FULL
        return if (s.removePrefix(STAMP_V2_PREFIX) == currentPartial) Verdict.MATCH else Verdict.NEEDS_FULL
    }
}
