package com.rusty.museecho.ui

/**
 * The first-launch setup phases of the integrated app and their order:
 * pairing → model downloads → dashboard settings → done.
 *
 * The stored values are deliberately NOT the flow order: PAIRING,
 * DASHBOARD_SETTINGS and DONE keep the values builds before the model
 * step existed (0, 1, 2), so an install that was mid-setup — or already
 * finished — keeps its place when it updates; MODELS takes the next
 * free value.
 */
object SetupPhase {
    const val PAIRING = 0
    const val DASHBOARD_SETTINGS = 1
    const val DONE = 2
    const val MODELS = 3

    /** The phase that follows [phase] once its step is closed; DONE stays DONE. */
    fun next(phase: Int): Int = when (phase) {
        PAIRING -> MODELS
        MODELS -> DASHBOARD_SETTINGS
        DASHBOARD_SETTINGS -> DONE
        else -> DONE
    }
}
