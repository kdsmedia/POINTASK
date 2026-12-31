package com.altomedia.pointask

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Message
import android.os.SystemClock
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.ceil

private fun openExternalUrl(context: Context, url: Uri): Boolean {
    val scheme = url.scheme?.lowercase().orEmpty()
    if (scheme in setOf("", "http", "https", "about", "data", "blob", "javascript", "file", "content")) {
        return false
    }
    return runCatching {
        val intent = if (scheme == "intent") {
            Intent.parseUri(url.toString(), Intent.URI_INTENT_SCHEME)
        } else {
            Intent(Intent.ACTION_VIEW, url)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrElse {
        if (scheme == "intent") {
            val fallback = runCatching {
                Intent.parseUri(url.toString(), Intent.URI_INTENT_SCHEME)
                    .getStringExtra("browser_fallback_url")
            }.getOrNull()
            if (!fallback.isNullOrBlank()) {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(fallback))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
        true
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TaskBrowserDialog(
    task: Task,
    onClose: () -> Unit,
    onCompleted: (Task) -> Unit,
) {
    val durationSeconds = remember(task.durationSeconds) {
        (task.durationSeconds.takeIf { it > 0 } ?: 60).coerceAtLeast(1)
    }
    val durationMs = remember(durationSeconds) { durationSeconds * 1000L }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var pageReady by remember { mutableStateOf(false) }
    var webError by remember { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }

    val counting by rememberUpdatedState(pageReady && webError.isBlank() && !finished)
    LaunchedEffect(Unit) {
        var last = SystemClock.elapsedRealtime()
        while (true) {
            delay(100)
            val now = SystemClock.elapsedRealtime()
            if (counting) {
                elapsedMs = (elapsedMs + (now - last)).coerceAtMost(durationMs)
                if (elapsedMs >= durationMs) {
                    finished = true
                    onCompleted(task)
                    break
                }
            }
            last = now
        }
    }

    BackHandler { onClose() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = Color.White) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().background(Hero).statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onClose, Modifier.size(36.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(
                            task.title,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                        Text(
                            when {
                                finished -> "Reward siap diklaim."
                                webError.isNotBlank() -> "Halaman gagal dimuat."
                                !pageReady -> "Memuat halaman offer..."
                                else -> "Selesaikan minimal $durationSeconds detik."
                            },
                            color = Color.White.copy(alpha = .85f),
                            fontSize = 9.sp,
                        )
                    }
                    Text(
                        "🪙 +${Rewards.formatPoints(task.points)}",
                        color = Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = Brand,
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                setBackgroundColor(AndroidColor.WHITE)
                                overScrollMode = View.OVER_SCROLL_NEVER
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    loadsImagesAutomatically = true
                                    javaScriptCanOpenWindowsAutomatically = true
                                    setSupportMultipleWindows(true)
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    setSupportZoom(true)
                                    mediaPlaybackRequiresUserGesture = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    userAgentString = userAgentString.replace("; wv", "")
                                }
                                val webViewInstance = this
                                CookieManager.getInstance().apply {
                                    setAcceptCookie(true)
                                    setAcceptThirdPartyCookies(webViewInstance, true)
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress.coerceIn(0, 100)
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?,
                                    ): Boolean {
                                        val target = view ?: return false
                                        val message = resultMsg ?: return false
                                        val transport = message.obj as? WebView.WebViewTransport
                                            ?: return false
                                        transport.webView = target
                                        message.sendToTarget()
                                        return true
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        pageReady = false
                                        webError = ""
                                        progress = 1
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        progress = 100
                                        if (webError.isBlank()) pageReady = true
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            pageReady = false
                                            webError = error?.description?.toString().orEmpty()
                                                .ifBlank { "Koneksi ke halaman offer gagal." }
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?,
                                    ) {
                                        if (request?.isForMainFrame == true &&
                                            (errorResponse?.statusCode ?: 0) >= 400
                                        ) {
                                            pageReady = false
                                            webError = "Halaman offer menolak permintaan (HTTP ${errorResponse?.statusCode})."
                                        }
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val url = request?.url ?: return false
                                        return openExternalUrl(view?.context ?: return false, url)
                                    }

                                    @Suppress("DEPRECATION")
                                    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                        val uri = url?.let { Uri.parse(it) } ?: return false
                                        return openExternalUrl(view?.context ?: return false, uri)
                                    }
                                }
                                webView = this
                                loadUrl(task.url)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        onRelease = { view ->
                            webView = null
                            view.stopLoading()
                            view.webChromeClient = null
                            view.webViewClient = WebViewClient()
                            view.destroy()
                        },
                    )

                    if (webError.isNotBlank() && !finished) {
                        Box(
                            Modifier.fillMaxSize().background(Color.White.copy(alpha = .96f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    "Halaman offer tidak dapat dimuat.",
                                    color = Ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    webError,
                                    color = PointaskMuted,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    "Periksa koneksi internet, lalu muat ulang. Timer berhenti sampai halaman tampil.",
                                    color = PointaskMuted,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = { webView?.reload() },
                                    colors = ButtonDefaults.buttonColors(Brand, Color.White),
                                ) { Text("Muat Ulang") }
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().background(Color(0xFFF6F7FB))
                        .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        when {
                            finished -> "Reward siap diklaim."
                            webError.isNotBlank() -> "Halaman gagal dimuat. Muat ulang untuk melanjutkan."
                            !pageReady -> "Menunggu halaman offer tampil..."
                            else -> "Sisa waktu ${ceil((durationMs - elapsedMs).coerceAtLeast(0) / 1000.0).toInt()} detik"
                        },
                        Modifier.weight(1f),
                        color = if (finished) Color(0xFF178A3A) else PointaskMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("Jangan keluar sebelum waktu habis.", color = PointaskMuted, fontSize = 9.sp)
                }
            }
        }
    }
}
