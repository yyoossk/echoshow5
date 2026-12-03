package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one shared write scheduler for the JSON stores (round-10, item 16, see [WriteCoalescer]). */
class WriteCoalescerTest {
    /** A manual timer: records the armed task instead of running it on a clock. */
    private class ManualTimer {
        var armedTask: (() -> Unit)? = null
        var armCount = 0
        var disarmCount = 0
        val arm: (Long, () -> Unit) -> () -> Unit = { _, task ->
            armCount++
            armedTask = task
            val cancel: () -> Unit = { disarmCount++ }
            cancel
        }

        fun fire() {
            val t = armedTask
            armedTask = null
            t?.invoke()
        }
    }

    @Test
    fun oneTimerFlushesEveryPendingStore() {
        val timer = ManualTimer()
        val c = WriteCoalescer(timer.arm)
        val ran = mutableListOf<String>()
        c.schedule("a", 1_500) { ran += "a" }
        c.schedule("b", 1_500) { ran += "b" }
        c.schedule("c", 1_500) { ran += "c" }
        // Three stores, ONE armed timer — the batching the item asks for.
        assertEquals(1, timer.armCount)
        assertEquals(3, c.pendingCount())
        timer.fire()
        assertEquals(listOf("a", "b", "c"), ran)
        assertEquals(0, c.pendingCount())
    }

    @Test
    fun reRegisteringAKeyReplacesItsAction() {
        val timer = ManualTimer()
        val c = WriteCoalescer(timer.arm)
        val ran = mutableListOf<String>()
        c.schedule("a", 1_500) { ran += "old" }
        c.schedule("a", 1_500) { ran += "new" }
        assertEquals(1, c.pendingCount())
        timer.fire()
        assertEquals(listOf("new"), ran)
    }

    @Test
    fun cancelDropsTheWriteAndDisarmsWhenEmpty() {
        val timer = ManualTimer()
        val c = WriteCoalescer(timer.arm)
        c.schedule("a", 1_500) { }
        c.schedule("b", 1_500) { }
        c.cancel("a")
        assertTrue(c.isPending("b"))
        assertEquals(0, timer.disarmCount)
        c.cancel("b")
        assertFalse(c.isPending("b"))
        assertEquals(1, timer.disarmCount)
    }

    @Test
    fun anActionMayRescheduleItselfDuringFlush() {
        val timer = ManualTimer()
        val c = WriteCoalescer(timer.arm)
        val ran = mutableListOf<String>()
        // A store flush cancelling its own key mid-flush (the real
        // JsonFileState.flush does exactly this) must not deadlock
        // or lose the other store's write.
        c.schedule("self", 1_500) { ran += "self"; c.cancel("self") }
        c.schedule("other", 1_500) { ran += "other" }
        c.flushAll()
        assertEquals(listOf("self", "other"), ran)
        assertEquals(0, c.pendingCount())
    }
}
