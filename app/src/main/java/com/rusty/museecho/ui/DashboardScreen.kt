package com.rusty.museecho.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.rusty.museecho.gadget.VoiceGate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Navigation between the two root screens of the integrated app, plus the
 * one-shot requests that cross between them. The dashboard page talks to
 * native through the MuseBridge JavascriptInterface (DashboardScreen); the
 * integrated root (IntegratedRoot) collects [root] and the event counters.
 */
object DashboardNav {
    enum class Root { DASHBOARD, MUSE }

    val root = MutableStateFlow(Root.MUSE)

    /** Incremented each time the dashboard reports its setup was completed/closed. */
    val configuredEvents = MutableStateFlow(0)

    /** Incremented when the first-run muse settings panel is closed (either button). */
    val firstRunClosedEvents = MutableStateFlow(0)

    /** Incremented when the first-run model-download step is closed (either button). */
    val modelsClosedEvents = MutableStateFlow(0)

    /** A dashboard page mode ("dash"/"music"/"radio") waiting to be shown. */
    @Volatile
    private var pendingPageMode: String? = null

    fun openMuse() {
        root.value = Root.MUSE
    }

    fun openDashboard() {
        root.value = Root.DASHBOARD
    }

    /**
     * Switch to the dashboard and have its page show [mode] — used by the
     * pager rendered on the muse-echo screen. The mode is also kept as
     * pending: the page pulls it during its boot (before its first
     * show()) so a recreated page paints [mode] from the first frame,
     * and DashboardScreen's backstop loop applies it if the page was
     * already up but somehow missed both chances.
     */
    fun goDashboardPage(mode: String) {
        pendingPageMode = mode
        root.value = Root.DASHBOARD
        DashboardWebViewHolder.webView?.let { wv ->
            wv.post { wv.evaluateJavascript("if (window.show) show('$mode')", null) }
        }
    }

    fun consumePendingPageMode(): String? {
        val m = pendingPageMode
        pendingPageMode = null
        return m
    }

    fun dashboardConfigured() {
        configuredEvents.value += 1
    }

    fun firstRunMuseClosed() {
        firstRunClosedEvents.value += 1
    }

    fun firstRunModelsClosed() {
        modelsClosedEvents.value += 1
    }

    /** Ask the dashboard page to open its settings panel (the gear button). */
    fun openDashboardSettings() {
        val wv = DashboardWebViewHolder.webView ?: return
        wv.post {
            wv.evaluateJavascript(
                "(function(){var g=document.getElementById('gear'); if(g) g.click();})()",
                null,
            )
        }
    }
}

/**
 * The live conversation state as one JSON object, shared by the
 * bridge pull ([MuseBridge.getLiveCaptions]) and the push from
 * IntegratedRoot (window.__museLive in the page): the talk state, what
 * was heard, Muse's reply so far, whether on-device transcription
 * is running, and the on-screen reason when the last note fell back
 * to audio (see GadgetState.audioFallback). This is the same state
 * the muse-echo screen's captions render from (GadgetState), so the
 * dashboard's caption overlay shows the same exchange.
 */
object LiveCaptions {
    fun json(): String = org.json.JSONObject()
        .put("talk", com.rusty.museecho.gadget.GadgetState.talk.value.name)
        .put("heard", com.rusty.museecho.gadget.GadgetState.heard.value)
        .put("reply", com.rusty.museecho.gadget.GadgetState.reply.value)
        .put("speaking", com.rusty.museecho.gadget.GadgetState.speaking.value)
        .put("transcribing", com.rusty.museecho.gadget.GadgetState.transcribing.value)
        .put("audioFallback", com.rusty.museecho.gadget.GadgetState.audioFallback.value ?: "")
        .toString()
}

/** The page side of the bridge: window.MuseBridge in the dashboard page. */
class MuseBridge(context: Context) {
    private val appContext = context.applicationContext
    private val settings = MuseSettingsBridge(context)

