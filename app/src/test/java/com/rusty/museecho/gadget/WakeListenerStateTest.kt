package com.rusty.museecho.gadget

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The on-screen wake-listener reason must be the actual blocker, so
 * [WakeListenerState.compute] is pinned to GadgetService.applyWakeWord's
 * check order: pause, enabled, quiet, mic off, voice gate, permission,
 * then the start result.
 */
class WakeListenerStateTest {

    private fun compute(
        paused: Boolean = false,
        wakeEnabled: Boolean = true,
        quiet: Boolean = false,
        micOff: Boolean = false,
        gateOpen: Boolean = true,
        micAllowed: Boolean = true,
        modelPresent: Boolean = true,
        startError: String? = null,
        listening: Boolean = true,
    ) = WakeListenerState.compute(
        paused, wakeEnabled, quiet, micOff, gateOpen, micAllowed, modelPresent, startError, listening,
    )

    @Test
    fun listeningWhenNothingBlocksAndStartWorked() {
        assertEquals(WakeListenerState.LISTENING, compute())
    }

    @Test
    fun pauseOutranksEverything() {
        assertEquals(
            WakeListenerState.PAUSED,
            compute(paused = true, wakeEnabled = false, quiet = true, micOff = true, gateOpen = false, micAllowed = false),
        )
    }

    @Test
    fun disabledOutranksQuietMicAndGate() {
        assertEquals(
            WakeListenerState.DISABLED,
            compute(wakeEnabled = false, quiet = true, micOff = true, gateOpen = false),
        )
    }

    @Test
    fun quietOutranksMicAndGate() {
        assertEquals(WakeListenerState.QUIET_HOURS, compute(quiet = true, micOff = true, gateOpen = false))
    }

    @Test
    fun micOffOutranksGate() {
        assertEquals(WakeListenerState.MIC_OFF, compute(micOff = true, gateOpen = false))
    }

    @Test
    fun gateOutranksPermission() {
        assertEquals(WakeListenerState.GATE_CLOSED, compute(gateOpen = false, micAllowed = false))
    }

    @Test
    fun permissionOutranksStartResult() {
        assertEquals(WakeListenerState.NO_PERMISSION, compute(micAllowed = false, startError = "x"))
    }

    @Test
    fun failedStartWithoutModelIsNoModel() {
        assertEquals(
            WakeListenerState.NO_MODEL,
            compute(modelPresent = false, startError = "音声モデルがありません", listening = false),
        )
    }

    @Test
    fun failedStartWithModelIsError() {
        assertEquals(
            WakeListenerState.ERROR,
            compute(modelPresent = true, startError = "モデルを読み込めませんでした", listening = false),
        )
    }

    @Test
    fun successfulStartThatIsNotListeningIsError() {
        assertEquals(WakeListenerState.ERROR, compute(listening = false))
    }

    @Test
    fun displayText() {
        assertEquals("", WakeListenerStatus(WakeListenerState.LISTENING).text)
        assertEquals("聞き取り停止中：おやすみ時間です", WakeListenerStatus(WakeListenerState.QUIET_HOURS).text)
        assertEquals("聞き取り停止中：マイクの許可がありません", WakeListenerStatus(WakeListenerState.NO_PERMISSION).text)
        assertEquals(
            "聞き取り停止中：モデルを読み込めませんでした",
            WakeListenerStatus(WakeListenerState.ERROR, "モデルを読み込めませんでした").text,
        )
        assertEquals(
            "聞き取り停止中：聞き取りを開始できませんでした",
            WakeListenerStatus(WakeListenerState.ERROR).text,
        )
    }
}
