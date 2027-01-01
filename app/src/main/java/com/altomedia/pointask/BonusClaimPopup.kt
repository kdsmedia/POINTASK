package com.altomedia.pointask

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun BonusClaimHost(uid: String?) {
    var visible by remember(uid) { mutableStateOf(false) }
    var reward by remember(uid) { mutableIntStateOf(0) }
    var nextAt by remember(uid) { mutableLongStateOf(System.currentTimeMillis() + Rewards.BONUS_COOLDOWN_MS) }

    LaunchedEffect(uid) {
        if (uid == null) return@LaunchedEffect
        while (true) {
            if (visible) {
                delay(1_000)
                continue
            }
            val wait = (nextAt - System.currentTimeMillis()).coerceAtLeast(500L)
            delay(wait)
            if (!visible && System.currentTimeMillis() >= nextAt) {
                reward = Random.nextInt(
                    Rewards.BONUS_MIN_POINTS.toInt(),
                    Rewards.BONUS_MAX_POINTS.toInt() + 1,
                )
                visible = true
            }
        }
    }

    if (visible && uid != null) {
        BonusClaimDialog(
            reward = reward,
            onClose = {
                visible = false
                nextAt = System.currentTimeMillis() + Rewards.BONUS_COOLDOWN_MS
            },
        )
    }
}

@Composable
private fun BonusClaimDialog(reward: Int, onClose: () -> Unit) {
    val ad = rememberRewardedAd(AdIds.rewarded)
    var claiming by remember { mutableStateOf(false) }
    var claimed by remember { mutableStateOf(false) }
    var rewarded by remember { mutableStateOf(false) }
    var pendingShow by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun claim() {
        if (claiming || claimed) return
        claiming = true
        message = ""
        Rewards.claimBonus(reward.toLong()) { result ->
            claiming = false
            when (result) {
                is Rewards.BonusClaimResult.Success -> {
                    claimed = true
                    message = "+${Rewards.formatPoints(result.awarded)} poin masuk ke saldo Anda."
                }
                Rewards.BonusClaimResult.Cooldown ->
                    message = "Bonus belum tersedia. Coba lagi nanti."
                is Rewards.BonusClaimResult.Error -> message = result.message
            }
        }
    }

    fun showAd() {
        if (claiming || claimed) return
        pendingShow = false
        message = ""
        rewarded = false
        ad.show(
            onReward = {
                rewarded = true
                claim()
            },
            onUnavailable = {
                pendingShow = false
                message = "Hadiah belum siap. Coba lagi."
            },
            onDismissed = {
                if (!rewarded && !claimed) message = "Klaim dibatalkan karena tayangan belum selesai."
            },
        )
    }

    fun claimWithAd() {
        if (claiming || claimed) return
        if (ad.ready) {
            showAd()
        } else {
            pendingShow = true
            message = "Menyiapkan hadiah..."
            ad.load()
        }
    }

    LaunchedEffect(ad.ready, pendingShow) {
        if (pendingShow && ad.ready) showAd()
    }

    LaunchedEffect(ad.error) {
        if (pendingShow && ad.error.isNotBlank() && !ad.ready) {
            pendingShow = false
            message = "Hadiah belum siap. Coba lagi."
        }
    }

    PointaskDialog(
        title = "KLAIM BONUS",
        confirmText = if (claimed) "SELESAI" else "KLAIM",
        onConfirm = { if (claimed) onClose() else claimWithAd() },
        onDismiss = onClose,
        cancelText = null,
        confirmEnabled = !claiming,
        dismissible = !claiming,
    ) {
        Box(Modifier.fillMaxWidth().height(224.dp)) {
            GoldenCoinRain(Modifier.matchParentSize())
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.dlg_robot),
                    contentDescription = null,
                    modifier = Modifier.size(116.dp),
                    contentScale = ContentScale.Fit,
                )
                Text(
                    if (claimed) "BONUS BERHASIL" else "BONUS SPESIAL",
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "+${Rewards.formatPoints(reward.toLong())} Poin",
                    color = Brand,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    if (claimed) "Hadiah sudah masuk ke saldo utama."
                    else "Klaim bonus Anda sebelum kesempatan berganti.",
                    color = PointaskMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                if (message.isNotBlank()) {
                    Text(
                        message,
                        color = if (claimed) Color(0xFF178A3A) else Color(0xFFB45309),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun GoldenCoinRain(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "bonusCoinRain")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bonusCoinPhase",
    )
    Canvas(modifier) {
        repeat(24) { i ->
            val speed = .7f + (i % 5) * .08f
            val progress = (phase * speed + i * .137f) % 1f
            val lane = ((i * 37) % 100) / 100f
            val x = size.width * lane + sin(phase * 6.283f + i * .8f) * size.width * .025f
            val y = -size.height * .12f + progress * size.height * 1.3f
            val radius = (3.2f + (i % 4) * 1.15f).dp.toPx()
            drawCircle(Color(0xFFFFC928).copy(alpha = .88f), radius, Offset(x, y))
            drawCircle(Color(0xFFFFF3A8).copy(alpha = .72f), radius * .42f, Offset(x - radius * .24f, y - radius * .24f))
            drawCircle(
                Color(0xFFFF9F00).copy(alpha = .55f),
                radius,
                Offset(x, y),
                style = Stroke(1.2.dp.toPx()),
            )
        }
    }
}
