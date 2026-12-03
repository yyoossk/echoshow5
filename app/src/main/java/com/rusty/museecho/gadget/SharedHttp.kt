package com.rusty.museecho.gadget

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * The one shared HTTP client (round-6 lightweighting).
 *
 * Sixteen call sites used to build their own [OkHttpClient], and
 * every client owns a connection pool, a dispatcher and its
 * threads — so the app kept a pool per feature and almost never
 * reused a connection across features (weather then news then a
 * cover fetch each paid their own handshake). All of them now
 * derive from [base] via [client]: `newBuilder()` shares the base's
 * pool, dispatcher and thread pools, while each site keeps exactly
 * the timeouts it had. Sites that set more than timeouts (the
 * link's WebSocket ping interval and read timeout) set them on
 * their derived builder exactly as before.
 */
object SharedHttp {

    // -- Concurrency cap (round-10 lightweighting, item 17) ----------------
    //
    // The shared dispatcher now runs at most [MAX_REQUESTS] calls
    // at once: on the Echo's four slow cores a burst of parallel
    // fetches (weather + news + covers + hub polls landing
    // together) mostly contended with itself, and each extra
    // in-flight call is buffers and a TLS state the 1 GB device
    // pays for. Excess calls QUEUE in the dispatcher — they do not
    // fail — and run as slots free. On a low-RAM device the
    // per-host cap also drops to 1 (see [install]), so one host's
    // burst can't take both slots.
    //
    // The link's WebSocket does NOT ride this dispatcher (see
    // protocol/OkHttpWs): it carries its own, so the cap can never
    // starve or queue behind the long-lived connection that the
    // whole gadget link depends on. The connection POOL is still
    // shared, exactly as round 6 arranged.

    /** Most calls the shared dispatcher runs at once; the rest queue. */
    const val MAX_REQUESTS = 2

    /** Per-host cap on a low-RAM device (the OkHttp default of 5 stands otherwise). */
    const val LOW_RAM_MAX_PER_HOST = 1

    /** The per-host cap for a device reporting [lowRam] (pure, unit-tested). */
    fun maxRequestsPerHost(lowRam: Boolean): Int =
        if (lowRam) LOW_RAM_MAX_PER_HOST else 5

    /**
     * Apply the device-dependent half of the cap (called once from
     * the service's startup, like [AppExecutors.install]): the
     * per-host limit follows the device's low-RAM flag. The overall
     * [MAX_REQUESTS] cap is set on the dispatcher at build time.
     */
    fun install(lowRam: Boolean) {
        runCatching { base.dispatcher.maxRequestsPerHost = maxRequestsPerHost(lowRam) }
    }

    /** The shared base: default timeouts, the pool and dispatcher everyone derives from. */
    /**
     * How long the shared pool holds an idle connection (round-8
     * lightweighting, see [HostWarmer]): OkHttp's default is 5
     * minutes, just short of the hub's 5-minute poll and well
     * short of the weather cadence — the periodic hosts kept
     * paying a fresh TCP+TLS handshake. Ten minutes bridges the
     * periodic gaps; the pool's connection COUNT stays the
     * default (5 idle), so the extra warmth costs no sockets in
     * the steady state beyond the ones already open.
     */
    const val KEEP_ALIVE_MINUTES = 10L

    /** The shared base: default timeouts, the pool and dispatcher everyone derives from. */
    val base: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(okhttp3.Dispatcher().apply { maxRequests = MAX_REQUESTS })
        .connectionPool(
            okhttp3.ConnectionPool(
                5,
                KEEP_ALIVE_MINUTES,
                java.util.concurrent.TimeUnit.MINUTES,
            ),
        )
        .build()

    /**
     * A client sharing [base]'s pool and dispatcher, with the
     * caller's own timeouts (seconds; null keeps the default).
     */
    fun client(
        connectSeconds: Long? = null,
        readSeconds: Long? = null,
        writeSeconds: Long? = null,
        callSeconds: Long? = null,
    ): OkHttpClient {
        val b = base.newBuilder()
        if (connectSeconds != null) b.connectTimeout(connectSeconds, TimeUnit.SECONDS)
        if (readSeconds != null) b.readTimeout(readSeconds, TimeUnit.SECONDS)
        if (writeSeconds != null) b.writeTimeout(writeSeconds, TimeUnit.SECONDS)
        if (callSeconds != null) b.callTimeout(callSeconds, TimeUnit.SECONDS)
        return b.build()
    }
}
