package com.rusty.museecho.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round-9, item 15: update checks only on validated connectivity. */
class UpdateGatePolicyTest {
    @Test
    fun validatedAttempts() {
        assertTrue(UpdateGatePolicy.shouldAttempt(validated = true))
    }

    @Test
    fun unvalidatedDoesNotAttempt() {
        assertFalse(UpdateGatePolicy.shouldAttempt(validated = false))
    }
}
