package com.rusty.museecho.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rusty.museecho.gadget.GadgetState
import com.rusty.museecho.gadget.Screen
import com.rusty.museecho.gadget.VoiceGate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** First-launch setup phases of the integrated app, kept across launches. */
private object IntegratedSetup {
    const val PAIRING = SetupPhase.PAIRING
    const val MODELS = SetupPhase.MODELS
    const val DASHBOARD_SETTINGS = SetupPhase.DASHBOARD_SETTINGS
    const val DONE = SetupPhase.DONE

    private const val PREFS = "integrated"
    private const val KEY = "setup_phase"

    fun get(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, PAIRING)

    fun set(context: Context, phase: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, phase).apply()
    }
}

/**
 * Root of the integrated app (dashboard + muse-echo in one).
 *
 * First launch, in order:
 *  1. runtime permissions (requested by MainActivity before this composes),
 *  2. the muse-echo settings, shown in the dashboard page's own settings
 *     panel in its first-run mode (heading 「ミューズエコーの設定」, no tab
 *     row) — the same page-rendered settings as the panel's
 *     「ミューズエコー」 tab, so pairing happens there,
 *  3. the model downloads (the wake-word model and the SenseVoice
 *     transcription model), offered in the same panel in its first-run
 *     models mode (heading 「モデルのダウンロード」, no tab row) —
 *     optional: either bottom button moves on, and a download already
 *     running keeps running in the background,
 *  4. the dashboard, with its settings panel opened,
 *  5. from then on, launches go straight to the dashboard.
 *
 * The dashboard is the home screen. The muse-echo screen is one tap away
 * (the dashboard pager's muse button) and comes forward on its own when
 * Muse shows a card/picture or a timer rings — but not for a
 * conversation: talking from the dashboard stays on the dashboard, whose
 * caption overlay shows the exchange. It carries the same
 * bottom-right pager as the dashboard (see MusePager), which is also the
 * way back. Voice gating is driven through VoiceGate: the wake word only
 * listens on the dashboard home/music/radio screens or on the muse-echo
 * screen.
 */