    /**
     * The first-launch setup phase (see SetupPhase / IntegratedSetup
     * in IntegratedRoot.kt — the same SharedPreferences store, read
     * directly because IntegratedSetup is file-private there). The
     * page reads this once at boot: while setup is unfinished it
     * covers the home screen with a plain overlay until the
     * first-run settings panel opens, so the home never flashes
     * between the page's first paint and the panel's arrival.
     */
    @JavascriptInterface
    fun setupPhase(): Int =
        appContext.getSharedPreferences("integrated", Context.MODE_PRIVATE)
            .getInt("setup_phase", SetupPhase.PAIRING)

    @JavascriptInterface
    fun openMuse() = DashboardNav.openMuse()

    /**
     * The dashboard page mode a muse-screen pager tap asked for
     * ([DashboardNav.goDashboardPage]), or "" when none is waiting.
     * The page pulls this once during its boot, before its first
     * show(), so the first frame it paints is already the requested
     * screen. Before this pull existed, the page booted into its
     * persisted mode (the screen the user had left) and the backstop
     * loop in DashboardScreen applied the requested mode only after
     * its 600 ms delay and a readiness poll — the previous screen
     * flashed on every muse → dashboard pager jump. Consuming the
     * pending mode here is safe in every ordering: if the show()
     * that goDashboardPage posted to a still-living view already
     * applied it, the page's persisted mode equals it, so applying
     * it again at boot is the same screen.
     */
    @JavascriptInterface
    fun pendingPageMode(): String = DashboardNav.consumePendingPageMode() ?: ""

    /** All muse-echo settings as JSON, for the dashboard settings panel's ミューズエコー tab. */
    @JavascriptInterface
    fun getMuseSettings(): String = settings.getSettingsJson()

    /**
     * The batched settings read (round-7 lightweighting, item 17):
     * one call returning every setting the embedded muse panel
     * needs, as one JSON object. Same payload as [getMuseSettings];
     * the page's panel-open path should call THIS so the contract
     * (one call, all settings) is explicit at the bridge surface.
     */
    @JavascriptInterface
    fun getAllMuseSettings(): String = settings.getAllSettingsJson()

    /** Writes one muse-echo setting (same stores as the native SetupPanel). Returns a message or "". */
    @JavascriptInterface
    fun setMuseSetting(key: String, value: String): String = settings.setSetting(key, value)

    /** Runs a muse-echo action (pairing, token page, tests, update…). Returns a message or "". */
    @JavascriptInterface
    fun museAction(action: String, arg: String): String = settings.runAction(action, arg)

    /** Mic-off state only, for the dashboard home's mic toggle button. */
    @JavascriptInterface
    fun micOff(): Boolean = settings.micOff()

    /**
     * The live conversation captions as JSON (see [LiveCaptions]), for
     * the page's initial sync; afterwards IntegratedRoot pushes every
     * change through window.__museLive.
     */
    @JavascriptInterface
    fun getLiveCaptions(): String = LiveCaptions.json()

    @JavascriptInterface
    fun onScreen(mode: String) {
        if (mode != VoiceGate.dashboardScreen) {
            VoiceGate.dashboardScreen = mode
            VoiceGate.refresh()
        }
    }

    @JavascriptInterface
    fun onAudioPlaying(playing: Boolean) {
        if (playing != VoiceGate.audioPlaying) {
            VoiceGate.audioPlaying = playing
            VoiceGate.refresh()
        }
    }

    @JavascriptInterface
    fun onDashboardConfigured() = DashboardNav.dashboardConfigured()

    /** The first-run muse settings panel was closed; advance the first-launch flow. */
    @JavascriptInterface
    fun onFirstRunMuseClosed() = DashboardNav.firstRunMuseClosed()

    /** The first-run model-download step was closed; advance the first-launch flow. */
    @JavascriptInterface
    fun onFirstRunModelsClosed() = DashboardNav.firstRunModelsClosed()
}

