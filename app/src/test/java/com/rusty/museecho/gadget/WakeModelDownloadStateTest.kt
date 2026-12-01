package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page-side wake-model download contract: the dashboard's muse
 * settings poll this state to draw their progress lines, and the result
 * message must be handed out exactly once.
 */
class WakeModelDownloadStateTest {

    @Test
    fun startsIdle() {
        val s = WakeModelDownloadState()
        assertFalse(s.active)
        assertEquals(-1, s.progress)
        assertEquals("", s.detail)
        assertNull(s.takeMessage())
    }

    @Test
    fun beginActivatesAtZeroAndClearsOldMessage() {
        val s = WakeModelDownloadState()
        s.begin()
        s.finish("失敗しました")
        assertEquals("失敗しました", s.takeMessage())
        s.begin()
        assertTrue(s.active)
        assertEquals(0, s.progress)
        assertEquals("", s.detail)
        assertNull(s.takeMessage())
    }

    @Test
    fun progressAndDetailOnlyLandWhileActive() {
        val s = WakeModelDownloadState()
        s.onProgress(40)
        s.onDetail("850 KB/秒・残り約15秒")
        assertEquals(-1, s.progress)
        assertEquals("", s.detail)
        s.begin()
        s.onProgress(40)
        s.onDetail("850 KB/秒・残り約15秒")
        assertEquals(40, s.progress)
        assertEquals("850 KB/秒・残り約15秒", s.detail)
    }

    @Test
    fun successMessageIsOneShot() {
        val s = WakeModelDownloadState()
        s.begin()
        s.onProgress(100)
        s.finish(null)
        assertFalse(s.active)
        assertEquals(-1, s.progress)
        assertEquals("", s.detail)
        assertEquals(WakeModelDownloadState.SUCCESS_MESSAGE, s.takeMessage())
        assertNull(s.takeMessage())
    }

    @Test
    fun problemBecomesTheMessage() {
        val s = WakeModelDownloadState()
        s.begin()
        s.finish("接続できませんでした")
        assertEquals("接続できませんでした", s.takeMessage())
        assertNull(s.takeMessage())
    }

    @Test
    fun cancelMessagePassesThrough() {
        val s = WakeModelDownloadState()
        s.begin()
        s.finish(DownloadControl.CANCELLED_MESSAGE)
        assertEquals(DownloadControl.CANCELLED_MESSAGE, s.takeMessage())
    }
}