@Composable
fun IntegratedRoot(actions: UiActions) {
    val context = LocalContext.current
    var phase by remember { mutableStateOf(IntegratedSetup.get(context)) }

    // Decide the first root screen from the setup phase, before children
    // compose: the dashboard hosts every phase now (the first-run muse
    // settings live in its page), so it is always the first root.
    remember {
        DashboardNav.root.value = DashboardNav.Root.DASHBOARD
        true
    }
    val root by DashboardNav.root.collectAsStateWhileVisible()

    // Voice gate: which root is in front.
    LaunchedEffect(root) {
        VoiceGate.dashboardForeground = root == DashboardNav.Root.DASHBOARD
        VoiceGate.museForeground = root == DashboardNav.Root.MUSE
        VoiceGate.refresh()
        // The dashboard's WebView is deliberately NOT released when
        // the muse-echo screen comes forward (this reverses the
        // round-2 lightweighting release): destroying it made every
        // return to the dashboard rebuild the WebView and reload the
        // whole page, which showed a half-built in-between screen
        // and made the switch slow. The view now stays alive,
        // paused, behind the muse screen (see DashboardScreen's
        // hidden-state pause), and returning shows the page exactly
        // as it was left. Its memory is still handed back under
        // real pressure: GadgetService's onTrimMemory releases it
        // through WebViewTrimPolicy (round 8), and the dashboard
        // then rebuilds it on return, as before.
        // A root switch releases the previous screen's decoded
        // images promptly (round-6 lightweighting, see ImageCache).
        com.rusty.museecho.gadget.ImageCache.advanceGeneration()
    }

    // Phase 0: ask the dashboard page to open its settings panel in the
    // first-run muse mode, retrying until the page acknowledges (it may
    // still be loading). The page function is idempotent and also closes
    // the page's own first-run wizard if that got in front first.
    LaunchedEffect(phase) {
        if (phase != IntegratedSetup.PAIRING) return@LaunchedEffect
        while (true) {
            val wv = DashboardWebViewHolder.webView
            if (wv != null) {
                val r = evalJs(wv, "(window.__openMuseFirstRun ? window.__openMuseFirstRun() : 'no')")
                if (r == "\"done\"") break
            }
            delay(400)
        }
    }

    // Phase PAIRING → MODELS: the first-run muse settings were closed
    // (either button) — advance the phase only. Assigning `phase`
    // cancels this very effect (it is keyed on phase), so any follow-up
    // placed after the assignment would silently never run; opening
    // the model step therefore lives in the MODELS entry effect below,
    // not here.
    LaunchedEffect(phase) {
        if (phase != IntegratedSetup.PAIRING) return@LaunchedEffect
        DashboardNav.firstRunClosedEvents.drop(1).collect {
            val next = SetupPhase.next(IntegratedSetup.PAIRING)
            IntegratedSetup.set(context, next)
            phase = next
        }
    }

    // Phase MODELS entry: ask the dashboard page to open its settings
    // panel in the first-run models mode, retrying until the page
    // acknowledges (it may still be loading). The page function is
    // idempotent. Also resumes here if the app was restarted in the
    // middle of the first launch.
    LaunchedEffect(phase) {
        if (phase != IntegratedSetup.MODELS) return@LaunchedEffect
        while (true) {
            val wv = DashboardWebViewHolder.webView
            if (wv != null) {
                val r = evalJs(wv, "(window.__openModelsFirstRun ? window.__openModelsFirstRun() : 'no')")
                if (r == "\"done\"") break
            }
            delay(400)
        }
    }

    // Phase MODELS → DASHBOARD_SETTINGS: the model step was closed
    // (either button — downloading is offered, not forced, and a
    // download in progress keeps running on the bridge's scope) —
    // advance the phase only; opening the dashboard's settings lives
    // in the next phase's entry effect, not here.
    LaunchedEffect(phase) {
        if (phase != IntegratedSetup.MODELS) return@LaunchedEffect
        DashboardNav.modelsClosedEvents.drop(1).collect {
            val next = SetupPhase.next(IntegratedSetup.MODELS)
            IntegratedSetup.set(context, next)
            phase = next
        }
    }

    // Phase DASHBOARD_SETTINGS entry: show the dashboard with its own
    // settings opened on its normal tabs. Also resumes here if the app
    // was restarted in the middle of the first launch.
    LaunchedEffect(phase) {
        if (phase != IntegratedSetup.DASHBOARD_SETTINGS) return@LaunchedEffect
        DashboardNav.openDashboard()
        // The first-run panel has just closed; reopen as the normal
        // dashboard settings.
        delay(600)
        DashboardNav.openDashboardSettings()
    }

    // Phase DASHBOARD_SETTINGS → DONE: the dashboard's settings (panel
    // close/save, or its own first-run wizard) reported done through
    // the bridge.
    LaunchedEffect(phase) {
        if (phase != IntegratedSetup.DASHBOARD_SETTINGS) return@LaunchedEffect
        DashboardNav.configuredEvents.drop(1).collect {
            phase = SetupPhase.next(IntegratedSetup.DASHBOARD_SETTINGS)
            IntegratedSetup.set(context, phase)
        }
    }

    // Muse showing a card/picture, or a timer ringing, brings the
    // muse-echo screen forward over the dashboard. A conversation no
    // longer does: talking from the dashboard stays on the dashboard
    // (the user asked for that explicitly), and the dashboard's own
    // caption overlay — fed by the push below — shows the exchange.
    // Turns started on the muse-echo screen are unaffected: this only
    // ever ran while the dashboard was in front.
    val gadgetScreen by GadgetState.screen.collectAsStateWhileVisible()
    val ringing by GadgetState.ringing.collectAsStateWhileVisible()
    LaunchedEffect(gadgetScreen, ringing) {
        if (root != DashboardNav.Root.DASHBOARD) return@LaunchedEffect
        if (gadgetScreen !is Screen.Idle || ringing) DashboardNav.openMuse()
    }

    // Push the live conversation state to the dashboard page whenever
    // it changes: its caption overlay follows the conversation, and
    // the page pauses its animations while on-device transcription
    // runs. This is a push, not the settings poll — 3 s is far too
    // slow to follow a conversation. The page also pulls once on load
    // (MuseBridge.getLiveCaptions), so a missed push self-heals.
    // Frame-throttled (round-8 lightweighting): the push used to
    // re-run on every caption state change — several pushes can
    // land inside one display frame during a busy turn, each
    // paying a JS bridge crossing for pixels nobody can see yet.
    // Now the loop samples once per frame and pushes only when
    // the caption JSON actually changed, so the bridge is crossed
    // at most at the display's own rate. The WebView is re-read
    // each frame (it can be destroyed and rebuilt under memory
    // pressure, round-8 item 29); a null view just skips the push
    // without consuming the change.
    LaunchedEffect(root) {
        if (root != DashboardNav.Root.DASHBOARD) return@LaunchedEffect
        var lastPushed: String? = null
        while (true) {
            withFrameNanos { }
            val json = LiveCaptions.json()
            if (json == lastPushed) continue
            val wv = DashboardWebViewHolder.webView ?: continue
            lastPushed = json
            wv.post { wv.evaluateJavascript("if (window.__museLive) window.__museLive($json)", null) }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF060A16))) {
        when (root) {
            DashboardNav.Root.DASHBOARD -> DashboardScreen()
            DashboardNav.Root.MUSE -> {
                Box(Modifier.fillMaxSize()) {
                    // Arriving here from the dashboard pager (or an incoming
                    // conversation) always lands on the muse-echo home
                    // screen; the setup panel never auto-opens here (the
                    // first-launch pairing settings live in the dashboard
                    // page now).
                    MuseEchoApp(actions, autoOpenSetup = false)
                    MusePager(Modifier.align(Alignment.BottomEnd))
                }
            }
        }
        // News articles open in the in-app article viewer, on top of
        // whichever root screen is showing (renders nothing while closed).
        ArticleOverlay()
        // Muse Home's own GitHub auto-update offer, on top of whichever
        // root screen is showing (renders nothing unless a newer Muse
        // Home release exists and the auto-update setting is on).
        GithubUpdateGate()
        // First-launch offer to download the wake-word model (without it
        // the wake word — and with it the mic waveform, which is fed by
        // the wake listener — can never start). Hosted here so it appears
        // over the dashboard, but only once the first-run phases are
        // DONE: during the pairing and dashboard-settings phases the
        // page's own panels are in front, and the offer must not stack
        // on top of them. The phase flow is driven by page bridge
        // events, which the not-yet-composed gate cannot block, so this
        // ordering cannot deadlock the first run; on later launches the
        // phase is DONE from the start and an unanswered offer appears
        // at launch, as in the standalone. Renders nothing once
        // answered or when the model is present.
        if (phase == IntegratedSetup.DONE) {
            WakeModelGate(actions)
        }
        // Pairing hand-off requested from the dashboard page's muse
        // settings (QR dialogs + the export folder picker).
        PairingActionHost(actions)
    }
}

