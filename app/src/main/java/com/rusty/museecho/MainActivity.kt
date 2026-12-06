package com.rusty.museecho

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.rusty.museecho.alarm.AlarmRingState
import com.rusty.museecho.alarm.AlarmScheduler
import com.rusty.museecho.ui.ArticleOverlay
import com.rusty.museecho.ui.DashboardNav
import com.rusty.museecho.ui.DashboardScreen
import com.rusty.museecho.ui.DashboardWebViewHolder
import com.rusty.museecho.ui.GithubUpdateGate
import com.rusty.museecho.ui.SetupPhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Echo Dashboard is a dashboard-only app: the dashboard page (clock,
 * weather, news, music, radio, photos) plus the weekly alarm. The
 * muse-echo screen, voice engine and pairing that used to share
 * this activity are removed in full.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The phone music upload server is started by
        // DashboardWebViewHolder when the WebView is built (one
        // frame later), not here: on a fresh install the first-run
        // setup panel is the priority, and the server only needs to
        // exist once the page does.
        // Rebook the weekly alarm on every launch: cheap, and it
        // self-heals any booking the system dropped (a timezone
        // change, a force-stop, an update that slipped past the
        // boot receiver).
        AlarmScheduler.reschedule(this)
        // Round 76: the CalDAV calendar link is removed (Yahoo!
        // JAPAN ended CalDAV sync in 2021). Erase the stored
        // credentials once, so an entered ID/password does not
        // linger in an app that no longer uses them.
        val integrated = getSharedPreferences("integrated", android.content.Context.MODE_PRIVATE)
        if (!integrated.getBoolean("caldav_wiped_76", false)) {
            runCatching { deleteSharedPreferences("caldav") }
            integrated.edit().putBoolean("caldav_wiped_76", true).apply()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            Box(Modifier.fillMaxSize()) {
                DashboardScreen()
                ArticleOverlay()
                GithubUpdateGate()
                DashboardRoot()
            }
        }
    }
}

/**
 * The non-visual native loops behind the dashboard:
 *
 *  - First launch: the WebView starts on the lightweight
 *    first-run bootstrap page (see DashboardWebViewHolder), and
 *    while the stored setup phase is not DONE, keep asking the
 *    page to open its first-run dashboard setup
 *    (window.__openDashboardFirstRun, which answers "loading" until
 *    the settings part is in and "done" once the panel is open).
 *    When the panel (or the wizard) closes, the page reports
 *    through MuseBridge.onDashboardConfigured and the phase is
 *    written DONE; the same event moves the WebView from the
 *    bootstrap to the full dashboard page. Stored phases from older builds — pairing (0),
 *    dashboard settings (1), model downloads (3) — all normalize
 *    to the one remaining step (see [SetupPhase.normalize]).
 *  - Alarm ringing: while [AlarmRingState] says the alarm is
 *    ringing, push the page's full-screen ringing overlay
 *    (window.__alarmRing) and pause the page's players, retrying
 *    until the WebView exists and the page is up.
 */
@Composable
private fun DashboardRoot() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("integrated", Context.MODE_PRIVATE)
    }
    var phase by remember {
        mutableStateOf(
            SetupPhase.normalize(
                prefs.getInt("setup_phase", SetupPhase.DASHBOARD_SETTINGS),
            ),
        )
    }

    LaunchedEffect(Unit) {
        // drop(1): the StateFlow's initial value is not an event.
        DashboardNav.configuredEvents.drop(1).collect {
            if (phase != SetupPhase.DONE) {
                prefs.edit().putInt("setup_phase", SetupPhase.DONE).apply()
                phase = SetupPhase.DONE
            }
            // If the WebView is still on the first-run bootstrap,
            // setup just finished there: move it to the full
            // dashboard page. No-op on every later report (ordinary
            // panel closes on the full page).
            DashboardWebViewHolder.loadFullDashboard()
        }
    }

    LaunchedEffect(phase) {
        if (phase == SetupPhase.DONE) return@LaunchedEffect
        while (true) {
            val wv = DashboardWebViewHolder.webView
            if (wv != null) {
                val answer = suspendCancellableCoroutine<String?> { cont ->
                    wv.post {
                        wv.evaluateJavascript(
                            "(function(){try{return window.__openDashboardFirstRun ? " +
                                "String(window.__openDashboardFirstRun()) : '';}catch(e){return '';}})()",
                        ) { r -> if (cont.isActive) cont.resume(r) }
                    }
                }
                if (answer == "\"done\"") break
            }
            // The loop only lives until the first-run panel opens,
            // so a short cadence costs nothing and trims the dead
            // waiting between "the page is ready" and "the panel
            // opens" (each stage used to be able to hide a full
            // 400 ms of polling behind it).
            delay(150)
        }
    }

    val ringing by AlarmRingState.ringing.collectAsState()
    LaunchedEffect(ringing) {
        if (!ringing) return@LaunchedEffect
        while (true) {
            val wv = DashboardWebViewHolder.webView
            if (wv != null) {
                val ready = suspendCancellableCoroutine<String?> { cont ->
                    wv.post {
                        wv.evaluateJavascript(
                            "String(typeof window.__alarmRing)",
                        ) { r -> if (cont.isActive) cont.resume(r) }
                    }
                }
                if (ready == "\"function\"") {
                    val label = AlarmRingState.label
                    wv.post {
                        wv.evaluateJavascript("if (window.pauseAllPlayers) pauseAllPlayers()", null)
                        wv.evaluateJavascript("window.__alarmRing(true, '$label')", null)
                    }
                    break
                }
            }
            delay(300)
        }
    }
}
