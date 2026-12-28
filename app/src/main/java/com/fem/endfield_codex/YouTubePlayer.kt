package com.fem.endfield_codex

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Official in-app YouTube playback.
 *
 * Playback uses YouTube's official IFrame Player API inside a WebView (base URL
 * https://www.youtube.com). Nothing is extracted, proxied or downloaded: YouTube's
 * own embedded player renders and streams the video, so it stays within the
 * YouTube Terms of Service and works without an API key. Player state is driven
 * through a small JavaScript bridge and custom Compose controls.
 */
class YouTubePlayerController {
    internal var webView: WebView? = null
    internal var ready = false
    private var pending: String? = null

    internal fun attach(view: WebView) {
        webView = view
        ready = false
        pending = null
    }

    internal fun release() {
        webView = null
        ready = false
        pending = null
    }

    internal fun markReady() {
        ready = true
        val p = pending
        pending = null
        if (p != null) send(p)
    }

    private fun send(cmd: String) {
        if (!ready) {
            pending = cmd
            return
        }
        val view = webView ?: return
        view.post { runCatching { view.evaluateJavascript("post('$cmd');", null) } }
    }

    fun play() = send("play")
    fun pause() = send("pause")
    fun mute() = send("mute")
    fun unmute() = send("unmute")
    fun seekTo(seconds: Float) = send("seek:${seconds.coerceAtLeast(0f)}")
    fun setVolume(volume: Float) = send("volume:${(volume.coerceIn(0f, 1f) * 100f)}")
}

private class PlayerCallbacks {
    var onReady: (Float) -> Unit = {}
    var onState: (Int) -> Unit = {}
    var onTime: (Float, Float) -> Unit = { _, _ -> }
    var onBuffer: (Float) -> Unit = {}
    var onError: (Int) -> Unit = {}
}

private class PlayerBridge(
    private val controller: YouTubePlayerController,
    private val callbacks: PlayerCallbacks,
    private val main: Handler
) {
    @JavascriptInterface
    fun onReady(duration: Double) {
        main.post {
            controller.markReady()
            callbacks.onReady(duration.toFloat())
        }
    }

    @JavascriptInterface
    fun onState(state: Double) {
        main.post { callbacks.onState(state.toInt()) }
    }

    @JavascriptInterface
    fun onTime(current: Double, duration: Double) {
        main.post { callbacks.onTime(current.toFloat(), duration.toFloat()) }
    }

    @JavascriptInterface
    fun onBuffer(fraction: Double) {
        main.post { callbacks.onBuffer(fraction.toFloat()) }
    }

    @JavascriptInterface
    fun onError(code: String) {
        val parsed = code.toIntOrNull() ?: -1
        main.post { callbacks.onError(parsed) }
    }
}

/** YouTube player states as reported by the IFrame API. */
object YtState {
    const val UNSTARTED = -1
    const val ENDED = 0
    const val PLAYING = 1
    const val PAUSED = 2
    const val BUFFERING = 3
    const val CUED = 5
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayerView(
    videoId: String,
    controller: YouTubePlayerController,
    modifier: Modifier = Modifier,
    reloadKey: Int = 0,
    onReady: (Float) -> Unit = {},
    onState: (Int) -> Unit = {},
    onTime: (Float, Float) -> Unit = { _, _ -> },
    onBuffer: (Float) -> Unit = {},
    onError: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val callbacks = remember { PlayerCallbacks() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    SideEffect {
        callbacks.onReady = onReady
        callbacks.onState = onState
        callbacks.onTime = onTime
        callbacks.onBuffer = onBuffer
        callbacks.onError = onError
    }
    val safeId = remember(videoId) { videoId.takeIf { ParseHelpers.isValidYoutubeId(it) } ?: "" }
    if (safeId.isEmpty()) {
        androidx.compose.runtime.LaunchedEffect(videoId) { onError(100) }
        return
    }
    val html = remember(safeId) {
        runCatching {
            context.assets.open("youtube_player.html").bufferedReader().use { it.readText() }
                .replace("__VIDEO_ID__", safeId)
        }.getOrDefault("")
    }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    key(safeId, reloadKey) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(AndroidColor.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        // The player page lives inside our own data document; block any top-level navigation away.
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                            if (request?.isForMainFrame == true) mainHandler.post { callbacks.onError(-2) }
                        }
                    }
                    addJavascriptInterface(PlayerBridge(controller, callbacks, mainHandler), "AndroidPlayer")
                    controller.attach(this)
                    loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null)
                }
            },
            onRelease = { view ->
                runCatching {
                    view.removeJavascriptInterface("AndroidPlayer")
                    view.stopLoading()
                    view.loadUrl("about:blank")
                    view.destroy()
                }
                controller.release()
            }
        )
    }
}
