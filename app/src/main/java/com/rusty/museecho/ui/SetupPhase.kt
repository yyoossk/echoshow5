package com.rusty.museecho.ui

/**
 * The first-launch setup phases of Echo Dashboard.
 *
 * Since the muse-echo removal there is exactly one step left: the
 * dashboard settings. The stored values keep their historical
 * meanings — PAIRING = 0, DASHBOARD_SETTINGS = 1, DONE = 2,
 * MODELS = 3 — so an install that already finished setup under an
 * older build stays finished, and an install that was mid-setup in
 * a removed phase (pairing / model downloads) lands on the one step
 * that remains instead of a step that no longer exists.
 */
object SetupPhase {
    /** Historical: the removed pairing step. Never entered now. */
    const val PAIRING = 0

    const val DASHBOARD_SETTINGS = 1
    const val DONE = 2

    /** Historical: the removed model-download step. Never entered now. */
    const val MODELS = 3

    /** The phase an install actually runs: DONE stays DONE; anything else is the dashboard-settings step. */
    fun normalize(stored: Int): Int = if (stored == DONE) DONE else DASHBOARD_SETTINGS

    /** The phase that follows [phase] once its step is closed: with one step left, every close lands on DONE. */
    fun next(phase: Int): Int = DONE
}
