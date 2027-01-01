package com.altomedia.pointask

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var playerView by remember { mutableStateOf<YouTubePlayerView?>(null) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var playerReady by remember { mutableStateOf(false) }
    var watchStarted by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }
    var endedEarly by remember { mutableStateOf(false) }
    var awarded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf("") }
    var currentSecond by remember { mutableFloatStateOf(0f) }
    var videoDurationSeconds by remember { mutableFloatStateOf(0f) }

    fun finishWatch() {
        if (awarded) return
        awarded = true
        finished = true
        playing = false
        onCompleted(task)
    }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = SystemClock.elapsedRealtime()
        while (playing && !finished) {
            delay(100)
            val now = SystemClock.elapsedRealtime()
            elapsedMs = (elapsedMs + (now - last)).coerceAtMost(durationMs)
            last = now
            if (elapsedMs >= durationMs) {
                finishWatch()
                break
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            playerView?.let {
                lifecycleOwner.lifecycle.removeObserver(it)
                it.release()
            }
            playerView = null
            player = null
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
                            YouTubePlayerView(context).apply {
                                enableAutomaticInitialization = false
                                lifecycleOwner.lifecycle.addObserver(this)
                                val options = IFramePlayerOptions.Builder(context)
                                    .controls(1)
                                    .autoplay(0)
                                    .fullscreen(0)
                                    .ivLoadPolicy(3)
                                    .build()
                                initialize(
                                    object : AbstractYouTubePlayerListener() {
                                        override fun onReady(youTubePlayer: YouTubePlayer) {
                                            player = youTubePlayer
                                            playerReady = true
                                            youTubePlayer.cueVideo(videoId, 0f)
                                        }

                                        override fun onStateChange(
                                            youTubePlayer: YouTubePlayer,
                                            state: PlayerConstants.PlayerState,
                                        ) {
                                            when (state) {
                                                PlayerConstants.PlayerState.PLAYING -> {
                                                    watchStarted = true
                                                    playing = true
                                                }
                                                PlayerConstants.PlayerState.PAUSED -> playing = false
                                                PlayerConstants.PlayerState.BUFFERING,
                                                PlayerConstants.PlayerState.UNSTARTED,
                                                PlayerConstants.PlayerState.UNKNOWN,
                                                PlayerConstants.PlayerState.VIDEO_CUED -> {
                                                    if (!watchStarted) playing = false
                                                }
                                                PlayerConstants.PlayerState.ENDED -> {
                                                    playing = false
                                                    val actualVideoMs = (videoDurationSeconds * 1000f).toLong()
                                                    val watchedMs = maxOf(elapsedMs, (currentSecond * 1000f).toLong())
                                                    if (actualVideoMs > 0L && actualVideoMs < durationMs - 500L) {
                                                        endedEarly = true
                                                    } else if (watchedMs >= durationMs - 500L) {
                                                        finishWatch()
                                                    } else {
                                                        endedEarly = true
                                                    }
                                                }
                                                else -> Unit
                                            }
                                        }

                                        override fun onCurrentSecond(
                                            youTubePlayer: YouTubePlayer,
                                            second: Float,
                                        ) {
                                            currentSecond = second.coerceAtLeast(0f)
                                        }

                                        override fun onVideoDuration(
                                            youTubePlayer: YouTubePlayer,
                                            duration: Float,
                                        ) {
                                            videoDurationSeconds = duration.coerceAtLeast(0f)
                                        }

                                        override fun onError(
                                            youTubePlayer: YouTubePlayer,
                                            error: PlayerConstants.PlayerError,
                                        ) {
                                            playing = false
                                            loadError = "Video gagal diputar (${error.name})."
                                        }
                                    },
                                    options,
                                )
                                playerView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (!playerReady && loadError.isBlank()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color(0xFFFFC928))
                            Spacer(Modifier.height(10.dp))
                            Text("Menyiapkan video...", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (loadError.isNotBlank()) {
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .86f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(loadError, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text(
                                "Periksa koneksi internet atau pastikan video mengizinkan embed.",
                                color = Color.White.copy(alpha = .75f),
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                            )
                            Button(onClick = onClose) { Text("Tutup") }
                        }
                    }
                }

                if (videoId != null && playerReady && !watchStarted && loadError.isBlank() && !finished) {
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .48f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("VIDEO SIAP DITONTON", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            Button(
                                onClick = {
                                    if (!watchStarted) {
                                        watchStarted = true
                                        endedEarly = false
                                        playing = true
                                        player?.loadVideo(videoId, 0f)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(Color(0xFFFFC928), Color(0xFF191A2E)),
                                contentPadding = PaddingValues(horizontal = 42.dp, vertical = 0.dp),
                                modifier = Modifier.height(54.dp),
                            ) {
                                Text("TONTON", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                "Tekan TONTON untuk memutar video dan memulai durasi.",
                                color = Color.White.copy(alpha = .85f),
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Column(
                    Modifier.align(Alignment.TopStart).fillMaxWidth()
                        .background(Color.Black.copy(alpha = .55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            task.displayTitle(),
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
                            !watchStarted -> "Tekan TONTON untuk mulai menonton."
                            playing -> "Tonton video sampai selesai · sisa ${formatVideoTime(durationMs - elapsedMs)}."
                            else -> "Video dijeda. Lanjutkan dari pemutar video."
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
            }
        }
    }
}
