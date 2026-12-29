package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/** Blok iklan berlabel, diberi jarak agar tidak tertekan tanpa sengaja. */
@Composable
fun AdBanner() = Column(
    Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text("Iklan", color = Color.Gray, fontSize = 10.sp)
    BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) {
        val context = LocalContext.current
        // AdMob memakai dp asli perangkat, bukan skala tampilan aplikasi.
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val widthDp = (widthPx / context.resources.displayMetrics.density).toInt()
        key(widthDp) {
            val ad = remember {
                AdView(context).apply {
                    adUnitId = BuildConfig.BANNER_ID
                    setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
                    loadAd(AdRequest.Builder().build())
                }
            }
            DisposableEffect(ad) { onDispose { ad.destroy() } }
            AndroidView({ ad })
        }
    }
}
