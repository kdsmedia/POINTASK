package com.altomedia.pointask

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val SpinCard = Brush.horizontalGradient(
    listOf(Color(0xFFEDE9FF), Color(0xFFB9B4FF), Color(0xFF5B7BFF)),
)
private val SpinPill = Brush.horizontalGradient(listOf(Color(0xFF4B16B8), Color(0xFF8B35F0)))
private val SpinShape = RoundedCornerShape(18.dp)
private val SpinPillShape = RoundedCornerShape(12.dp)
private val SpinGreen = Color(0xFF1FB34A)
private val SpinRed = Color(0xFFD93636)

internal fun spinTarget(current: Float, index: Int): Float {
    val safeIndex = index.coerceIn(0, 7)
    val normalized = ((current % 360f) + 360f) % 360f
    val desired = (360f - safeIndex * 45f) % 360f
    var delta = desired - normalized
    if (delta < 0f) delta += 360f
    return current + 360f * 6 + delta
}

@Composable
fun SpinBonusBlock() {
    val user = rememberUser()
    val state = rememberRewardState(user?.uid)
    val history = rememberSpinHistory(user?.uid)
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val tone = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 55) }.getOrNull()
    }
    var spinning by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<SpinOutcome?>(null) }
    var message by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { tone?.release() }
    }

    val today = Rewards.today()
    val claimedToday = state.spinDay == today
    val enabled = user != null && state.loaded && !spinning && !claimedToday

    fun beep(toneType: Int, durationMs: Int) {
        runCatching { tone?.startTone(toneType, durationMs) }
    }

    fun startSpin() {
        if (!enabled) return
        spinning = true
        outcome = null
        message = ""
        beep(ToneGenerator.TONE_PROP_BEEP, 120)
        SpinStore.spin { result ->
            when (result) {
                is SpinResult.Success -> scope.launch {
                    val target = spinTarget(rotation.value, result.outcome.index)
                    try {
                        rotation.animateTo(
                            targetValue = target,
                            animationSpec = tween(
                                durationMillis = 4300,
                                easing = CubicBezierEasing(0.08f, 0.72f, 0.08f, 1f),
                            ),
                        )
                    } finally {
                        spinning = false
                    }
                    outcome = result.outcome
                    beep(ToneGenerator.TONE_PROP_ACK, 160)
                }

                SpinResult.AlreadySpun -> {
                    spinning = false
                    message = "Spin hari ini sudah digunakan. Kembali besok."
                }

                is SpinResult.Error -> {
                    spinning = false
                    message = result.message
                }
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().background(SpinCard, SpinShape).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.background(SpinPill, SpinPillShape).padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                "🎡 Spin Bonus",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            "1x per hari • Tekan PUTAR di tengah roda",
            color = Ink,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val wheelSize = minOf(maxWidth, 330.dp)
            SpinWheel(
                rotation = rotation.value,
                enabled = enabled,
                onSpin = ::startSpin,
                modifier = Modifier.size(wheelSize),
            )
        }
        Text(
            when {
                !state.loaded -> "Memuat data spin..."
                spinning -> "Roda sedang berputar..."
                claimedToday -> "Spin hari ini sudah digunakan. Kembali besok."
                else -> "Peluang hadiah besar 30%. Semoga beruntung!"
            },
            color = if (claimedToday) PointaskMuted else Ink,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        outcome?.let { SpinResultCard(it) }
        if (message.isNotBlank()) {
            Text(
                message,
                color = if (message.startsWith("Selamat")) SpinGreen else SpinRed,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
        val recentHistory = history.orEmpty().take(3)
        if (recentHistory.isNotEmpty()) {
            SpinHistory(recentHistory)
        }
    }
}

@Composable
private fun SpinWheel(
    rotation: Float,
    enabled: Boolean,
    onSpin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val wheelImage = ImageBitmap.imageResource(R.drawable.spin_wheel)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val side = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val srcSize = IntSize(wheelImage.width, wheelImage.height)
            val dstSize = IntSize(size.width.toInt(), size.height.toInt())

            fun circlePath(radius: Float) = Path().apply {
                addOval(
                    Rect(
                        left = center.x - radius,
                        top = center.y - radius,
                        right = center.x + radius,
                        bottom = center.y + radius,
                    ),
                )
            }

            clipPath(circlePath(side * 0.455f)) {
                drawImage(
                    image = wheelImage,
                    srcOffset = IntOffset.Zero,
                    srcSize = srcSize,
                    dstOffset = IntOffset.Zero,
                    dstSize = dstSize,
                    filterQuality = FilterQuality.High,
                )
            }
            clipPath(circlePath(side * 0.385f)) {
                rotate(degrees = rotation, pivot = center) {
                    drawImage(
                        image = wheelImage,
                        srcOffset = IntOffset.Zero,
                        srcSize = srcSize,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        filterQuality = FilterQuality.High,
                    )
                }
            }
            clipPath(circlePath(side * 0.108f)) {
                drawImage(
                    image = wheelImage,
                    srcOffset = IntOffset.Zero,
                    srcSize = srcSize,
                    dstOffset = IntOffset.Zero,
                    dstSize = dstSize,
                    filterQuality = FilterQuality.High,
                )
            }
        }
        Box(
            Modifier.fillMaxSize(0.23f)
                .clip(CircleShape)
                .semantics { contentDescription = "Putar roda spin" }
                .clickable(enabled = enabled, onClick = onSpin),
        )
    }
}

@Composable
private fun SpinResultCard(outcome: SpinOutcome) {
    val won = outcome.prize > 0
    Column(
        Modifier.fillMaxWidth().background(Color.White.copy(alpha = .86f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (won) "🎉 Selamat!" else "ZONK",
            color = if (won) SpinGreen else SpinRed,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            if (won) "+${outcome.prize} poin masuk ke saldo" else "Belum beruntung. Coba lagi besok.",
            color = Ink,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SpinHistory(entries: List<SpinHistoryEntry>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Riwayat Spin", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        entries.forEach { entry ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(formatSpinDate(entry.date), Modifier.weight(1f), color = PointaskMuted, fontSize = 9.sp)
                Text(
                    if (entry.prize > 0) "+${entry.prize} poin" else "ZONK",
                    color = if (entry.prize > 0) SpinGreen else SpinRed,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun formatSpinDate(date: String): String = runCatching {
    val input = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }
    val output = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }
    output.format(input.parse(date) ?: Date())
}.getOrDefault(date)
