package com.altomedia.pointask

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

class RouletteSound(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val tickId = pool.load(context, R.raw.roulette_tick, 1)

    fun tick(volume: Float = 0.55f, rate: Float = 1f) {
        if (tickId != 0) pool.play(tickId, volume, volume, 1, 0, rate)
    }

    fun release() = pool.release()
}

@Composable
fun rememberRouletteSound(): RouletteSound {
    val context = LocalContext.current
    val sound = remember(context) { RouletteSound(context) }
    DisposableEffect(sound) {
        onDispose { sound.release() }
    }
    return sound
}