/**
 * Holds the dashboard WebView for the process's lifetime. It used to
 * be destroyed whenever the muse-echo screen came forward (round-2
 * lightweighting) and rebuilt on return — but the rebuild reloaded
 * the whole page, which showed a half-built in-between screen and
 * made switching back slow, so the view is now kept alive, paused,
 * behind the muse screen (see DashboardScreen's hidden-state pause),
 * and returning shows the page exactly as it was left. The accepted
 * trade is the memory: the page — a full Chromium with its decoded
 * images and JS heap — stays resident while the muse screen is
 * shown. [release] remains as the safety valve for real memory
 * pressure only (GadgetService's onTrimMemory, through
 * WebViewTrimPolicy): after such a release, [get] builds a fresh
 * view and reloads the page, and the page's localStorage and
 * IndexedDB — on disk — survive, as before.
 */
object DashboardWebViewHolder {
    @Volatile
    var webView: WebView? = null
        private set

    /** Set by DashboardScreen while composed; starts the system file picker. */
    @Volatile
    var fileChooserStarter: ((Array<String>) -> Unit)? = null

    @Volatile
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null

    fun deliverFileResult(uris: List<Uri>) {
        pendingFileCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        pendingFileCallback = null
    }

    /**
     * Destroy the dashboard WebView and hand its memory back (see the
     * object doc). Called only under real memory pressure
     * (GadgetService's onTrimMemory, through WebViewTrimPolicy) —
     * never on a root switch; the next [get] recreates the view and
     * reloads the page.
     */
    fun release() {
        val wv: WebView?
        synchronized(this) {
            wv = webView
            webView = null
        }
        VoiceGate.pausePlaybackHook = null
        pendingFileCallback = null
        wv ?: return
        wv.post {
            (wv.parent as? ViewGroup)?.removeView(wv)
            runCatching { wv.stopLoading() }
            runCatching { wv.destroy() }
        }
    }

    /** Tell the page whether the dashboard is the visible screen (its periodic fetchers pause while it isn't). */
    fun setPageActive(active: Boolean) {
        val wv = webView ?: return
        wv.post { runCatching { wv.evaluateJavascript("if (window.__setDashActive) __setDashActive($active)", null) } }
    }

