package com.rusty.museecho.gadget

import java.io.File
import java.security.MessageDigest

/**
 * Round-7 lightweighting (item 1): the compiled Vosk wake grammar,
 * cached on disk. Building the grammar JSON is cheap in isolation
 * but it runs at every listener start (and at every playback /
 * quiet-hours grammar flip), always producing the same string for
 * the same inputs. The grammar text is cached in a file keyed by a
 * [fingerprint] of everything that can change it: the phrase word
 * sets, the sensitivity (which decides the short targets), whether
 * distractors are included (playback / quiet narrowing), and the
 * wake model's own on-disk stamp (see [ModelCheck.fingerprint] —
 * a replaced model can have a different vocabulary). Any mismatch
 * rebuilds and rewrites the cache; a corrupt or unreadable cache
 * is treated as a miss, never as an error. Pure fingerprint logic,
 * unit-tested; the file side is a thin best-effort wrapper.
 */
object WakeGrammarCache {
    const val FILE_NAME = "wake-grammar.json"
    private const val SEPARATOR = "\n--fingerprint--\n"

    /**
     * The in-memory layer (round-9 lightweighting, item 19): the
     * same fingerprint -> grammar pairs the file holds, kept in
     * RAM so a listener restart (or a playback / quiet-hours
     * grammar flip) doesn't re-read and re-parse the cache file
     * for a string this process already produced. The disk
     * behaviour is unchanged — the file is still written and is
     * still the only layer that survives a process restart.
     */
    private val memory = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Fingerprint of the inputs a grammar is built from. */
    fun fingerprint(grammarInputs: List<String>, modelStamp: String): String {
        val raw = grammarInputs.joinToString(" ") + "|" + modelStamp
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    /** The model stamp for a wake model dir: part names, sizes and mtimes (see [ModelCheck.fingerprint]). */
    fun modelStampOf(modelDir: File): String {
        val parts = WakeModel.REQUIRED_PARTS.map { name ->
            val f = File(modelDir, name)
            // Parts are folders (am, graph, ...): length() of a directory is
            // meaningless, so existence + mtime carry the signal for them,
            // plus the size of a marker file inside when there is one.
            Triple(name, if (f.exists()) 1L else -1L, if (f.exists()) f.lastModified() else -1L)
        }
        return ModelCheck.fingerprint(parts)
    }

    /** Encode a cache file's content (fingerprint line + grammar), kept pure for tests. */
    fun encode(fingerprint: String, grammar: String): String = fingerprint + SEPARATOR + grammar

    /** Decode a cache file's content; null when it is not in [encode]'s shape. */
    fun decode(content: String): Pair<String, String>? {
        val i = content.indexOf(SEPARATOR)
        if (i <= 0) return null
        return content.substring(0, i) to content.substring(i + SEPARATOR.length)
    }

    /** The cached grammar for [fingerprint] under [cacheDir], or null on any miss. */
    fun load(cacheDir: File, fingerprint: String): String? {
        memory[fingerprint]?.let { return it }
        return runCatching {
            val f = File(cacheDir, FILE_NAME)
            if (!f.isFile) return null
            val (fp, grammar) = decode(f.readText()) ?: return null
            if (fp != fingerprint || grammar.isBlank()) null else grammar.also { memory[fingerprint] = it }
        }.getOrNull()
    }

    /**
     * Drop the cached grammar (round-8 lightweighting): the deepest
     * memory-pressure stage releases it; the next listener start
     * rebuilds it from the model (or re-stores it), exactly as on a
     * cache miss. Best-effort.
     */
    fun clear(cacheDir: File) {
        memory.clear()
        runCatching { File(cacheDir, FILE_NAME).delete() }
        runCatching { File(cacheDir, "$FILE_NAME.tmp").delete() }
    }

    /**
     * The cached grammar for [fingerprint], building and storing
     * it on a miss (round-12 lightweighting, item 9). Returns the
     * grammar and whether it had to be built — the flag is the
     * policy layer's compile counter, so tests can pin that a
     * variant switch after [precompile] builds nothing.
     */
    fun getOrBuild(cacheDir: File, fingerprint: String, build: () -> String): Pair<String, Boolean> {
        load(cacheDir, fingerprint)?.let { return it to false }
        val built = build()
        store(cacheDir, fingerprint, built)
        return built to true
    }

    /**
     * Build every variant in [variants] NOW (round-12
     * lightweighting, item 9): when the wake word set (or model)
     * changes and the listener (re)builds its grammars, all
     * existing variants — normal, playback-narrowed and
     * quiet-hours stop-only — are compiled at that moment and put
     * in the in-memory cache (and, through [store], the on-disk
     * cache), so a later playback start/stop or quiet-hours flip
     * is a cache swap, never a rebuild. Fingerprint keying and
     * invalidation are exactly as before: a changed input simply
     * produces different fingerprints, whose variants the next
     * [precompile] builds. Returns how many variants had to be
     * built (0 when every one was already cached). Note the
     * on-disk layer keeps its single-file shape (the most recent
     * store wins the file); the in-memory layer is the one that
     * holds all variants for the process's life, which is where
     * variant switches happen.
     */
    fun precompile(cacheDir: File, variants: List<Pair<String, () -> String>>): Int {
        var built = 0
        for ((fingerprint, build) in variants) {
            if (getOrBuild(cacheDir, fingerprint, build).second) built++
        }
        return built
    }

    /** Store [grammar] under [fingerprint]; best-effort, failures are silent misses next time. */
    fun store(cacheDir: File, fingerprint: String, grammar: String) {
        memory[fingerprint] = grammar
        runCatching {
            cacheDir.mkdirs()
            val target = File(cacheDir, FILE_NAME)
            val tmp = File(cacheDir, "$FILE_NAME.tmp")
            tmp.writeText(encode(fingerprint, grammar))
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }
}
