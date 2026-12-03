package com.rusty.museecho.gadget

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-9, item 21: the import display-copy queue. */
class CopyQueueTest {
    @Test
    fun dedupesByAbsolutePath() {
        val q = CopyQueue()
        assertTrue(q.enqueue(File("/frame/a.jpg")))
        assertFalse(q.enqueue(File("/frame/a.jpg")))
        assertTrue(q.enqueue(File("/frame/b.jpg")))
        assertEquals(2, q.size())
    }

    @Test
    fun drainsFifoAndEmpties() {
        val q = CopyQueue()
        q.enqueue(File("/frame/a.jpg"))
        q.enqueue(File("/frame/b.jpg"))
        q.enqueue(File("/frame/c.jpg"))
        assertEquals("/frame/a.jpg", q.drainOne()?.path)
        assertEquals("/frame/b.jpg", q.drainOne()?.path)
        assertEquals("/frame/c.jpg", q.drainOne()?.path)
        assertNull(q.drainOne())
        assertTrue(q.isEmpty())
        // A drained photo may be queued again (a re-import).
        assertTrue(q.enqueue(File("/frame/a.jpg")))
    }
}