/**
 * Hosts the pairing hand-off UI the dashboard page can ask for through
 * MuseSettingsBridge (which flips [PairingActions]): the QR receive
 * and send dialogs, and the pairing-info export's folder picker — the
 * same OpenDocumentTree flow and the same export the native SetupPanel
 * runs, with the result reported back for the page to poll.
 */
@Composable
private fun PairingActionHost(actions: UiActions) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val qrReceive by PairingActions.qrReceiveOpen.collectAsStateWhileVisible()
    val qrSend by PairingActions.qrSendOpen.collectAsStateWhileVisible()
    val exportRequested by PairingActions.exportRequested.collectAsStateWhileVisible()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        PairingActions.exportPickerDone()
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        scope.launch {
            val (written, error) = actions.exportPairing(uri.toString())
            PairingActions.setExportMessage(
                error ?: "ペアリング情報を書き出しました（${written.joinToString("、")}）。" +
                    "これらのファイルはペアリングの鍵そのものです。取り扱いに注意してください。" +
                    "同じ情報を2台で同時に使わないでください（移した先で使うときは、元の端末のアプリは止めてください）。",
            )
        }
    }
    LaunchedEffect(exportRequested) {
        if (exportRequested) exportLauncher.launch(null)
    }
    if (qrReceive) PairingQrReceiveDialog(onDismiss = { PairingActions.closeQrReceive() })
    if (qrSend) PairingQrSendDialog(onDismiss = { PairingActions.closeQrSend() })
}

/**
 * evaluateJavascript as a suspending call; null if the view went away.
 * The timeout matters: a WebView destroyed before its callback fires
 * (the holder releases it when the root switches) never calls back,
 * and without a bound the first-run retry loops that await this
 * would hang forever instead of retrying against the rebuilt view.
 */
private suspend fun evalJs(wv: android.webkit.WebView, js: String): String? =
    kotlinx.coroutines.withTimeoutOrNull(3_000) {
        suspendCancellableCoroutine { cont ->
            wv.post {
                wv.evaluateJavascript(js) { r -> if (cont.isActive) cont.resume(r) }
            }
        }
    }

/**
 * The dashboard's pager, mirrored on the muse-echo screen: same size,
 * colours and white line icons as the page's #pager (80x42 buttons, 12dp
 * radius, 8dp gaps, 20dp from the right, 12dp from the bottom; selected =
 * green border/glow on a deep green-teal fill). Home / music / radio jump
 * to the dashboard page of that name; the muse button is the selected one
 * here and does nothing when tapped.
 */
