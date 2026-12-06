package com.rusty.museecho.dashboard

import android.content.Context
import android.webkit.JavascriptInterface
import com.rusty.museecho.ui.DashboardWebViewHolder
import com.rusty.museecho.update.AppExecutors
import com.rusty.museecho.update.SharedHttp
import org.json.JSONObject

/**
 * The dashboard page's CalDAV bridge (`window.CalDavBridge`): the
 * calendar link for Yahoo! JAPAN Calendar and any other CalDAV
 * server (round 75; the old iCal-URL settings were removed in the
 * same round — Yahoo! suspended its ICS share links, so CalDAV is
 * the calendar's one source now).
 *
 * The native side owns the credentials: server, user name and
 * password live in this app's private SharedPreferences ("caldav")
 * on the device only. The password is never returned to the page
 * ([getConfig] reports only whether one is stored) and leaves the
 * device only as the Basic-auth header of a request to the
 * configured server's own origin (see [CalDavHttp.sameOrigin]).
 *
 * The page drives the DAV conversation itself (discovery,
 * REPORT, fallback) and performs each HTTP step through
 * [request], because a file:// page cannot fetch a CalDAV server
 * directly (no CORS). Requests run on the shared background pool;
 * the result is delivered back as `window.__caldavDone(id,
 * status, text)`. A named public class — an anonymous
 * @JavascriptInterface class is invisible to JS.
 */
class CalDavBridge(context: Context) {
    private val appContext: Context = context.applicationContext

    private fun prefs() =
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The stored configuration as JSON: {"server","user","hasPass"}. Never the password. */
    @JavascriptInterface
    fun getConfig(): String {
        val p = prefs()
        return JSONObject()
            .put("server", p.getString(KEY_SERVER, "") ?: "")
            .put("user", p.getString(KEY_USER, "") ?: "")
            .put("hasPass", !p.getString(KEY_PASS, "").isNullOrEmpty())
            .toString()
    }

    /**
     * Save the settings panel's CalDAV fields. A blank user name
     * disconnects the link (all three values are cleared). A blank
     * password keeps the stored one, so the panel can be saved
     * without re-typing it.
     */
    @JavascriptInterface
    fun setConfig(server: String, user: String, pass: String) {
        val p = prefs()
        if (user.isBlank()) {
            p.edit().remove(KEY_SERVER).remove(KEY_USER).remove(KEY_PASS).apply()
            return
        }
        val e = p.edit()
            .putString(KEY_SERVER, server.trim())
            .putString(KEY_USER, user.trim())
        if (pass.isNotEmpty()) e.putString(KEY_PASS, pass)
        e.apply()
    }

    /**
     * Perform one WebDAV request for the page. Returns at once;
     * the response arrives as `window.__caldavDone(id, status,
     * text)` (status 0 = the request could not be made at all).
     * The Basic-auth header is attached only when [url] is on the
     * configured server's origin.
     */
    @JavascriptInterface
    fun request(id: Int, method: String, url: String, body: String, depth: Int) {
        AppExecutors.scheduler.execute {
            val result = try {
                val p = prefs()
                val server = p.getString(KEY_SERVER, "") ?: ""
                val user = p.getString(KEY_USER, "") ?: ""
                val pass = p.getString(KEY_PASS, "") ?: ""
                val auth = if (user.isNotEmpty() && CalDavHttp.sameOrigin(url, server)) {
                    CalDavHttp.basicAuth(user, pass)
                } else {
                    null
                }
                CalDavHttp.execute(CLIENT, method, url, body, depth, auth)
            } catch (e: Exception) {
                CalDavHttp.Result(0, "")
            }
            deliver(id, result)
        }
    }

    private fun deliver(id: Int, result: CalDavHttp.Result) {
        val wv = DashboardWebViewHolder.webView ?: return
        val js = "window.__caldavDone && window.__caldavDone(" +
            id + "," + result.status + "," + JSONObject.quote(result.text) + ")"
        wv.post { runCatching { wv.evaluateJavascript(js, null) } }
    }

    companion object {
        private const val PREFS = "caldav"
        private const val KEY_SERVER = "server"
        private const val KEY_USER = "user"
        private const val KEY_PASS = "pass"
        private val CLIENT = SharedHttp.client(connectSeconds = 10, readSeconds = 20, writeSeconds = 10)
    }
}