    /**
     * Pause/resume the WebView's timers (round-10 lightweighting,
     * item 9): while the dashboard is not displayed — another root
     * screen in front (the view now stays alive behind it, paused),
     * or the activity stopped with the
     * screen off — the page's JS timers, animations and rAF stop
     * burning CPU on a page nobody can see. [android.webkit.WebView.pauseTimers]
     * is process-wide for WebViews; that is safe here because the
     * only other WebView (the article viewer's) is never on screen
     * at the same time as a hidden dashboard needs its timers.
     * onPause/onResume ride along so the renderer also drops its
     * own work; the page's state (DOM, storage, scroll) is kept —
     * only its clocks stop. Null-checked throughout: since round 9
     * the view is created lazily and may not exist yet.
     */
    fun setTimersPaused(paused: Boolean) {
        val wv = webView ?: return
        wv.post {
            runCatching {
                if (paused) {
                    wv.onPause()
                    wv.pauseTimers()
                } else {
                    wv.onResume()
                    wv.resumeTimers()
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun get(context: Context): WebView {
        webView?.let { return it }
        synchronized(this) {
            webView?.let { return it }
            val wv = WebView(context)
            wv.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                @Suppress("DEPRECATION")
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = true
                allowContentAccess = true
                // The page does its own fit() scaling of a fixed 960x480
                // stage, so the WebView must not add overview zoom: with
                // these on, the Echo Show 5's old WebView double-scaled
                // the page and clipped both edges.
                loadWithOverviewMode = false
                useWideViewPort = false
                // The page plays phone-uploaded tracks from the loopback
                // upload server (http://127.0.0.1:8932/...).
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }
            wv.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url ?: return false
                    // In-page asset loads stay in the WebView; real http(s)
                    // navigations (news articles) open in the in-app
                    // article viewer (ArticleViewer.kt), like the standalone
                    // app, so the dashboard itself is never navigated away.
                    if (url.scheme == "http" || url.scheme == "https") {
                        ArticleState.open(url.toString())
                        return true
                    }
                    return false
                }
            }
            wv.webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    view: WebView,
                    callback: ValueCallback<Array<Uri>>,
                    params: FileChooserParams,
                ): Boolean {
                    // A folder input (webkitdirectory) needs the document
                    // tree picker: the plain document picker has no "use
                    // this folder" button, so a folder could never be
                    // chosen. Mode 2 (MODE_OPEN_FOLDER) is what Chromium
                    // reports for a webkitdirectory input; the public SDK
                    // hides the constant (same route as the standalone).
                    if (params.mode == 2) {
                        callback.onReceiveValue(null)
                        if (!com.rusty.museecho.dashboard.PhoneUpload.pickFolder()) {
                            // No picker wired up: report the chooser as handled
                            // with no result rather than leaving it dangling.
                        }
                        return true
                    }
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = callback
                    val types = params.acceptTypes?.filter { it.isNotBlank() }?.toTypedArray()
                        ?.takeIf { it.isNotEmpty() } ?: arrayOf("*/*")
                    val starter = fileChooserStarter
                    if (starter == null) {
                        deliverFileResult(emptyList())
                        return true
                    }
                    runCatching { starter(types) }.onFailure { deliverFileResult(emptyList()) }
                    return true
                }

                // Links with target=_blank: load them like normal links (the
                // WebViewClient above routes http(s) into the article viewer).
                override fun onCreateWindow(
                    view: WebView,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?,
                ): Boolean {
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val temp = WebView(view.context)
                    temp.webViewClient = object : WebViewClient() {
                        override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) {
                            if (url.startsWith("http")) {
                                ArticleState.open(url)
                            } else {
                                view.loadUrl(url)
                            }
                            v.stopLoading()
                            v.destroy()
                        }
                    }
                    transport.webView = temp
                    resultMsg.sendToTarget()
                    return true
                }
            }
            wv.addJavascriptInterface(MuseBridge(context), "MuseBridge")
            // Phone upload (window.EchoBridge): start the LAN upload server
            // and expose the same bridge surface as the standalone app. The
            // page still detects MuseBridge and keeps its own speech
            // recognition disabled.
            com.rusty.museecho.dashboard.PhoneUpload.ensureStarted(context)
            wv.addJavascriptInterface(
                com.rusty.museecho.dashboard.EchoBridge(context),
                "EchoBridge",
            )
            wv.loadUrl("file:///android_asset/dashboard/index.html")
            webView = wv
            // Voice turns starting over the dashboard's music/radio
            // pause the page's players (see VoiceGate.pausePlayback).
            VoiceGate.pausePlaybackHook = {
                wv.post { wv.evaluateJavascript("if (window.pauseAllPlayers) pauseAllPlayers()", null) }
            }
            return wv
        }
    }
}

