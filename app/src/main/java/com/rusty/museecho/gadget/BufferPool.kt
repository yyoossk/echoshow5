package com.rusty.museecho.gadget

/**
 * Round-7 lightweighting (item 7): a small fixed reuse pool.
 * [VoiceRecorder] already kept its read buffers as fields, but any
 * second concurrent use (a prepared record's worker, a test) had
 * to allocate its own; the pool makes the reuse explicit and
 * bounded — at most [capacity] instances are ever created, and
 * [acquire] after warm-up allocates nothing. Thread-safe; an
 * [acquire] past the pool's contents creates one more instance
 * only while under [capacity], and beyond that it creates a
 * throwaway (never pooled) rather than blocking a recording.
 * Pure and unit-tested.
 */
class BufferPool<T>(private val capacity: Int, private val factory: () -> T) {
    private val idle = ArrayDeque<T>()

    /** Instances ever created by the factory (diagnostics/tests). */
    var created: Int = 0
        private set

    @Synchronized
    fun acquire(): T {
        idle.removeLastOrNull()?.let { return it }
        if (created < capacity) {
            created++
            return factory()
        }
        // Over capacity: a throwaway the caller still owns; release() drops it.
        return factory()
    }

    @Synchronized
    fun release(item: T) {
        if (idle.size < capacity) idle.addLast(item)
    }

    @Synchronized
    fun idleCount(): Int = idle.size
}
