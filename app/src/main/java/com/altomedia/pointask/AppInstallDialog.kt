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

@Composable
fun AppInstallDialog(
    task: Task,
    uid: String?,
    onClose: () -> Unit,
    onClaim: (Task) -> Unit,
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<AppInstallCheck?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun refresh() {
        if (uid == null) {
            state = AppInstallCheck.Error("Silakan login terlebih dahulu.")
            return
        }
        AppInstallStore.refresh(context, uid, task) { state = it }
    }

    LaunchedEffect(uid, task.id) { refresh() }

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
                                    if (result is AppInstallCheck.Error) error = result.message
                                    else state = result
                                }
                            }
                        },
                        enabled = !busy,
                    ) { Text(if (busy) "Membuka..." else "Download") }
                    is AppInstallCheck.Pending -> {
                        val remainingDays = (current.remainingMs / (24L * 60L * 60L * 1000L)).coerceAtLeast(1L)
                        Text("Sisa waktu install: $remainingDays hari", color = PointaskMuted, fontSize = 11.sp)
                        Button(
                            onClick = {
                                AppInstallStore.openApp(context, task.packageName, task.url)
                            },
                        ) { Text("Buka Aplikasi") }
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
}
