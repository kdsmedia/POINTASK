package com.altomedia.pointask

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor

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
    return current + 360f * 7 + delta
}

@Composable
fun SpinBonusBlock() {
    val user = rememberUser()
    val spinState = rememberSpinState(user?.uid)
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val sound = rememberRouletteSound()
    val ad = rememberRewardedAd()
    val tone = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 55) }.getOrNull()
    }
    var spinning by remember { mutableStateOf(false) }
    var granting by remember { mutableStateOf(false) }
    var localSpun by remember(user?.uid) { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<SpinOutcome?>(null) }
    var message by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { tone?.release() }
    }

    LaunchedEffect(Unit) {
        var lastTick = floor(rotation.value / 45f).toInt()
        snapshotFlow { rotation.value }.collect { value ->
            val tick = floor(value / 45f).toInt()
            if (tick != lastTick) {
                val steps = abs(tick - lastTick)
                if (steps in 1..3) repeat(steps) { sound.tick() } else sound.tick()
                lastTick = tick
            }
        }
    }

    val chances = if (localSpun) 0 else spinState.chances
    val enabled = user != null && spinState.loaded && !spinning && !granting && !localSpun && chances > 0

    fun beep(toneType: Int, durationMs: Int) {
        runCatching { tone?.startTone(toneType, durationMs) }
    }

    fun watchVideo() {
        if (granting || spinning) return
        if (localSpun) {
            message = "Mode gratis: kesempatan spin sudah dipakai. Coba lagi besok."
            return
        }
        message = ""
        ad.show(
            onReward = {
                granting = true
                SpinStore.grantChance { result ->
                    granting = false
                    message = when (result) {
                        is GrantResult.Success -> "Kesempatan +1. Total: ${result.chances}."
                        is GrantResult.Error -> result.message
                    }
                }
            },
            onUnavailable = { message = it },
        )
    }

    fun startSpin() {
        if (!enabled) {
            if (chances <= 0) message = "Kesempatan habis. Tonton video untuk +1."
            return
        }
        spinning = true
        outcome = null
        message = ""
        val startAngle = rotation.value
        // Tarik tuas segera agar sentuhan terasa responsif selama menunggu server.
        scope.launch {
            rotation.animateTo(
                targetValue = startAngle - 7f,
                animationSpec = tween(
                    durationMillis = 160,
                    easing = CubicBezierEasing(0.25f, 0f, 0.1f, 1f),
                ),
            )
        }
        SpinStore.spin { result ->
            when (result) {
                is SpinResult.Success -> {
                    if (result.outcome.local) localSpun = true
                    scope.launch {
                        try {
                            // Tarik sedikit lagi, lalu lepas roda dengan putaran panjang.
                            rotation.animateTo(
                                targetValue = rotation.value - 8f,
                                animationSpec = tween(
                                    durationMillis = 180,
                                    easing = CubicBezierEasing(0.25f, 0f, 0.1f, 1f),
                                ),
                            )
                            val target = spinTarget(rotation.value, result.outcome.index)
                            rotation.animateTo(
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = 6200,
                                    easing = CubicBezierEasing(0.12f, 0f, 0.08f, 1f),
                                ),
                            )
                            // Getaran kecil saat berhenti agar tidak terasa seperti animasi kaku.
                            rotation.animateTo(
                                targetValue = target + 2f,
                                animationSpec = tween(90, easing = LinearOutSlowInEasing),
                            )
                            rotation.animateTo(
                                targetValue = target,
                                animationSpec = tween(140, easing = FastOutSlowInEasing),
                            )
                        } finally {
                            spinning = false
                        }
                        outcome = result.outcome
                        beep(ToneGenerator.TONE_PROP_ACK, 160)
                    }
                }

                SpinResult.NoChance -> {
                    spinning = false
                    scope.launch {
                        rotation.animateTo(startAngle, tween(180, easing = FastOutSlowInEasing))
                    }
                    message = "Kesempatan habis. Tonton video untuk +1."
                }

                SpinResult.AlreadySpun -> {
                    spinning = false
                    scope.launch {
                        rotation.animateTo(startAngle, tween(180, easing = FastOutSlowInEasing))
                    }
                    message = "Spin tidak dapat diproses. Coba lagi."
                }

                is SpinResult.Error -> {
                    spinning = false
                    scope.launch {
                        rotation.animateTo(startAngle, tween(180, easing = FastOutSlowInEasing))
                    }
                    message = result.message
                }
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(SpinShape).background(SpinCard, SpinShape).padding(8.dp),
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
            "Putar roda dan menangkan poin",
            color = Ink,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = .55f)).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Kesempatan", Modifier.weight(1f), color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("$chances", color = Color(0xFF4B16B8), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = ::watchVideo,
                enabled = user != null && !granting && !spinning && !localSpun,
                modifier = Modifier.height(30.dp).semantics {
                    contentDescription = "Tonton video untuk menambah kesempatan"
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(Color(0xFF7A2BE2), Color.White),
            ) {
                Text(if (granting) "..." else "+1", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Text(
            "Tonton video untuk menambah kesempatan",
            color = PointaskMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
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
                !spinState.loaded -> "Memuat data spin..."
                spinning -> "Roda sedang berputar..."
                localSpun -> "Mode gratis: hasil spin selalu ZONK. Coba lagi besok."
                chances <= 0 -> "Kesempatan habis. Tonton video untuk +1."
                else -> "Tekan PUTAR di tengah roda."
            },
            color = if (chances <= 0) PointaskMuted else Ink,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        outcome?.let { SpinResultCard(it) }
        if (message.isNotBlank()) {
            Text(
                message,
                color = if (message.startsWith("Selamat") || message.startsWith("Kesempatan +1")) SpinGreen else SpinRed,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
        val recentHistory = spinState.history.take(3)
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
    val rotor = ImageBitmap.imageResource(R.drawable.spin_rotor)
    val staticLayer = ImageBitmap.imageResource(R.drawable.spin_static)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val srcSize = IntSize(rotor.width, rotor.height)
            val dstSize = IntSize(size.width.toInt(), size.height.toInt())

            // Seluruh roda berputar; jarum dan tombol tengah digambar statis di atasnya.
            rotate(degrees = rotation, pivot = center) {
                drawImage(
                    image = rotor,
                    srcOffset = IntOffset.Zero,
                    srcSize = srcSize,
                    dstOffset = IntOffset.Zero,
                    dstSize = dstSize,
                    filterQuality = FilterQuality.High,
                )
            }
            drawImage(
                image = staticLayer,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(staticLayer.width, staticLayer.height),
                dstOffset = IntOffset.Zero,
                dstSize = dstSize,
                filterQuality = FilterQuality.High,
            )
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
