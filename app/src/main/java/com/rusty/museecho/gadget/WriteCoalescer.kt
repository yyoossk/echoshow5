package com.rusty.museecho.gadget

import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Round-10 lightweighting (item 16): ONE shared write scheduler
 * for every coalesced JSON store.
 *
 * Since round 3 each [com.rusty.museecho.integrations.JsonFileState]
 * scheduled its own debounce task on the shared pool — a burst that
 * touched the history, the notes and the glance line inside one
 * second armed three separate timer wakeups that then flushed one
 * store each. Now stores register their pending write here under a
 * key; the FIRST registration arms the single timer, later ones in
 * the window just join the batch, and when the timer fires it runs
 * every registered write in registration order — one wakeup flushes
 * all pending stores.
 *
 * Per-store semantics are unchanged: the debounce length is the
 * registering store's own (the armed timer uses the first
 * registration's delay; stores all use the same 1.5 s today), a
 * store's [com.rusty.museecho.integrations.JsonFileState.flush]
 * cancels its registration and writes immediately, and the write
 * itself still encodes whatever value is current when it runs.
 *
 * The timer is injectable so the batching logic is unit-testable
 * without a real scheduler; production uses [shared] over
 * [AppExecutors.scheduler].
 */
class WriteCoalescer(
    private val armTimer: (delayMs: Long, task: () -> Unit) -> () -> Unit,
) {
    private val pending = LinkedHashMap<String, () -> Unit>()
    private var disarm: (() -> Unit)? = null

    /**
     * Register [action] as the pending write for [key], replacing
     * any earlier registration for the same key. Arms the shared
     * timer when this is the first pending write.
     */
    @Synchronized
    fun schedule(key: String, delayMs: Long, action: () -> Unit) {
        pending[key] = action
        if (disarm == null) {
            disarm = armTimer(delayMs) { flushAll() }
        }
    }

    /** Drop [key]'s pending write without running it (the store flushed itself). */
    @Synchronized
    fun cancel(key: String) {
        pending.remove(key)
        if (pending.isEmpty()) {
            disarm?.invoke()
            disarm = null
        }
    }

    /** Whether a write for [key] is currently pending (tests/diagnostics). */
    @Synchronized
    fun isPending(key: String): Boolean = pending.containsKey(key)

    /** How many stores have a write pending (tests/diagnostics). */
    @Synchronized
    fun pendingCount(): Int = pending.size

    /**
     * Run every pending write now, in registration order, and disarm
     * the timer. Actions run WITHOUT this object's lock held: a write
     * may itself schedule or cancel (a store's flush cancels its own
     * key), and holding the lock across it would deadlock.
     */
    fun flushAll() {
        val actions: List<() -> Unit>
        synchronized(this) {
            actions = pending.values.toList()
            pending.clear()
            val d = disarm
            disarm = null
            // Disarming a timer whose task is this very flush is a
            // no-op on a real ScheduledFuture (cancel(false) on a
            // running task), so it is safe to do unconditionally.
            d?.invoke()
        }
        actions.forEach { runCatching { it() } }
    }

    companion object {
        /** The production coalescer over the app's shared background scheduler. */
        val shared: WriteCoalescer = WriteCoalescer { delayMs, task ->
            val future: ScheduledFuture<*> = AppExecutors.scheduler.schedule(
                Runnable { task() }, delayMs, TimeUnit.MILLISECONDS,
            )
            val cancel: () -> Unit = { future.cancel(false); Unit }
            cancel
        }
    }
}
