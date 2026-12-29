package com.altomedia.pointask

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.max

private const val RATIO = 0.45f // lebar : tinggi gambar

/** Gambar memenuhi layar; bar loading digambar tepat di atas jalurnya. */
@Composable
fun SplashScreen(durationMs: Int) {
    val progress = remember { Animatable(0.05f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMs, easing = LinearEasing)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Deep).clipToBounds(), Alignment.Center) {
        // Layar mendatar: tampilkan gambar utuh, tidak dipotong.
        val w = if (maxWidth > maxHeight) maxHeight * RATIO else max(maxWidth, maxHeight * RATIO)
        val h = w / RATIO
        Box(Modifier.requiredSize(w, h)) {
            Image(painterResource(R.drawable.art_splash), "PoinTask, memuat aplikasi",
                Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Box(Modifier.offset(x = w * 0.203f, y = h * 0.782f).width(w * 0.593f * progress.value)
                .height(h * 0.0158f).background(Gold, CircleShape))
        }
    }
}
