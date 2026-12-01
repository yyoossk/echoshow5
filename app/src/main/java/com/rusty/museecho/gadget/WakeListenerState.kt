package com.rusty.museecho.gadget

/**
 * Why the wake-word listener is or isn't running. [compute] mirrors the
 * gating in GadgetService.applyWakeWord, in the same order, so the
 * reason shown on screen is the actual blocker. Every state except
 * LISTENING carries the Japanese reason displayed after
 * 「聞き取り停止中：」; ERROR's reason is the start error string itself.
 */
enum class WakeListenerState(val reason: String?) {
    LISTENING(null),
    PAUSED("一時停止中です"),
    DISABLED("ウェイクワードがオフになっています"),
    QUIET_HOURS("おやすみ時間です"),
    MIC_OFF("マイクがオフです"),
    GATE_CLOSED("この画面では聞き取りません"),
    NO_PERMISSION("マイクの許可がありません"),
    NO_MODEL("音声モデルがありません"),
    ERROR(null),
    ;

    companion object {
        /**
         * The blocker, in applyWakeWord's check order: the pause first,
         * then the enabled / quiet / mic-off / voice-gate stop
         * conditions, then the microphone permission, then the start
         * result — a failed start with no model on disk is NO_MODEL,
         * any other failed start (or a start that reported success but
         * left nothing listening) is ERROR.
         */
        fun compute(
            paused: Boolean,
            wakeEnabled: Boolean,
            quiet: Boolean,
            micOff: Boolean,
            gateOpen: Boolean,
            micAllowed: Boolean,
            modelPresent: Boolean,
            startError: String?,
            listening: Boolean,
        ): WakeListenerState = when {
            paused -> PAUSED
            !wakeEnabled -> DISABLED
            quiet -> QUIET_HOURS
            micOff -> MIC_OFF
            !gateOpen -> GATE_CLOSED
            !micAllowed -> NO_PERMISSION
            startError != null -> if (modelPresent) ERROR else NO_MODEL
            listening -> LISTENING
            else -> ERROR
        }
    }
}

/** The listener state plus the start error string when there is one. */
data class WakeListenerStatus(
    val state: WakeListenerState,
    val error: String? = null,
) {
    /** The status line for the muse screen and the settings page; "" while listening. */
    val text: String
        get() = when (state) {
            WakeListenerState.LISTENING -> ""
            WakeListenerState.ERROR ->
                "聞き取り停止中：" + (error ?: "聞き取りを開始できませんでした")
            else -> "聞き取り停止中：" + state.reason
        }
}
