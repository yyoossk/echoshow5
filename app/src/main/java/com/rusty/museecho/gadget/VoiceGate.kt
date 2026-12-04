package com.rusty.museecho.gadget

/**
 * Integrated-build voice gate (Echo Show dashboard + muse-echo in one app).
 *
 * The native muse-echo pipeline (Vosk wake word + conversation + TTS) may
 * only listen while one of the voice surfaces is in front:
 *  - the muse-echo screen itself, or
 *  - the dashboard's home (dash), music or radio screen.
 *
 * Playback no longer closes the gate on those screens: the user
 * explicitly wants to talk over playing music/radio, so a voice turn
 * starting there pauses the playback instead (see [pausePlayback],
 * called from GadgetService.startTalking). The music and radio
 * screens are voice surfaces for exactly that reason: the user asked
 * for playback to stop when the wake word is recognised there, and a
 * wake word that is never listened for can never stop anything. On
 * the dashboard's listen screen the wake word still stays off. The
 * dashboard page reports its screen and playback state through the
 * MuseBridge JavascriptInterface (see ui/DashboardScreen.kt); the
 * integrated root reports which root screen is visible (see
 * ui/IntegratedRoot.kt). Everything defaults to closed, so the wake
 * word never listens before the UI has reported in.
 */
object VoiceGate {
    /** The dashboard (WebView) is the visible root screen. */
    @Volatile
    var dashboardForeground: Boolean = false

    /** The muse-echo screen is the visible root screen. */
    @Volatile
    var museForeground: Boolean = false

    /** The dashboard page's current screen: "dash" | "listen" | "music" | "radio". */
    @Volatile
    var dashboardScreen: String = "dash"

    /** The dashboard page is playing music or radio audio right now. */
    @Volatile
    var audioPlaying: Boolean = false

    /** Dashboard screens where the wake word may run (see the class doc). */
    val WAKE_DASHBOARD_SCREENS = setOf("dash", "music", "radio")

    fun isOpen(): Boolean =
        museForeground ||
            (dashboardForeground && dashboardScreen in WAKE_DASHBOARD_SCREENS)

    /** Re-run the service's wake-word decision after any gate input changed. */
    fun refresh() {
        runCatching { GadgetService.instance?.applyWakeWord() }
    }

    /**
     * Set by the dashboard host (ui/DashboardScreen.kt) when the page's
     * WebView exists: pauses the page's music and radio players. The
     * players are page-side (two <audio> elements), so native can only
     * ask; the page's pauseAllPlayers() does the work and its own
     * play/pause listeners update the page UI and [audioPlaying].
     */
    @Volatile
    var pausePlaybackHook: (() -> Unit)? = null

    /** Ask the dashboard page to pause its music/radio players. Playback is not resumed afterwards. */
    fun pausePlayback() {
        runCatching { pausePlaybackHook?.invoke() }
    }
}
