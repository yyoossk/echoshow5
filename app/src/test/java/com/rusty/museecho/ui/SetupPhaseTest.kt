package com.rusty.museecho.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The first-run phases after the muse-echo removal: the pairing and
 * model-download steps are gone, the dashboard-settings step is the
 * only one left, and stored values keep their historical meanings.
 */
class SetupPhaseTest {

    @Test
    fun storedValuesKeepTheirHistoricalMeanings() {
        // Builds before the removal stored 0/1/2/3 for pairing /
        // dashboard settings / done / models; those meanings must
        // not move, or an updating install would land wrong.
        assertEquals(0, SetupPhase.PAIRING)
        assertEquals(1, SetupPhase.DASHBOARD_SETTINGS)
        assertEquals(2, SetupPhase.DONE)
        assertEquals(3, SetupPhase.MODELS)
    }

    @Test
    fun doneStaysDone() {
        assertEquals(SetupPhase.DONE, SetupPhase.normalize(SetupPhase.DONE))
    }

    @Test
    fun removedPhasesNormalizeToDashboardSettings() {
        // An install left mid-pairing or mid-model-download by an
        // older build has exactly one step left to run.
        assertEquals(SetupPhase.DASHBOARD_SETTINGS, SetupPhase.normalize(SetupPhase.PAIRING))
        assertEquals(SetupPhase.DASHBOARD_SETTINGS, SetupPhase.normalize(SetupPhase.MODELS))
        assertEquals(SetupPhase.DASHBOARD_SETTINGS, SetupPhase.normalize(SetupPhase.DASHBOARD_SETTINGS))
    }

    @Test
    fun unknownPhaseNormalizesToDashboardSettings() {
        assertEquals(SetupPhase.DASHBOARD_SETTINGS, SetupPhase.normalize(99))
        assertEquals(SetupPhase.DASHBOARD_SETTINGS, SetupPhase.normalize(-1))
    }

    @Test
    fun closingTheOneStepLandsOnDone() {
        assertEquals(SetupPhase.DONE, SetupPhase.next(SetupPhase.DASHBOARD_SETTINGS))
        assertEquals(SetupPhase.DONE, SetupPhase.next(SetupPhase.DONE))
        assertEquals(SetupPhase.DONE, SetupPhase.next(SetupPhase.PAIRING))
    }
}
