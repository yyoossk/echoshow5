package com.rusty.museecho.gadget

import java.io.File

/**
 * Round-9 lightweighting (item 9): a memo for one resolved
 * directory. Resolving a model's home probes the shared folder
 * (a completeness check over the filesystem) and was paid on
 * every lookup — recogniser builds, presence checks, the setup
 * panel's polls. The resolution is now computed once and kept
 * until [invalidate]; every code path that can change which
 * folder should win (a download/install completing, a delete, a
 * reclaim, a backup restore) invalidates, so a stale answer can
 * never outlive the change that produced it. Double-checked
 * locking; pure apart from the caller's resolver, unit-tested.
 */
class DirMemo {
    @Volatile
    private var cached: File? = null

    fun resolve(resolver: () -> File): File {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val resolved = resolver()
            cached = resolved
            return resolved
        }
    }

    fun invalidate() {
        synchronized(this) { cached = null }
    }
}
