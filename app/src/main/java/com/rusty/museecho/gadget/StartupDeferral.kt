package com.rusty.museecho.gadget

/**
 * Round-7 lightweighting (item 21): which startup work belongs to
 * the first frame and which waits. Round 4 split GadgetService's
 * startup in two (stage two for the watcher loops); this names the
 * rule for the small reads and sweeps that still ran inline in
 * onCreate: the first frame needs only the foreground
 * notification, the error log's crash handler, the store, the
 * state mirrors the clock face reads, and the wake listener's
 * start. Everything else — the stale staging sweep, the daily
 * error prune, the model completeness check on a user start — is
 * deferred to stage two, where it loses nothing by a beat's wait.
 * Pure classification, unit-tested; GadgetService follows it.
 */
object StartupDeferral {
    enum class Work {
        FOREGROUND, CRASH_HANDLER, STORE, STATE_MIRRORS, WAKE_LISTENER,
        STAGING_SWEEP, ERROR_PRUNE, MODEL_CHECK, WATCHERS, PRELOAD,
    }

    private val firstFrame = setOf(
        Work.FOREGROUND, Work.CRASH_HANDLER, Work.STORE, Work.STATE_MIRRORS, Work.WAKE_LISTENER,
    )

    /** True when [work] must run before / during the first frame; false = stage two. */
    fun isFirstFrame(work: Work): Boolean = work in firstFrame

    /** True when [work] is deferred past the first frame. */
    fun isDeferred(work: Work): Boolean = !isFirstFrame(work)
}