@Composable
private fun MusePager(modifier: Modifier = Modifier) {
    Row(
        modifier.padding(end = 20.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MusePagerButton(selected = false, onClick = { DashboardNav.goDashboardPage("dash") }) {
            PagerIcon(PagerIconKind.HOME)
        }
        MusePagerButton(selected = false, onClick = { DashboardNav.goDashboardPage("music") }) {
            PagerIcon(PagerIconKind.MUSIC)
        }
        MusePagerButton(selected = false, onClick = { DashboardNav.goDashboardPage("radio") }) {
            PagerIcon(PagerIconKind.RADIO)
        }
        MusePagerButton(selected = true, onClick = {}) {
            PagerIcon(PagerIconKind.MUSE)
        }
    }
}

@Composable
private fun MusePagerButton(selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(width = 80.dp, height = 42.dp)
            .drawBehind {
                if (selected) {
                    // The page's selected glow: 0 0 0 1px rgba(87,230,163,.6),
                    // 0 0 14px rgba(87,230,163,.25).
                    val grow = 3.dp.toPx()
                    val r = 15.dp.toPx()
                    val tl = Offset(-grow, -grow)
                    val sz = Size(size.width + grow * 2, size.height + grow * 2)
                    drawRoundRect(Color(87, 230, 163, 64), tl, sz, CornerRadius(r, r))
                    drawRoundRect(Color(87, 230, 163, 153), tl, sz, CornerRadius(r, r), style = Stroke(1.dp.toPx()))
                }
            }
            .clip(shape)
            .background(if (selected) Color(24, 60, 54, 191) else Color(10, 16, 34, 158))
            .border(1.dp, if (selected) Color(0xFF57E6A3) else Color(255, 255, 255, 56), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { icon() }
}

private enum class PagerIconKind { HOME, MUSIC, RADIO, MUSE }

/** The page pager's white line icons, drawn from the same SVG paths (24x24 viewBox, stroke 1.8). */
@Composable
private fun PagerIcon(kind: PagerIconKind) {
    Canvas(Modifier.size(23.dp)) {
        val s = size.width / 24f
        fun p(build: Path.() -> Unit) = Path().apply(build)
        val stroke = Stroke(width = 1.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun path(path: Path) = drawPath(path, Color.White, style = stroke)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(Color.White, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), 1.8f * s, StrokeCap.Round)
        when (kind) {
            PagerIconKind.HOME -> {
                path(p { moveTo(3.5f * s, 11.2f * s); lineTo(12f * s, 4f * s); lineTo(20.5f * s, 11.2f * s) })
                path(p {
                    moveTo(5.8f * s, 9.8f * s); lineTo(5.8f * s, 20f * s); lineTo(18.2f * s, 20f * s); lineTo(18.2f * s, 9.8f * s)
                })
                path(p {
                    moveTo(9.8f * s, 20f * s); lineTo(9.8f * s, 14.8f * s); lineTo(14.2f * s, 14.8f * s); lineTo(14.2f * s, 20f * s)
                })
            }
            PagerIconKind.MUSIC -> {
                path(p {
                    moveTo(9.5f * s, 18.2f * s); lineTo(9.5f * s, 6.4f * s); lineTo(20f * s, 4.2f * s); lineTo(20f * s, 15.8f * s)
                })
                drawCircle(Color.White, 2.7f * s, Offset(6.8f * s, 18.2f * s), style = stroke)
                drawCircle(Color.White, 2.7f * s, Offset(17.3f * s, 15.8f * s), style = stroke)
            }
            PagerIconKind.RADIO -> {
                line(3.5f, 20.5f, 17.5f, 6.5f)
                drawRoundRect(
                    Color.White,
                    Offset(3f * s, 11f * s),
                    Size(18f * s, 9f * s),
                    CornerRadius(1.6f * s, 1.6f * s),
                    style = stroke,
                )
                drawCircle(Color.White, 1.9f * s, Offset(8.2f * s, 15.5f * s), style = stroke)
                line(13.2f, 14f, 18.2f, 14f)
                line(13.2f, 17f, 18.2f, 17f)
            }
            PagerIconKind.MUSE -> {
                line(12f, 3f, 12f, 21f)
                line(4.2f, 7.5f, 19.8f, 16.5f)
                line(19.8f, 7.5f, 4.2f, 16.5f)
            }
        }
    }
}
