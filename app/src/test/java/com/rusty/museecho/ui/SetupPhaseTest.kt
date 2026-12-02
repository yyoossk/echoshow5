package com.rusty.museecho.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The first-run phase order (pairing → models → dashboard settings → done). */
class SetupPhaseTest {

    @Test
    fun flowOrderIsPairingModelsDashboardDone() {
        assertEquals(SetupPhase.MODELS, SetupPhase.next(SetupPhase.PAIRING))
        assertEquals(SetupPhase.DASHBOARD_SETTINGS, SetupPhase.next(SetupPhase.MODELS))
        assertEquals(SetupPhase.DONE, SetupPhase.next(SetupPhase.DASHBOARD_SETTINGS))
        assertEquals(SetupPhase.DONE, SetupPhase.next(SetupPhase.DONE))
    }

    @Test
    fun storedValuesKeepTheirPreModelStepMeanings() {
        // Builds before the model step stored 0/1/2 for pairing /
        // dashboard settings / done; those meanings must not move, or
        // an updating install would land on the wrong step.
        assertEquals(0, SetupPhase.PAIRING)
        assertEquals(1, SetupPhase.DASHBOARD_SETTINGS)
        assertEquals(2, SetupPhase.DONE)
        assertTrue(
            SetupPhase.MODELS !in setOf(
                SetupPhase.PAIRING, SetupPhase.DASHBOARD_SETTINGS, SetupPhase.DONE,
            ),
        )
    }

    @Test
    fun unknownPhaseClosesToDone() {
        assertEquals(SetupPhase.DONE, SetupPhase.next(99))
    }

    @Test
    fun modelsClosedEventIncrements() {
        val before = DashboardNav.modelsClosedEvents.value
        DashboardNav.firstRunModelsClosed()
        assertEquals(before + 1, DashboardNav.modelsClosedEvents.value)
    }
}
