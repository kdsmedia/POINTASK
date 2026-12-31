package com.altomedia.pointask

import android.annotation.SuppressLint
import android.app.Dialog as AndroidDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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

internal class BrowserController {
    internal var webView: WebView? = null

    fun reload() {
        webView?.reload()
    }
}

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
private fun WebView.applyBrowserConfig(
    onProgress: (Int) -> Unit,
    onPageStarted: () -> Unit,
    onPageFinished: () -> Unit,
    onPageCommitVisible: () -> Unit,
    onError: (String) -> Unit,
) {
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
        val currentAgent = userAgentString
        if (!currentAgent.isNullOrBlank()) {
            userAgentString = currentAgent.replace("; wv", "")
        }
    }
    val webViewInstance = this
    CookieManager.getInstance().apply {
        setAcceptCookie(true)
        setAcceptThirdPartyCookies(webViewInstance, true)
    }
    setDownloadListener { url, userAgent, _, mimeType, _ ->
        runCatching {
            val request = android.app.DownloadManager.Request(Uri.parse(url))
                .setMimeType(mimeType)
                .addRequestHeader("User-Agent", userAgent)
                .setNotificationVisibility(
                    android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                )
                .setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                    android.webkit.URLUtil.guessFileName(url, null, mimeType),
                )
            (context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager)
                .enqueue(request)
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onProgress(newProgress.coerceIn(0, 100))
        }

        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?,
        ): Boolean {
            val host = view ?: return false
            val message = resultMsg ?: return false
            val transport = message.obj as? WebView.WebViewTransport ?: return false
            return runCatching {
                val popup = WebView(host.context)
                popup.applyBrowserConfig({}, {}, {}, {}, {})
                val container = FrameLayout(host.context).apply {
                    addView(
                        popup,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }
                val popupDialog = AndroidDialog(host.context).apply {
                    requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
                    setContentView(container)
                    window?.setLayout(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT,
                    )
                    setOnDismissListener {
                        popup.stopLoading()
                        popup.destroy()
                    }
                    show()
                }
                transport.webView = popup
                message.sendToTarget()
                true
            }.getOrElse { false }
        }
    }
    webViewClient = object : WebViewClient() {
        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            onPageStarted()
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            onPageFinished()
        }

        override fun onPageCommitVisible(view: WebView?, url: String?) {
            onPageCommitVisible()
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            if (request?.isForMainFrame == true) {
                onError(
                    error?.description?.toString().orEmpty()
                        .ifBlank { "Koneksi ke halaman gagal." },
                )
            }
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?,
        ) {
            if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                onError("Halaman menolak permintaan (HTTP ${errorResponse?.statusCode}).")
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
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun BrowserWebView(
    url: String,
    modifier: Modifier = Modifier,
    controller: BrowserController? = null,
    onPageStarted: () -> Unit = {},
    onPageFinished: () -> Unit = {},
    onPageCommitVisible: () -> Unit = {},
    onProgress: (Int) -> Unit = {},
    onError: (String) -> Unit = {},
) {
    val started by rememberUpdatedState(onPageStarted)
    val finished by rememberUpdatedState(onPageFinished)
    val committed by rememberUpdatedState(onPageCommitVisible)
    val progress by rememberUpdatedState(onProgress)
    val error by rememberUpdatedState(onError)

    AndroidView(
        factory = { context ->
            WebView(context).also { view ->
                controller?.webView = view
                runCatching {
                    view.applyBrowserConfig(
                        onProgress = { progress(it) },
                        onPageStarted = { started() },
                        onPageFinished = { finished() },
                        onPageCommitVisible = { committed() },
                        onError = { error(it) },
                    )
                }.onFailure { error(it.localizedMessage ?: "Browser internal gagal disiapkan.") }
                runCatching { view.loadUrl(url) }
                    .onFailure { error(it.localizedMessage ?: "URL task tidak dapat dibuka.") }
            }
        },
        modifier = modifier,
        onRelease = { view ->
            if (controller?.webView === view) controller.webView = null
            view.stopLoading()
            view.destroy()
        },
    )
}

@Composable
fun InternalBrowserDialog(
    title: String,
    url: String,
    onClose: () -> Unit,
) {
    var progress by remember { mutableIntStateOf(0) }
    var pageReady by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val controller = remember { BrowserController() }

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
                            title,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                        Text(
                            when {
                                error.isNotBlank() -> "Halaman gagal dimuat."
                                !pageReady -> "Memuat halaman..."
                                else -> "Halaman siap."
                            },
                            color = Color.White.copy(alpha = .85f),
                            fontSize = 9.sp,
                        )
                    }
                }
                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = Brand,
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    BrowserWebView(
                        url = url,
                        modifier = Modifier.fillMaxSize(),
                        controller = controller,
                        onPageStarted = {
                            pageReady = false
                            error = ""
                            progress = 1
                        },
                        onPageFinished = {
                            progress = 100
                            if (error.isBlank()) pageReady = true
                        },
                        onPageCommitVisible = {
                            if (error.isBlank()) pageReady = true
                        },
                        onProgress = { progress = it },
                        onError = {
                            pageReady = false
                            error = it
                        },
                    )
                    if (error.isNotBlank()) {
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
                                    "Halaman tidak dapat dimuat.",
                                    color = Ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    error,
                                    color = PointaskMuted,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = { controller.reload() },
                                    colors = ButtonDefaults.buttonColors(Brand, Color.White),
                                ) { Text("Muat Ulang") }
                            }
                        }
                    }
                }
            }
        }
    }
}
