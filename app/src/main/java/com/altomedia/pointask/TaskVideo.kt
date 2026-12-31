package com.altomedia.pointask

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil

private val VideoRound = RoundedCornerShape(18.dp)

private fun formatVideoTime(ms: Long): String {
    val total = ceil(ms.coerceAtLeast(0) / 1000.0).toInt()
    return "%d:%02d".format(total / 60, total % 60)
}

internal fun youtubeVideoId(url: String): String? {
    val patterns = listOf(
        Regex(
            """(?:youtube\.com/(?:watch\?(?:[^#]*&)?v=|embed/|shorts/|live/|v/)|youtu\.be/|youtube-nocookie\.com/embed/)([A-Za-z0-9_-]{11})""",
            RegexOption.IGNORE_CASE,
        ),
        Regex("""^([A-Za-z0-9_-]{11})$"""),
    )
    return patterns.firstNotNullOfOrNull { pattern ->
        pattern.find(url.trim())?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }
}

private fun videoHtml(videoId: String): String = """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<style>
html,body{margin:0;padding:0;background:#000;height:100%;overflow:hidden}
#player{width:100%;height:100%;border:0}
</style>
</head>
<body>
<div id="player"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var player;
function onYouTubeIframeAPIReady() {
  player = new YT.Player('player', {
    height: '100%',
    width: '100%',
    videoId: '$videoId',
    playerVars: {autoplay: 1, controls: 1, rel: 0, playsinline: 1, modestbranding: 1, fs: 1, iv_load_policy: 3, origin: 'https://www.youtube.com'},
    events: {
      onReady: function(e) { e.target.playVideo(); },
      onStateChange: function(e) { Android.onState(e.data); }
    }
  });
}
</script>
</body>
</html>
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TaskVideoDialog(
    task: Task,
    onClose: () -> Unit,
    onCompleted: (Task) -> Unit,
) {
    val videoId = remember(task.url) { youtubeVideoId(task.url) }
    val durationMs = remember(task.durationSeconds) {
        (task.durationSeconds.takeIf { it > 0 } ?: 60).coerceAtLeast(1) * 1000L
    }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var endedEarly by remember { mutableStateOf(false) }
    var awarded by remember { mutableStateOf(false) }
    var customView by remember { mutableStateOf<View?>(null) }
    val scope = rememberCoroutineScope()

    fun completeIfReady() {
        if (!awarded && elapsedMs >= durationMs) {
            awarded = true
            finished = true
            playing = false
            onCompleted(task)
        }
    }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = SystemClock.elapsedRealtime()
        while (playing && !finished) {
            delay(200)
            val now = SystemClock.elapsedRealtime()
            elapsedMs = (elapsedMs + (now - last)).coerceAtMost(durationMs)
            last = now
            completeIfReady()
        }
    }

    BackHandler { onClose() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Box(Modifier.fillMaxSize()) {
                if (videoId == null) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("URL video YouTube tidak valid.", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onClose) { Text("Tutup") }
                    }
                } else {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                webViewClient = WebViewClient()
                                addJavascriptInterface(object {
                                    @JavascriptInterface
                                    fun onState(state: Int) {
                                        scope.launch(Dispatchers.Main) {
                                            when (state) {
                                                1 -> playing = true
                                                0 -> {
                                                    playing = false
                                                    if (elapsedMs >= durationMs) completeIfReady() else {
                                                        finished = true
                                                        endedEarly = true
                                                    }
                                                }
                                                else -> playing = false
                                            }
                                        }
                                    }
                                }, "Android")
                                webChromeClient = object : WebChromeClient() {
                                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                        customView = view
                                    }

                                    override fun onHideCustomView() {
                                        customView = null
                                    }
                                }
                                loadDataWithBaseURL(
                                    "https://www.youtube.com",
                                    videoHtml(videoId),
                                    "text/html",
                                    "UTF-8",
                                    null,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    Modifier.align(Alignment.TopStart).fillMaxWidth()
                        .background(Color.Black.copy(alpha = .55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            task.title,
                            Modifier.weight(1f),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(Color.White.copy(alpha = .22f), Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp),
                        ) { Text("Tutup", fontSize = 11.sp) }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        when {
                            finished && !endedEarly -> "Durasi tonton selesai."
                            endedEarly -> "Video berakhir sebelum durasi tonton tercapai."
                            playing -> "Tonton video sampai selesai · sisa ${formatVideoTime(durationMs - elapsedMs)}."
                            else -> "Tekan putar untuk mulai menonton."
                        },
                        color = Color.White.copy(alpha = .9f),
                        fontSize = 10.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (elapsedMs.toFloat() / durationMs).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(VideoRound),
                        color = Color(0xFFFFC928),
                        trackColor = Color.White.copy(alpha = .25f),
                    )
                }

                customView?.let { view ->
                    AndroidView(
                        factory = { FrameLayout(it).apply {
                            (view.parent as? ViewGroup)?.removeView(view)
                            addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        } },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
