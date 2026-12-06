package com.rusty.museecho.dashboard

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * The CalDAV transport, verified through a recording interceptor
 * that short-circuits OkHttp: it captures the exact request
 * [CalDavHttp] builds (method, Depth, Basic auth, body) and hands
 * back a canned response, so the status/body handling is checked
 * too (a 401 is a result, not an exception; a transport failure is
 * status 0 — the page's rule is "failed fetch retries next cycle").
 *
 * Why not a live fake server (MockWebServer)? The build VM's
 * loopback data path stalls for JVM processes: a raw java.net
 * Socket to a ServerSocket in the SAME JVM connects but no bytes
 * ever flow (verified directly), so no socket-based fake can run
 * here. The interceptor covers everything this class is
 * responsible for; the socket layer underneath is OkHttp's own.
 */
class CalDavHttpTest {

    /** Records the request and replies with a canned response. */
    private class FakeServer(val code: Int, val body: String) : Interceptor {
        var calls = 0
        var method: String? = null
        var depth: String? = null
        var authorization: String? = null
        var requestBody: String? = null

        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            calls++
            method = req.method
            depth = req.header("Depth")
            authorization = req.header("Authorization")
            val buf = okio.Buffer()
            req.body?.writeTo(buf)
            requestBody = buf.readUtf8()
            return Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 207) "Multi-Status" else "Fake")
                .body(body.toResponseBody("text/xml; charset=utf-8".toMediaType()))
                .build()
        }
    }

    private fun clientWith(fake: FakeServer) = OkHttpClient.Builder()
        .addInterceptor(fake)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val auth = CalDavHttp.basicAuth("user1", "secret")
    private val url = "https://caldav.example.jp/caldav/user1/cal1/"

    @Test
    fun basicAuthIsStandardBase64() {
        assertEquals("Basic dXNlcjE6c2VjcmV0", auth)
    }

    @Test
    fun sameOriginMatchesSchemeHostAndPort() {
        assertTrue(CalDavHttp.sameOrigin("https://caldav.example.jp/a", "https://caldav.example.jp/b"))
        assertTrue(CalDavHttp.sameOrigin("https://caldav.example.jp:443/a", "https://caldav.example.jp/b"))
        assertFalse(CalDavHttp.sameOrigin("https://caldav.example.jp/a", "https://other.example.jp/b"))
        assertFalse(CalDavHttp.sameOrigin("http://caldav.example.jp/a", "https://caldav.example.jp/b"))
        assertFalse(CalDavHttp.sameOrigin("not a url", "https://caldav.example.jp/b"))
    }

    @Test
    fun propfindCarriesMethodDepthAndAuth() {
        val fake = FakeServer(
            207,
            "<multistatus xmlns=\"DAV:\"><response><href>/principal/user1/</href></response></multistatus>",
        )
        val r = CalDavHttp.execute(
            clientWith(fake), "PROPFIND", url,
            "<propfind xmlns=\"DAV:\"><prop><current-user-principal/></prop></propfind>",
            0, auth,
        )
        assertEquals(207, r.status)
        assertTrue(r.text.contains("/principal/user1/"))
        assertEquals(1, fake.calls)
        assertEquals("PROPFIND", fake.method)
        assertEquals("0", fake.depth)
        assertEquals(auth, fake.authorization)
        assertTrue(fake.requestBody!!.contains("current-user-principal"))
    }

    @Test
    fun reportReturnsCalendarData() {
        val ics = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nSUMMARY:会議\r\nEND:VEVENT\r\nEND:VCALENDAR"
        val fake = FakeServer(
            207,
            "<multistatus xmlns=\"DAV:\" xmlns:C=\"urn:ietf:params:xml:ns:caldav\">" +
                "<response><propstat><prop><C:calendar-data>$ics</C:calendar-data></prop></propstat></response></multistatus>",
        )
        val r = CalDavHttp.execute(
            clientWith(fake), "REPORT", url, "<C:calendar-query/>", 1, auth,
        )
        assertEquals(207, r.status)
        assertTrue(r.text.contains("SUMMARY:会議"))
        assertEquals("REPORT", fake.method)
        assertEquals("1", fake.depth)
    }

    @Test
    fun authFailureIsAResultNotAnException() {
        val fake = FakeServer(401, "Unauthorized")
        val r = CalDavHttp.execute(clientWith(fake), "PROPFIND", url, "<propfind/>", 0, auth)
        assertEquals(401, r.status)
        assertEquals(1, fake.calls)
    }

    @Test
    fun disallowedMethodNeverLeavesTheDevice() {
        val fake = FakeServer(200, "")
        val r = CalDavHttp.execute(clientWith(fake), "DELETE", url, "", -1, auth)
        assertEquals(0, r.status)
        assertEquals(0, fake.calls)
    }

    @Test
    fun transportFailureIsStatusZero() {
        // Nothing listens on port 1; the failure must come back as
        // status 0, never as a thrown exception.
        val client = OkHttpClient.Builder()
            .proxy(java.net.Proxy.NO_PROXY)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        val r = CalDavHttp.execute(client, "GET", "http://127.0.0.1:1/none", "", -1, null)
        assertEquals(0, r.status)
        assertEquals("", r.text)
    }
}
