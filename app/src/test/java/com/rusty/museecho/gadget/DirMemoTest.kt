package com.rusty.museecho.gadget

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Round-9, item 9: the resolved-model-dir memo. */
class DirMemoTest {
    @Test
    fun resolverRunsOnceUntilInvalidated() {
        val memo = DirMemo()
        var calls = 0
        val dir = File("/tmp/model-a")
        val first = memo.resolve { calls++; dir }
        val second = memo.resolve { calls++; File("/tmp/model-b") }
        assertSame(dir, first)
        assertSame(dir, second)
        assertEquals(1, calls)
        memo.invalidate()
        val third = memo.resolve { calls++; File("/tmp/model-b") }
        assertEquals("/tmp/model-b", third.path)
        assertEquals(2, calls)
    }
}
