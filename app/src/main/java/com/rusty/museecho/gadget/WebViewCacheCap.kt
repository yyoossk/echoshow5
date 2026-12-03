package com.rusty.museecho.gadget

/**
 * The dashboard WebView's HTTP cache cap (round-8 lightweighting,
 * Muse Home only).
 *
 * The dashboard is a long-lived WebView on a small device: its
 * HTTP cache (app_webview) holds the weather/news responses, the
 * radar tiles, station logos and cover art, and nothing bounded
 * it — over months it only grew. The policy is a single number:
 * once the measured cache passes [CAP_BYTES], the housekeeping
 * loop clears the cache.
 *
 * Clearing is all-or-nothing because that is what the platform
 * offers: WebView exposes no per-entry or oldest-first eviction
 * (clearCache is the only lever). The cap is therefore set
 * generously — the working set (a screenful of tiles, the current
 * news/weather) is a few MB — so the clear is a rare event, and
 * what it costs is one refetch of whatever the dashboard asks for
 * next. Page STORAGE (localStorage, where the dashboard keeps
 * its settings) is not part of the HTTP cache and is never
 * touched by this.
 *
 * Pure, so the decision is unit-tested without a WebView.
 */
object WebViewCacheCap {
    /** The cap: ~48 MB of HTTP cache on a device whose whole app cache is capped separately too. */
    const val CAP_BYTES = 48L * 1024 * 1024

    /** True when a measured cache of [totalBytes] is over the cap and should be cleared. */
    fun shouldClear(totalBytes: Long): Boolean = totalBytes > CAP_BYTES
}
