package com.rusty.museecho.gadget

import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Quiet hours must be opt-in. They gate wake-word listening (the wake
 * restart is skipped while quiet), so a default of ON made the wake
 * word look dead every night on installs whose user never asked for
 * quiet hours. Prefs itself needs Android's SharedPreferences, so the
 * pin lives on the constant the getter falls back to.
 */
class QuietHoursDefaultTest {

    @Test
    fun quietHoursDefaultToOff() {
        assertFalse(Prefs.QUIET_ENABLED_DEFAULT)
    }
}
