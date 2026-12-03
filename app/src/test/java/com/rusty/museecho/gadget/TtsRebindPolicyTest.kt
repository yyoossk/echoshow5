package com.rusty.museecho.gadget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-9, item 10: one rebind + one retry on wholesale TTS failure. */
class TtsRebindPolicyTest {
    @Test
    fun errorTriggersTheFirstRebind() {
        assertTrue(TtsRebindPolicy.shouldRebind(alreadyRetried = false, speakResult = TtsRebindPolicy.SPEAK_ERROR))
    }

    @Test
    fun noSecondRebind() {
        assertFalse(TtsRebindPolicy.shouldRebind(alreadyRetried = true, speakResult = TtsRebindPolicy.SPEAK_ERROR))
    }

    @Test
    fun successNeverRebinds() {
        assertFalse(TtsRebindPolicy.shouldRebind(alreadyRetried = false, speakResult = 0))
    }
}
