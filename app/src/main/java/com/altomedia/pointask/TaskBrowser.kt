package com.altomedia.pointask

import android.os.SystemClock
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.ceil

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
    var remainingSeconds by remember { mutableIntStateOf(durationSeconds) }
    var finished by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var pageReady by remember { mutableStateOf(false) }
    var webError by remember { mutableStateOf("") }
    val controller = remember { BrowserController() }

    LaunchedEffect(durationMs) {
        val endAt = SystemClock.elapsedRealtime() + durationMs
        while (true) {
            val remainingMs = (endAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            remainingSeconds = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)
            if (remainingMs <= 0L) {
                finished = true
                onCompleted(task)
                break
            }
            delay(100)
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
                            task.displayTitle(),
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
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "⏱ ${formatCountdown(remainingSeconds)}",
                            color = Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "🪙 +${Rewards.formatPoints(task.points)}",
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
                        url = task.url,
                        modifier = Modifier.fillMaxSize(),
                        controller = controller,
                        onPageStarted = {
                            pageReady = false
                            webError = ""
                            progress = 1
                        },
                        onPageFinished = {
                            progress = 100
                            if (webError.isBlank()) pageReady = true
                        },
                        onPageCommitVisible = {
                            if (webError.isBlank()) pageReady = true
                        },
                        onProgress = { progress = it },
                        onError = {
                            pageReady = false
                            webError = it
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
                                    onClick = { controller.reload() },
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
                            else -> "Sisa waktu ${formatCountdown(remainingSeconds)}"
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

private fun formatCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}
