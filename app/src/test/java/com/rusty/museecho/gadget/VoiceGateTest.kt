package com.rusty.museecho.gadget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The integrated build's wake-word gate: which surfaces the wake
 * word may listen on. The music and radio screens are included so a
 * recognised wake word can stop their playback (the user asked for
 * exactly that); the listen screen stays excluded.
 *
 * VoiceGate is a stateful object, so every test sets all three
 * inputs explicitly.
 */
class VoiceGateTest {

    private fun gate(muse: Boolean, dashboard: Boolean, screen: String): Boolean {
        VoiceGate.museForeground = muse
        VoiceGate.dashboardForeground = dashboard
        VoiceGate.dashboardScreen = screen
        return VoiceGate.isOpen()
    }

    @Test
    fun museScreenIsAlwaysOpen() {
        assertTrue(gate(muse = true, dashboard = false, screen = "dash"))
        assertTrue(gate(muse = true, dashboard = false, screen = "listen"))
    }

    @Test
    fun dashboardHomeMusicAndRadioAreOpen() {
        assertTrue(gate(muse = false, dashboard = true, screen = "dash"))
        assertTrue(gate(muse = false, dashboard = true, screen = "music"))
        assertTrue(gate(muse = false, dashboard = true, screen = "radio"))
    }

    @Test
    fun dashboardListenScreenStaysClosed() {
        assertFalse(gate(muse = false, dashboard = true, screen = "listen"))
    }

    @Test
    fun nothingInFrontIsClosed() {
        assertFalse(gate(muse = false, dashboard = false, screen = "dash"))
        assertFalse(gate(muse = false, dashboard = false, screen = "music"))
    }
}
