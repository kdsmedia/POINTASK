package com.altomedia.pointask

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

val LilitaOne = FontFamily(Font(R.font.lilita_one))

val AppTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = LilitaOne),
        displayMedium = base.displayMedium.copy(fontFamily = LilitaOne),
        displaySmall = base.displaySmall.copy(fontFamily = LilitaOne),
        headlineLarge = base.headlineLarge.copy(fontFamily = LilitaOne),
        headlineMedium = base.headlineMedium.copy(fontFamily = LilitaOne),
        headlineSmall = base.headlineSmall.copy(fontFamily = LilitaOne),
        titleLarge = base.titleLarge.copy(fontFamily = LilitaOne),
        titleMedium = base.titleMedium.copy(fontFamily = LilitaOne),
        titleSmall = base.titleSmall.copy(fontFamily = LilitaOne),
        bodyLarge = base.bodyLarge.copy(fontFamily = LilitaOne),
        bodyMedium = base.bodyMedium.copy(fontFamily = LilitaOne),
        bodySmall = base.bodySmall.copy(fontFamily = LilitaOne),
        labelLarge = base.labelLarge.copy(fontFamily = LilitaOne),
        labelMedium = base.labelMedium.copy(fontFamily = LilitaOne),
        labelSmall = base.labelSmall.copy(fontFamily = LilitaOne),
    )
}
