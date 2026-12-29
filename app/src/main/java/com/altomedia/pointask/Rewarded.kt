package com.altomedia.pointask

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

class RewardedAdController(
    private val context: Context,
    private val adUnitId: String = BuildConfig.REWARD_ID,
) {
    var ad by mutableStateOf<RewardedAd?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf("")
        private set
    val ready: Boolean get() = ad != null

    fun load() {
        if (loading || ad != null) return
        loading = true
        error = ""
        RewardedAd.load(
            context,
            adUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(rewardedAd: RewardedAd) {
                    ad = rewardedAd
                    loading = false
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    loading = false
                    error = loadAdError.message
                }
            },
        )
    }

    fun show(
        onReward: () -> Unit,
        onUnavailable: (String) -> Unit,
        onDismissed: () -> Unit = {},
    ) {
        val current = ad
        if (current == null) {
            onUnavailable(if (loading) "Iklan sedang disiapkan. Tunggu sebentar." else "Iklan belum siap. Coba lagi.")
            load()
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onUnavailable("Iklan tidak dapat dibuka saat ini.")
            return
        }
        ad = null
        var rewarded = false
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onDismissed()
                load()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                error = adError.message
                onUnavailable("Iklan gagal ditampilkan. Coba lagi.")
                load()
            }
        }
        current.show(activity) {
            if (!rewarded) {
                rewarded = true
                onReward()
            }
        }
    }

    fun dispose() { ad = null }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun rememberRewardedAd(adUnitId: String = BuildConfig.REWARD_ID): RewardedAdController {
    val context = LocalContext.current
    val controller = remember(context, adUnitId) { RewardedAdController(context, adUnitId) }
    DisposableEffect(controller) {
        controller.load()
        onDispose { controller.dispose() }
    }
    return controller
}

/** Tombol hadiah dengan halo berlapis, gradasi, dan denyut cahaya. */
@Composable
fun GlowButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "rewardGlow")
    val glow by transition.animateFloat(
        initialValue = .55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "rewardGlowAlpha",
    )
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.fillMaxWidth().height(58.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize().drawBehind {
                val extra = 12.dp.toPx()
                for (i in 3 downTo 1) {
                    val e = extra * i / 3f
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color(0xFFFFD45C).copy(alpha = .22f * glow),
                                Color(0xFFFF7A00).copy(alpha = .18f * glow),
                                Color(0xFFB23BFF).copy(alpha = .16f * glow),
                                Color(0xFF4A22D9).copy(alpha = .10f * glow),
                            )
                        ),
                        topLeft = Offset(-e, -e),
                        size = Size(size.width + e * 2, size.height + e * 2),
                        cornerRadius = CornerRadius(24.dp.toPx()),
                    )
                }
            }
        )
        Row(
            Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 2.dp)
                .graphicsLayer { alpha = if (enabled) 1f else .55f }
                .shadow(
                    14.dp, shape,
                    spotColor = Color(0xFFFFB000).copy(alpha = .75f),
                    ambientColor = Color(0xFF8B35F0).copy(alpha = .55f),
                )
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFFFD45C), Color(0xFFFF8A00), Color(0xFFD23BFF), Color(0xFF5B2BE0))
                    )
                )
                .border(
                    1.5.dp,
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = .95f), Color(0xFFFFE08A).copy(alpha = .65f), Color.White.copy(alpha = .25f))
                    ),
                    shape,
                )
                .clickable(enabled = enabled && !loading, onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text("✨", fontSize = 16.sp)
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
