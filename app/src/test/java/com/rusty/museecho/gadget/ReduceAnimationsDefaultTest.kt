package com.rusty.museecho.gadget

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reduced screen-transition animations default ON (user's
 * instruction, 2026-12-06): a fresh install cuts between screens
 * instantly instead of cross-fading. The Setup toggle still exists
 * and a stored value stays as stored — this pins only the default
 * the getter falls back to (Prefs itself needs Android's
 * SharedPreferences, same pattern as [MicDefaultsTest]).
 */
class ReduceAnimationsDefaultTest {

    @Test
    fun reduceAnimationsDefaultsOn() {
        assertTrue(Prefs.REDUCE_ANIMATIONS_DEFAULT)
    }
}
