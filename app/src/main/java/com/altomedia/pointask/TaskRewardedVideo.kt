package com.altomedia.pointask

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun TaskRewardedVideoDialog(
    task: Task,
    onClose: () -> Unit,
    onCompleted: (Task) -> Unit,
) {
    val ad = rememberRewardedAd()
    var autoShow by remember { mutableStateOf(true) }
    var showing by remember { mutableStateOf(false) }
    var rewarded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun play() {
        if (showing) return
        showing = true
        message = ""
        ad.show(
            onReward = { rewarded = true },
            onUnavailable = {
                showing = false
                autoShow = false
                message = "Video belum siap. Coba lagi."
                ad.load()
            },
            onDismissed = {
                showing = false
                if (rewarded) onCompleted(task)
                else {
                    autoShow = false
                    message = "Tonton video sampai selesai."
                }
            },
        )
    }

    LaunchedEffect(ad.ready) {
        if (autoShow && ad.ready) {
            autoShow = false
            play()
        }
    }

    LaunchedEffect(ad.error) {
        if (ad.error.isNotBlank() && !ad.ready && !showing && message.isBlank()) {
            message = "Video belum siap. Coba lagi."
        }
    }

    BackHandler { onClose() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painterResource(R.drawable.task_video),
                        contentDescription = null,
                        modifier = Modifier.size(76.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.height(16.dp))
                    if (message.isBlank()) {
                        CircularProgressIndicator(color = Color(0xFFFFC928))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Menyiapkan video...",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Text(
                            message,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                autoShow = true
                                if (ad.ready) play() else ad.load()
                            },
                            colors = ButtonDefaults.buttonColors(Color(0xFFFFC928), Color(0xFF191A2E)),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Coba Lagi", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                Row(
                    Modifier.align(Alignment.TopStart).fillMaxWidth()
                        .background(Color.Black.copy(alpha = .55f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
            }
        }
    }
}
