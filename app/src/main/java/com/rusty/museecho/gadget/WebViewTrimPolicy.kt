package com.rusty.museecho.gadget

/**
 * When memory pressure should also release the dashboard WebView
 * (round-8 lightweighting, Muse Home only).
 *
 * The dashboard's WebView is the app's single biggest resident
 * consumer after the models, and it already has a destroy/rebuild
 * cycle (DashboardWebViewHolder.release / get: the page's storage
 * survives on disk, the view is rebuilt on next use). Round 8
 * adds memory pressure as a trigger — with limits:
 *
 * - [android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN]
 *   (the app's UI is entirely hidden) always releases: nothing is
 *   looking at the dashboard, and the rebuild cost lands on the
 *   next open, not on the pressure.
 * - Deeper pressure (the staged ladder's STAGE_ALL) releases
 *   only when the dashboard is NOT the screen in front: tearing
 *   down the page the user is looking at — scroll position, the
 *   radio's now-playing view, the wizard mid-step — for a cache
 *   the image stages already shed would trade a visible reset
 *   for memory the trim ladder mostly found elsewhere.
 * - Light pressure never touches the WebView.
 *
 * Pure, so the matrix is unit-tested without a device.
 */
object WebViewTrimPolicy {
    fun shouldRelease(level: Int, dashboardInFront: Boolean): Boolean {
        if (level == android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return true
        // STAGE_ALL or deeper (STAGE_DEEP) — the ladder's heavy end.
        if (MemoryStages.stageFor(level) >= MemoryStages.STAGE_ALL && !dashboardInFront) return true
        return false
    }
}
