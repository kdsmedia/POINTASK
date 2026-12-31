package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

@Composable
fun AppInstallDialog(
    task: Task,
    uid: String?,
    onClose: () -> Unit,
    onClaim: (Task) -> Unit,
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<AppInstallCheck?>(null) }
    var stateAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var busy by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var browserUrl by remember { mutableStateOf<String?>(null) }

    fun openTaskUrl() {
        val url = task.url.trim()
        if (url.startsWith("http://") || url.startsWith("https://")) {
            browserUrl = url
        } else {
            AppInstallStore.openApp(context, task.packageName, url)
        }
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        if (uid == null) {
            state = AppInstallCheck.Error("Silakan login terlebih dahulu.")
            stateAt = System.currentTimeMillis()
            refreshing = false
            return
        }
        AppInstallStore.refresh(context, uid, task) {
            state = it
            stateAt = System.currentTimeMillis()
            refreshing = false
        }
    }

    LaunchedEffect(uid, task.id) { refresh() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            nowMs = System.currentTimeMillis()
            val pending = state as? AppInstallCheck.Pending
            if (pending != null && !refreshing && nowMs - stateAt >= pending.remainingMs) refresh()
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth(.88f).clip(RoundedCornerShape(24.dp))
                    .background(Color.White).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (task.thumbnail.isNotBlank()) {
                    AsyncImage(
                        model = task.thumbnail,
                        contentDescription = task.title,
                        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
                Text(task.title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                if (task.desc.isNotBlank()) {
                    Text(task.desc, color = PointaskMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
                }
                Text(
                    "Syarat: durasi install ${task.durationDays} hari",
                    color = Brand,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Reward: +${Rewards.formatPoints(task.points)} poin",
                    color = Color(0xFF8A5A00),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (error.isNotBlank()) Text(error, color = Color(0xFFC62828), fontSize = 11.sp, textAlign = TextAlign.Center)

                when (val current = state) {
                    null -> Text("Memeriksa status install...", color = PointaskMuted, fontSize = 11.sp)
                    AppInstallCheck.None -> Button(
                        onClick = {
                            if (!busy && uid != null) {
                                busy = true
                                AppInstallStore.start(context, uid, task) { result ->
                                    busy = false
                                    if (result is AppInstallCheck.Error) {
                                        error = result.message
                                    } else {
                                        state = result
                                        stateAt = System.currentTimeMillis()
                                        if (result is AppInstallCheck.Pending) openTaskUrl()
                                    }
                                }
                            }
                        },
                        enabled = !busy,
                    ) { Text(if (busy) "Membuka..." else "Download") }
                    is AppInstallCheck.Pending -> {
                        val remaining = (current.remainingMs - (nowMs - stateAt)).coerceAtLeast(0L)
                        Text("Sisa waktu install: ${formatInstallRemaining(remaining)}", color = PointaskMuted, fontSize = 11.sp)
                        Button(
                            onClick = {
                                if (AppInstallStore.isInstalled(context, task.packageName)) {
                                    AppInstallStore.openApp(context, task.packageName, task.url)
                                } else {
                                    openTaskUrl()
                                }
                            },
                        ) { Text("Buka Aplikasi") }
                        if (task.url.startsWith("http://") || task.url.startsWith("https://")) {
                            TextButton(onClick = { browserUrl = task.url }) {
                                Text("Buka Halaman", color = Brand)
                            }
                        }
                    }
                    AppInstallCheck.Eligible -> Button(onClick = { onClaim(task) }) {
                        Text("Klaim Reward")
                    }
                    AppInstallCheck.Failed -> Text(
                        "Aplikasi di-uninstall sebelum durasi install habis. Reward tidak diberikan.",
                        color = Color(0xFFC62828),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                    )
                    AppInstallCheck.Claimed -> Text("Reward task ini sudah diklaim.", color = Color(0xFF178A3A), fontSize = 11.sp)
                    is AppInstallCheck.Error -> Text(current.message, color = Color(0xFFC62828), fontSize = 11.sp, textAlign = TextAlign.Center)
                }

                TextButton(onClick = onClose) { Text("Tutup", color = PointaskMuted) }
            }
        }
    }
    browserUrl?.let { url ->
        InternalBrowserDialog(
            title = task.title,
            url = url,
            onClose = { browserUrl = null },
        )
    }
}

private fun formatInstallRemaining(ms: Long): String {
    val totalSeconds = ((ms.coerceAtLeast(0L) + 999L) / 1000L)
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    val parts = mutableListOf<String>()
    if (days > 0) parts += "$days hari"
    if (days > 0 || hours > 0) parts += "$hours jam"
    parts += "$minutes menit"
    parts += "$seconds detik"
    return parts.joinToString(" ")
}