/** The dashboard (Echo Show web page) as a full-screen composable. */
@Composable
fun DashboardScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var fileCallbackArmed by remember { mutableStateOf(false) }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> DashboardWebViewHolder.deliverFileResult(uris) }

    // Folder import for the phone-upload feature: the page's
    // EchoBridge.pickFolder() lands here; the chosen tree is copied into
    // the upload server's track storage by PhoneUpload.
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            com.rusty.museecho.dashboard.PhoneUpload.importFolderTree(context, uri)
        }
    }

    DisposableEffect(Unit) {
        DashboardWebViewHolder.fileChooserStarter = { types ->
            fileCallbackArmed = true
            runCatching { fileLauncher.launch(types) }
                .onFailure { DashboardWebViewHolder.deliverFileResult(emptyList()) }
        }
        com.rusty.museecho.dashboard.PhoneUpload.folderPickerStarter = {
            runCatching {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                i.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                        or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
                )
                folderLauncher.launch(i)
                true
            }.getOrDefault(false)
        }
        // The dashboard is the visible screen: its page may run its
        // periodic weather/news/today/calendar fetchers. When this
        // screen leaves composition the page is told to pause them
        // (the view itself stays alive behind the muse screen, its
        // timers paused — see the holder's doc).
        DashboardWebViewHolder.setPageActive(true)
        DashboardWebViewHolder.setTimersPaused(false)
        onDispose {
            DashboardWebViewHolder.setPageActive(false)
            DashboardWebViewHolder.setTimersPaused(true)
            DashboardWebViewHolder.fileChooserStarter = null
            com.rusty.museecho.dashboard.PhoneUpload.folderPickerStarter = null
        }
    }

    // Screen off / activity stopped (round-10, item 9): the
    // dashboard may stay composed while the display sleeps (the
    // Echo sits on its home screen all night) — pause the page's
    // timers for exactly that span and resume them on STARTED.
    // The lifecycle is the activity's, and this composable only
    // exists while the dashboard is the front root, so STARTED
    // here always means "dashboard displayed again".
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> DashboardWebViewHolder.setTimersPaused(true)
                androidx.lifecycle.Lifecycle.Event.ON_START -> DashboardWebViewHolder.setTimersPaused(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Deferred WebView creation (round-9 lightweighting, item 4):
    // the WebView — a full Chromium renderer — used to be built at
    // first composition, while the launch permission flow and the
    // service startup were still running and competing for the
    // same CPU and memory. Now the screen composes first (a plain
    // dark box in the dashboard's own background colour), and the
    // holder's WebView is created one frame later. Everything
    // downstream already tolerates the view not existing yet:
    // IntegratedRoot's phase effects and caption loop re-read
    // DashboardWebViewHolder.webView and retry while it is null.
    var webView by remember { mutableStateOf<WebView?>(null) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        webView = DashboardWebViewHolder.get(context)
    }

    // Backstop for the voice gate: the page pushes screen/playback changes
    // through the bridge, but poll as well so a missed push can't leave the
    // wake word listening over music (or silent on the home screen).
    LaunchedEffect(webView) {
        val wv = webView ?: return@LaunchedEffect
        // A (re)created view starts with timers running; make that
        // explicit (round-10, item 9) so a pause recorded against
        // its destroyed predecessor can't stick to it — pauseTimers
        // is process-wide.
        DashboardWebViewHolder.setTimersPaused(false)
        // A pager tap on the muse-echo screen may have asked for a page
        // mode before this screen (re)composed; apply it once the page
        // is up. The page itself normally consumes the mode during its
        // boot (MuseBridge.pendingPageMode, before its first show()),
        // so it paints the requested screen from the first frame and
        // this loop finds nothing waiting; this stays as the backstop
        // for a page that booted before the bridge existed or missed
        // the pull. After a WebView recreation (the holder released
        // the view under memory pressure) the page takes a
        // while to come back, so the mode is only consumed once
        // window.show exists — consuming it earlier would lose it.
        delay(600)
        while (true) {
            val ready = suspendCancellableCoroutine<String?> { cont ->
                wv.evaluateJavascript("String(typeof window.show)") { r ->
                    if (cont.isActive) cont.resume(r)
                }
            }
            if (ready == "\"function\"") {
                DashboardNav.consumePendingPageMode()?.let { m ->
                    wv.evaluateJavascript("show('$m')", null)
                }
            }
            delay(2_500)
            wv.evaluateJavascript(
                "String(window.audioPlayingNow ? audioPlayingNow() : false)",
            ) { result ->
                val playing = result == "\"true\""
                if (playing != VoiceGate.audioPlaying) {
                    VoiceGate.audioPlaying = playing
                    VoiceGate.refresh()
                }
            }
            wv.evaluateJavascript(
                "String(window.store && store.mode ? store.mode : 'dash')",
            ) { result ->
                val mode = result.trim('"')
                if (mode.isNotEmpty() && mode != VoiceGate.dashboardScreen) {
                    VoiceGate.dashboardScreen = mode
                    VoiceGate.refresh()
                }
            }
        }
    }

    val wv = webView
    if (wv != null) {
        AndroidView(
            factory = { wv },
            modifier = Modifier.fillMaxSize(),
            onRelease = { v ->
                // Detach without destroying: the holder keeps the page alive.
                (v.parent as? ViewGroup)?.removeView(v)
            },
        )
    } else {
        // One frame of the dashboard's own background while the
        // WebView is built (see the deferral note above).
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF060A16)))
    }
}
