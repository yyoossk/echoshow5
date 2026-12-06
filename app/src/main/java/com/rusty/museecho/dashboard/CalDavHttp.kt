package com.rusty.museecho.dashboard

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64

/**
 * The transport half of the CalDAV calendar link (round 75).
 *
 * The dashboard page cannot talk to a CalDAV server itself: the
 * page is loaded from file:// and CalDAV servers (Yahoo! JAPAN
 * Calendar included) send no CORS headers for it, so the whole
 * conversation is driven by the page through [CalDavBridge],
 * which performs the actual HTTP here and hands the response
 * text back. This object is the pure, unit-tested core: it knows
 * how to build one WebDAV request (method, Depth, Basic auth)
 * and how to read its response, nothing more.
 */
object CalDavHttp {

    /** The only methods the page may ask for. */
    val METHODS = setOf("PROPFIND", "REPORT", "GET")

    /** Response bodies are calendar XML/ICS; anything larger is not a calendar. */
    const val MAX_BODY_BYTES = 4 * 1024 * 1024

    data class Result(val status: Int, val text: String)

    /** The Authorization header value for HTTP Basic authentication. */
    fun basicAuth(user: String, pass: String): String =
        "Basic " + Base64.getEncoder().encodeToString("$user:$pass".toByteArray(Charsets.UTF_8))

    /**
     * True when both URLs share scheme, host and effective port.
     * Stored credentials are attached only to requests whose URL
     * is on the configured server's origin, so a response that
     * points the page at another host can never harvest them.
     */
    fun sameOrigin(a: String, b: String): Boolean {
        val ua = a.toHttpUrlOrNull() ?: return false
        val ub = b.toHttpUrlOrNull() ?: return false
        return ua.scheme == ub.scheme && ua.host == ub.host && ua.port == ub.port
    }

    /**
     * Perform one WebDAV request and return its status and body
     * text. Never throws: a transport failure is status 0 with an
     * empty body, which the page treats as "fetch failed, retry
     * next cycle" (nothing latches).
     */
    fun execute(
        client: OkHttpClient,
        method: String,
        url: String,
        body: String,
        depth: Int,
        auth: String?,
    ): Result {
        if (method !in METHODS) return Result(0, "")
        if (url.toHttpUrlOrNull() == null) return Result(0, "")
        val builder = Request.Builder().url(url)
        if (auth != null) builder.header("Authorization", auth)
        if (depth >= 0) builder.header("Depth", depth.toString())
        when (method) {
            "GET" -> builder.get()
            else -> builder.method(
                method,
                body.toRequestBody("text/xml; charset=utf-8".toMediaType()),
            )
        }
        return try {
            client.newCall(builder.build()).execute().use { resp ->
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                val text = if (bytes.size > MAX_BODY_BYTES) {
                    String(bytes, 0, MAX_BODY_BYTES, Charsets.UTF_8)
                } else {
                    String(bytes, Charsets.UTF_8)
                }
                Result(resp.code, text)
            }
        } catch (e: Exception) {
            Result(0, "")
        }
    }
}
