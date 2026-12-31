package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/** Blok iklan berlabel, diberi jarak agar tidak tertekan tanpa sengaja. */
@Composable
fun AdBanner(adUnitId: String = AdIds.bannerTop) = Column(
    Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) {
        val context = LocalContext.current
        // AdMob memakai dp asli perangkat, bukan skala tampilan aplikasi.
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val widthDp = (widthPx / context.resources.displayMetrics.density).toInt()
        if (widthDp > 0) key(widthDp, adUnitId) {
            val ad = remember {
                var retries = 0
                AdView(context).apply {
                    this.adUnitId = adUnitId
                    setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
                    adListener = object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            if (retries++ < 2) {
                                postDelayed({ loadAd(AdRequest.Builder().build()) }, 4000L)
                            }
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            }
            DisposableEffect(ad) { onDispose { ad.destroy() } }
            AndroidView({ ad })
        }
    }
}
