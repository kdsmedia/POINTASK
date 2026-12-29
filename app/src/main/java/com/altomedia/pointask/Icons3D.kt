package com.altomedia.pointask

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

enum class Menu(val label: String, val light: Color, val dark: Color) {
    HOME("Home", Color(0xFF8B7CFF), Color(0xFF4B3FD6)),
    BONUS("Bonus", Color(0xFFFF8DA8), Color(0xFFD6336C)),
    TASK("Task", Color(0xFF4FD8C4), Color(0xFF0B8F80)),
    POIN("Poin", Color(0xFFFFD766), Color(0xFFD98E04)),
    PROFIL("Profil", Color(0xFF6CC4FF), Color(0xFF1F6FD1)),
}

/** Ikon bergaya 3D: tebal sisi, gradasi, kilap, dan bayangan simbol. */
@Composable
fun Icon3D(menu: Menu, modifier: Modifier = Modifier) = Canvas(modifier) {
    val u = size.minDimension / 48f
    scale(u, u, Offset.Zero) {
        val r = CornerRadius(14f)
        drawRoundRect(Color.Black.copy(alpha = .16f), Offset(5f, 9f), Size(38f, 38f), r)
        drawRoundRect(menu.dark, Offset(3f, 6f), Size(42f, 40f), r)
        drawRoundRect(Brush.linearGradient(listOf(menu.light, menu.dark), Offset(6f, 2f), Offset(42f, 44f)),
            Offset(3f, 2f), Size(42f, 40f), r)
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(.45f), Color.Transparent), 4f, 22f),
            Offset(6f, 4f), Size(36f, 18f), CornerRadius(11f))
        translate(0f, 1.8f) { glyph(menu, menu.dark, menu.dark) }
        glyph(menu, Color.White, menu.dark)
    }
}

private fun DrawScope.glyph(menu: Menu, fill: Color, detail: Color) {
    val line = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (menu) {
        Menu.HOME -> {
            drawPath(Path().apply {
                moveTo(12f, 22f); lineTo(24f, 11f); lineTo(36f, 22f); lineTo(33f, 22f)
                lineTo(33f, 33f); lineTo(15f, 33f); lineTo(15f, 22f); close()
            }, fill)
            drawRoundRect(detail, Offset(21f, 25f), Size(6f, 8f), CornerRadius(2f))
        }
        Menu.BONUS -> {
            drawRoundRect(fill, Offset(13f, 17f), Size(22f, 6f), CornerRadius(2f))
            drawRoundRect(fill, Offset(15f, 24f), Size(18f, 10f), CornerRadius(2f))
            drawCircle(fill, 3.5f, Offset(20f, 14f), style = line)
            drawCircle(fill, 3.5f, Offset(28f, 14f), style = line)
            drawLine(detail, Offset(24f, 18f), Offset(24f, 33f), 3f)
        }
        Menu.TASK -> {
            drawRoundRect(fill, Offset(14f, 11f), Size(20f, 24f), CornerRadius(4f))
            drawPath(Path().apply { moveTo(19f, 23f); lineTo(23f, 27f); lineTo(30f, 18f) }, detail, style = line)
        }
        Menu.POIN -> {
            drawCircle(fill, 12f, Offset(24f, 22f))
            drawCircle(detail, 8f, Offset(24f, 22f), style = Stroke(2f))
            drawLine(detail, Offset(24f, 18f), Offset(24f, 26f), 3f, StrokeCap.Round)
        }
        Menu.PROFIL -> {
            drawCircle(fill, 6f, Offset(24f, 17f))
            drawArc(fill, 180f, 180f, true, Offset(13f, 25f), Size(22f, 18f))
        }
    }
}
