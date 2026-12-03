package com.rusty.museecho.gadget

import java.net.InetAddress

/**
 * Keeping the periodic hosts warm (round-8 lightweighting).
 *
 * Two halves, both aimed at the fetches the app makes on a fixed
 * cadence (weather above all):
 *
 *  - Keep-alive: the shared HTTP client's connection pool now
 *    holds idle connections for [SharedHttp.KEEP_ALIVE_MINUTES]
 *    minutes instead of OkHttp's 5-minute default, so a host the
 *    app polls every 5–30 minutes is usually still holding its
 *    connection — no fresh TCP+TLS handshake on the Echo's slow
 *    radio/CPU for data that is mostly unchanged.
 *  - DNS: after each successful weather fetch, the host's name is
 *    resolved once on a background thread ([warm]), so the system
 *    DNS cache already holds the answer when the next scheduled
 *    fetch goes out — the fetch itself never waits on a cold
 *    resolver. Best-effort: a failed resolution is silent (the
 *    fetch will resolve it the ordinary way).
 */
object HostWarmer {
    /**
     * The update-check host (round-11 lightweighting, item 10):
     * the GitHub API the updater polls (see
     * [com.rusty.museecho.update.GithubUpdater]). Pre-resolved
     * after every successful check, exactly like the weather host
     * after every successful fetch, so the next check — hours
     * later — does not open with a cold DNS lookup on the Echo's
     * radio. The download host (the release asset's CDN) is NOT
     * warmed: its name varies per release and it is fetched once,
     * immediately, so pre-resolving it would warm the wrong name.
     */
    const val UPDATE_HOST = "api.github.com"

    /** Resolve [host]'s addresses ahead of the next fetch, on the shared background pool. */
    fun warm(host: String) {
        AppExecutors.scheduler.execute {
            runCatching { InetAddress.getAllByName(host) }
        }
    }
}
