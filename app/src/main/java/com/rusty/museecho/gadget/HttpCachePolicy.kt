package com.rusty.museecho.gadget

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.OkHttpClient

/**
 * Round-7 lightweighting (item 10): a bounded HTTP disk cache for
 * the weather/news-type GETs. Every weather refresh used to pay a
 * full TLS handshake and transfer even when Open-Meteo's answer
 * could not have changed; now the weather-family clients derive
 * from a base that carries an OkHttp [Cache] (10 MB, in the app
 * cache dir), and OkHttp honours the origin's cache headers
 * (Cache-Control / Expires / ETag revalidation) exactly as it does
 * in a browser.
 *
 * Exclusions, by policy ([isCacheable], pure and unit-tested):
 *  - non-GET requests are never served from or written to it;
 *  - a request carrying credentials — an Authorization header, or
 *    a token-like query parameter (token / k / key / api_key) —
 *    is marked no-store, so a token-carrying response can never
 *    land on disk. (The dashboard's upload token uses `k=`; the
 *    updater's requests carry no cacheable headers either way.)
 * Untouched on purpose: the app updater's own ETag flow
 * (GithubUpdate builds its own client) and the dashboard page's
 * today.json conditional fetch (page-side, its own ETag logic).
 */
object HttpCachePolicy {
    const val CACHE_BYTES = 10L * 1024 * 1024
    const val DIR_NAME = "http-cache"

    /**
     * Oldest a cached entry may be served (round-10 lightweighting,
     * item 23): 7 days. OkHttp's [Cache] evicts by SIZE only — an
     * origin that sends `max-age=31536000` (or an Expires a year
     * out) would otherwise keep an entry servable for a year inside
     * the 10 MB. The cap is therefore enforced on the way IN:
     * [CachedHttp]'s network interceptor rewrites every stored
     * response's Cache-Control through [capMaxAge], so no entry is
     * ever FRESH for longer than this; past it, OkHttp treats the
     * entry as stale and revalidates (ETag / Last-Modified) before
     * serving, and a changed body replaces it. Entries are not
     * deleted by age — deletion is still the size cap's job — but
     * an entry older than 7 days is never served unverified.
     */
    const val MAX_AGE_SECONDS = 7L * 24 * 3600

    /**
     * [cacheControl] with its max-age capped at [MAX_AGE_SECONDS]:
     * a missing max-age gains one, a larger one is rewritten, a
     * smaller one is left alone; other directives pass through.
     * Pure and unit-tested.
     */
    fun capMaxAge(cacheControl: String?): String {
        val cap = "max-age=$MAX_AGE_SECONDS"
        if (cacheControl.isNullOrBlank()) return cap
        val parts = cacheControl.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        var sawMaxAge = false
        val out = parts.map { part ->
            val eq = part.indexOf('=')
            val name = if (eq >= 0) part.substring(0, eq).trim() else part
            if (name.equals("max-age", ignoreCase = true)) {
                sawMaxAge = true
                val value = if (eq >= 0) part.substring(eq + 1).trim().toLongOrNull() else null
                if (value != null && value <= MAX_AGE_SECONDS) part else cap
            } else {
                part
            }
        }
        return if (sawMaxAge) out.joinToString(", ") else (out + cap).joinToString(", ")
    }

    /** Query parameter names that mark a request as credential-carrying. */
    val TOKEN_PARAMS = setOf("token", "k", "key", "api_key", "apikey", "access_token")

    /** Whether a response to this request may be cached: GET only, no credentials attached. */
    fun isCacheable(method: String, hasAuthorization: Boolean, queryParamNames: Collection<String>): Boolean {
        if (!method.equals("GET", ignoreCase = true)) return false
        if (hasAuthorization) return false
        return queryParamNames.none { it.lowercase() in TOKEN_PARAMS }
    }

    /** Whether this request (as an OkHttp request) may be cached. */
    fun isCacheable(request: okhttp3.Request): Boolean {
        val names = mutableListOf<String>()
        val url = request.url
        for (i in 0 until url.querySize) names += url.queryParameterName(i)
        return isCacheable(request.method, request.header("Authorization") != null, names)
    }
}

/** The disk-cached client family (see [HttpCachePolicy]); built once per context. */
object CachedHttp {
    @Volatile
    private var cachedBase: OkHttpClient? = null

    /** A client sharing the cached base's pool/dispatcher/cache, with the caller's own timeouts. */
    fun client(context: Context, callSeconds: Long? = null): OkHttpClient {
        val base = cachedBase ?: synchronized(this) {
            cachedBase ?: run {
                val dir = File(context.applicationContext.cacheDir, HttpCachePolicy.DIR_NAME)
                val b = SharedHttp.base.newBuilder()
                    .cache(Cache(dir, HttpCachePolicy.CACHE_BYTES))
                    // Age cap (round-10, item 23, see HttpCachePolicy):
                    // a NETWORK interceptor, so it rewrites the
                    // response exactly as it comes off the wire —
                    // before the cache stores it — capping how long
                    // the stored copy may be served as fresh.
                    .addNetworkInterceptor { chain ->
                        val response = chain.proceed(chain.request())
                        response.newBuilder()
                            .header("Cache-Control", HttpCachePolicy.capMaxAge(response.header("Cache-Control")))
                            .build()
                    }
                    .addInterceptor { chain ->
                        val req = chain.request()
                        // Credential-carrying requests bypass the cache
                        // in both directions (see HttpCachePolicy).
                        if (HttpCachePolicy.isCacheable(req)) {
                            chain.proceed(req)
                        } else {
                            chain.proceed(
                                req.newBuilder()
                                    .header("Cache-Control", "no-store")
                                    .build(),
                            )
                        }
                    }
                b.build().also { cachedBase = it }
            }
        }
        val b = base.newBuilder()
        if (callSeconds != null) b.callTimeout(callSeconds, TimeUnit.SECONDS)
        return b.build()
    }
}
