package com.rusty.museecho.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.ViewGroup
import android.widget.Toast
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
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * One-shot requests that cross between the native side and the
 * dashboard page. The page talks to native through the MuseBridge
 * JavascriptInterface (below); MainActivity collects
 * [configuredEvents] to finish the first-launch flow.
 */
object DashboardNav {
    /** Incremented each time the dashboard reports its setup was completed/closed. */
    val configuredEvents = MutableStateFlow(0)

    /** A dashboard page mode ("dash"/"music"/"radio"/"alarm") waiting to be shown. */
    @Volatile
    private var pendingPageMode: String? = null

    fun consumePendingPageMode(): String? {
        val m = pendingPageMode
        pendingPageMode = null
        return m
    }

    fun dashboardConfigured() {
        configuredEvents.value += 1
    }

    /** Ask the dashboard page to open its settings panel (the pager's settings button). */
    fun openDashboardSettings() {
        val wv = DashboardWebViewHolder.webView ?: return
        wv.post {
            wv.evaluateJavascript(
                "(function(){var g=document.getElementById('pager-settings'); if(g) g.click();})()",
                null,
            )
        }
    }
}

/** The page side of the bridge: window.MuseBridge in the dashboard page. */
class MuseBridge(context: Context) {
    private val appContext = context.applicationContext

    /**
     * The first-launch setup phase (see [SetupPhase]; the store is
     * the "integrated" SharedPreferences, whose "setup_phase" value
     * MainActivity owns). The page reads this once at boot: while
     * setup is unfinished it covers the home screen with a plain
     * overlay until the first-run settings panel opens, so the home
     * never flashes between the page's first paint and the panel's
     * arrival.
     */
    @JavascriptInterface
    fun setupPhase(): Int =
        appContext.getSharedPreferences("integrated", Context.MODE_PRIVATE)
            .getInt("setup_phase", SetupPhase.DASHBOARD_SETTINGS)

    /**
     * A page mode asked for from the native side, or "" when none is
     * waiting. The page pulls this once during its boot, before its
     * first show(), so the first frame it paints is already the
     * requested screen. Consuming the pending mode here is safe in
     * every ordering: applying the same mode again at boot is the
     * same screen.
     */
    @JavascriptInterface
    fun pendingPageMode(): String = DashboardNav.consumePendingPageMode() ?: ""

    /** The dashboard's setup panel (or first-run wizard) was closed after configuring. */
    @JavascriptInterface
    fun onDashboardConfigured() = DashboardNav.dashboardConfigured()

    /**
     * Open the Muse conversation screen (the echo-muse port, §91).
     * That stack targets Android 11 (the Echo Show 5's LineageOS 18)
     * and newer, so on older systems the tap is answered with a
     * notice instead of a crash course through API-30 calls.
     */
    @JavascriptInterface
    fun openMuse() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(
                    appContext,
                    "ミューズ会話は Android 11 以降の端末で使えます",
                    Toast.LENGTH_LONG,
                ).show()
            }
            return
        }
        val intent = Intent(appContext, jp.nuits.echomuse.ui.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
    }
}

/**
 * Holds the dashboard WebView for the process's lifetime. The view
 * is created lazily (see DashboardScreen's deferral) and kept alive
 * across the activity's life; [release] remains as the safety valve
 * for real memory pressure only: after such a release, [get] builds
 * a fresh view and reloads the page, and the page's localStorage
 * and IndexedDB — on disk — survive, as before.
 */
object DashboardWebViewHolder {
    @Volatile
    var webView: WebView? = null
        private set

    /**
     * True while the WebView is showing the first-run bootstrap
     * page (first-run.html) instead of the full dashboard. Set when
     * the view is built; cleared by [loadFullDashboard], which the
     * setup-completion event triggers exactly once.
     */
    @Volatile
    private var showingBootstrap = false

    /**
     * Move the WebView from the first-run bootstrap to the full
     * dashboard page. Called when the page reports its setup was
     * completed (MuseBridge.onDashboardConfigured): on the
     * bootstrap that is the moment setup was saved/closed, and the
     * full page — which boots with the phase already DONE — takes
     * over from there. A no-op whenever the full page is already
     * showing, so ordinary settings-panel closes (which report the
     * same event) never reload anything.
     */
    fun loadFullDashboard() {
        val wv = webView ?: return
        synchronized(this) {
            if (!showingBootstrap) return
            showingBootstrap = false
        }
        wv.post { wv.loadUrl("file:///android_asset/dashboard/index.html") }
    }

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
     * Destroy the dashboard WebView and hand its memory back (see
     * the object doc). Called only under real memory pressure; never
     * on a screen switch.
     */
    fun release() {
        val wv: WebView?
        synchronized(this) {
            wv = webView
            webView = null
        }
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
     * item 9): while the dashboard is not displayed — the activity
     * stopped with the screen off — the page's JS timers,
     * animations and rAF stop burning CPU on a page nobody can see.
     * [android.webkit.WebView.pauseTimers] is process-wide for
     * WebViews; that is safe here because the only other WebView
     * (the article viewer's) is never on screen at the same time as
     * a hidden dashboard needs its timers. onPause/onResume ride
     * along so the renderer also drops its own work; the page's
     * state (DOM, storage, scroll) is kept — only its clocks stop.
     * Null-checked throughout: the view is created lazily and may
     * not exist yet.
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
            // Weekly alarm (window.AlarmBridge): the native side owns
            // the schedule and the AlarmManager booking; the page's
            // alarm screen reads and edits it through this bridge.
            wv.addJavascriptInterface(
                com.rusty.museecho.alarm.AlarmBridge(context),
                "AlarmBridge",
            )
            // Phone upload (window.EchoBridge): start the LAN upload server
            // and expose the same bridge surface as the standalone app.
            com.rusty.museecho.dashboard.PhoneUpload.ensureStarted(context)
            wv.addJavascriptInterface(
                com.rusty.museecho.dashboard.EchoBridge(context),
                "EchoBridge",
            )
            // First run (setup phase not DONE): load the lightweight
            // bootstrap page — settings panel only — instead of the
            // full dashboard, so the panel opens without parsing
            // every screen's DOM and the whole core script. When the
            // bootstrap reports setup complete, MainActivity calls
            // loadFullDashboard() and this view moves to the full
            // page; every later launch loads the full page directly.
            val firstRun = SetupPhase.normalize(
                context.getSharedPreferences("integrated", Context.MODE_PRIVATE)
                    .getInt("setup_phase", SetupPhase.DASHBOARD_SETTINGS),
            ) != SetupPhase.DONE
            showingBootstrap = firstRun
            wv.loadUrl(
                if (firstRun) "file:///android_asset/dashboard/first-run.html"
                else "file:///android_asset/dashboard/index.html",
            )
            webView = wv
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
        // (the view itself stays alive, its timers paused — see the
        // holder's doc).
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
    // The lifecycle is the activity's, so STARTED here always means
    // "dashboard displayed again".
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
    // MainActivity's first-run loop re-reads
    // DashboardWebViewHolder.webView and retries while it is null.
    var webView by remember { mutableStateOf<WebView?>(null) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        webView = DashboardWebViewHolder.get(context)
        // A (re)created view starts with timers running; make that
        // explicit (round-10, item 9) so a pause recorded against
        // its destroyed predecessor can't stick to it — pauseTimers
        // is process-wide.
        DashboardWebViewHolder.setTimersPaused(false)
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
