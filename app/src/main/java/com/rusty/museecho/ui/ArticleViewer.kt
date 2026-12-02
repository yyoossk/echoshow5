package com.rusty.museecho.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-app article viewer for news links, the integrated counterpart of the
 * standalone app's article overlay: a full-screen view with its own
 * WebView, a dark top bar (#0B1530) with the page title and a big 「とじる」
 * pill, and back-key handling that walks the article history first and
 * then closes the viewer. Dashboard http(s) navigations are routed here
 * (see DashboardScreen) instead of leaving the app.
 */
object ArticleState {
    /** The article URL currently shown; null when the viewer is closed. */
    val url = MutableStateFlow<String?>(null)
    val title = MutableStateFlow("")

    @Volatile
    var webView: WebView? = null
        private set

    @Volatile
    private var loadedUrl: String? = null

    fun open(u: String) {
        title.value = ""
        url.value = u
    }

    fun close() {
        url.value = null
        title.value = ""
        loadedUrl = null
        webView?.let {
            runCatching { it.stopLoading() }
            runCatching { it.loadUrl("about:blank") }
        }
    }

    /** Back key: walk the article history first, then close. */
    fun back() {
        val wv = webView
        if (wv != null && wv.canGoBack()) wv.goBack() else close()
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun obtainWebView(context: Context): WebView {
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
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
            }
            wv.webViewClient = WebViewClient()
            wv.webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView, t: String?) {
                    if (t != null) title.value = t
                }
            }
            webView = wv
            return wv
        }
    }

    /** Loads [u] into the article WebView unless it is already showing it. */
    fun load(wv: WebView, u: String) {
        if (loadedUrl != u) {
            loadedUrl = u
            wv.loadUrl(u)
        }
    }
}

/** Full-screen article overlay; renders nothing while closed. */
@Composable
fun ArticleOverlay() {
    val url by ArticleState.url.collectAsStateWhileVisible()
    val context = LocalContext.current
    val wv = remember { ArticleState.obtainWebView(context) }
    val current = url ?: return

    BackHandler { ArticleState.back() }

    LaunchedEffect(current) { ArticleState.load(wv, current) }

    val title by ArticleState.title.collectAsStateWhileVisible()

    Column(Modifier.fillMaxSize().background(Color.White)) {
        // Top bar, same look as the standalone's article bar.
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B1530))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF22336B))
                    .border(1.dp, Color(0xFF4662A8), RoundedCornerShape(999.dp))
                    .clickable { ArticleState.close() }
                    .padding(horizontal = 22.dp, vertical = 8.dp),
            ) {
                Text("とじる", color = Color.White, fontSize = 16.sp)
            }
            Text(
                title,
                color = Color(0xFFC8D6F5),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp).weight(1f),
            )
        }
        AndroidView(
            factory = { wv },
            modifier = Modifier.fillMaxWidth().weight(1f),
            onRelease = { v ->
                // Detach without destroying: the holder keeps the view.
                (v.parent as? ViewGroup)?.removeView(v)
            },
        )
    }
}
