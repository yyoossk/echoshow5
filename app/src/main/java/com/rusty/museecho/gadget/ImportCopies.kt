package com.rusty.museecho.gadget

import java.io.File

/**
 * Round-9 lightweighting (item 21): import-time display copies
 * (see [SlideCopies]) no longer generate inline on the import
 * path. PhotoFrame.add() used to decode + re-encode the photo
 * before it could return, so a URL import's caller waited on a
 * megapixel decode for a copy nothing displays yet. Imports now
 * enqueue the photo here and return as soon as the file is
 * saved; a single background drain on the shared pool generates
 * the copies in order, best-effort per photo. A photo whose copy
 * never got generated is not a regression: the slideshow's
 * first-display path generates it then, exactly as before this
 * batching existed. The queue is pure and unit-tested; the
 * facade owns the drain.
 */
class CopyQueue {
    private val queue = ArrayDeque<File>()
    private val queued = HashSet<String>()

    /** Add [photo]; false when it is already waiting (deduped by absolute path). */
    @Synchronized
    fun enqueue(photo: File): Boolean {
        if (!queued.add(photo.absolutePath)) return false
        queue.addLast(photo)
        return true
    }

    /** Remove and return the oldest waiting photo (FIFO), or null when empty. */
    @Synchronized
    fun drainOne(): File? {
        val next = queue.removeFirstOrNull() ?: return null
        queued.remove(next.absolutePath)
        return next
    }

    @Synchronized
    fun isEmpty(): Boolean = queue.isEmpty()

    @Synchronized
    fun size(): Int = queue.size
}

object ImportCopies {
    private val queue = CopyQueue()

    @Volatile
    private var draining = false

    /** Queue [photo]'s display copy under [cacheDir] for background generation. */
    fun enqueue(cacheDir: File, photo: File) {
        if (queue.enqueue(photo)) schedule(cacheDir)
    }

    private fun schedule(cacheDir: File) {
        synchronized(this) {
            if (draining) return
            draining = true
        }
        AppExecutors.scheduler.execute {
            try {
                while (true) {
                    val photo = queue.drainOne() ?: break
                    runCatching { SlideCopies.generateCopy(cacheDir, photo) }
                }
            } finally {
                synchronized(this) { draining = false }
                // An enqueue that landed while the drain was
                // finishing saw draining=true and skipped its
                // schedule; pick its work up here.
                if (!queue.isEmpty()) schedule(cacheDir)
            }
        }
    }
}
