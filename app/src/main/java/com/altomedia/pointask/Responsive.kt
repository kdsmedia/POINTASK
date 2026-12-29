package com.altomedia.pointask

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private const val DESIGN_WIDTH = 392f

/** HP sempit memakai skala lebih kecil agar susunan sama dengan desain; huruf besar dibatasi 130%. */
@Composable
fun Responsive(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val scale = (minOf(config.screenWidthDp, config.screenHeightDp) / DESIGN_WIDTH).coerceIn(0.8f, 1f)
    CompositionLocalProvider(
        LocalDensity provides Density(density.density * scale, density.fontScale.coerceAtMost(1.3f)),
        content = content,
    )
}
