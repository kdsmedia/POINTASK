package com.altomedia.pointask

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

enum class G(val light: Color, val dark: Color) {
    TUGAS(Color(0xFF5BEBA6), Color(0xFF0E9F63)), CHECKIN(Color(0xFF5CC8FF), Color(0xFF1570E0)),
    REFERRAL(Color(0xFFFFA07A), Color(0xFFF0502F)), DOMPET(Color(0xFFFFD15C), Color(0xFFF08C00)),
    TUKAR(Color(0xFFFFC85C), Color(0xFFE88700)), LAIN(Color(0xFFB89BFF), Color(0xFF6A35E0)),
    HOME(Color(0xFF8B7CFF), Color(0xFF4A22D9)), PROFIL(Color(0xFF8B7CFF), Color(0xFF4A22D9)),
}

enum class Menu(val label: String, val glyph: G) {
    HOME("Home", G.HOME), BONUS("Bonus", G.TUKAR), TASK("Task", G.TUGAS),
    POIN("Poin", G.DOMPET), PROFIL("Profil", G.PROFIL),
}

/** Ubin mengilap bergaya 3D seperti pada desain. */
@Composable
fun Icon3D(g: G, modifier: Modifier = Modifier) = Canvas(modifier) {
    scale(size.minDimension / 48f, Offset.Zero) {
        val r = CornerRadius(13f)
        drawRoundRect(g.dark.copy(alpha = .3f), Offset(4f, 8f), Size(40f, 40f), r)
        drawRoundRect(g.dark, Offset(2f, 5f), Size(44f, 41f), r)
        drawRoundRect(Brush.verticalGradient(listOf(g.light, g.dark), 0f, 56f), Offset(2f, 1f), Size(44f, 42f), r)
        drawRoundRect(Color.White.copy(alpha = .22f), Offset(6f, 4f), Size(36f, 14f), CornerRadius(10f))
        translate(0f, 2f) { glyph(g, g.dark, g.dark) }
        glyph(g, Color.White, g.dark)
    }
}

/** Ikon polos untuk menu bawah. */
@Composable
fun NavIcon(g: G, color: Color, modifier: Modifier = Modifier) = Canvas(modifier) {
    scale(size.minDimension / 28f, Offset.Zero) {
        translate(-10f, -10f) { glyph(g, color, Color.White) }
    }
}

private fun DrawScope.glyph(g: G, fill: Color, cut: Color) {
    val line = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun box(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 3f) =
        drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r))
    fun path(c: Color, vararg p: Float, closed: Boolean = false, style: DrawStyle = line) =
        drawPath(Path().apply {
            moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
            if (closed) close()
        }, c, style = style)
    when (g) {
        G.HOME -> {
            path(fill, 11f, 22f, 24f, 11f, 37f, 22f, 34f, 22f, 34f, 36f, 14f, 36f, 14f, 22f, closed = true, style = Fill)
            box(cut, 20.5f, 26f, 7f, 10f)
        }
        G.TUGAS -> {
            box(fill, 13f, 13f, 22f, 24f, 4f); box(fill, 19f, 10f, 10f, 6f)
            for (y in listOf(21f, 26f, 31f)) box(cut, 18f, y, 12f, 2.5f, 1f)
        }
        G.CHECKIN -> {
            box(fill, 12f, 13f, 24f, 23f, 5f)
            path(cut, 17f, 24f, 22f, 29f, 31f, 19f)
        }
        G.REFERRAL, G.PROFIL -> {
            drawCircle(fill, 6f, Offset(24f, 17f))
            drawArc(fill, 180f, 180f, true, Offset(13f, 26f), Size(22f, 20f))
            if (g == G.REFERRAL) for (x in listOf(12f, 36f)) drawCircle(fill, 3.5f, Offset(x, 22f))
        }
        G.DOMPET -> {
            box(fill, 11f, 14f, 26f, 22f, 5f)
            box(cut, 27f, 21f, 12f, 8f); drawCircle(fill, 2f, Offset(31f, 25f))
        }
        G.TUKAR -> {
            box(fill, 11f, 18f, 26f, 6f, 2f); box(fill, 14f, 25f, 20f, 12f, 2f)
            drawCircle(fill, 3.5f, Offset(20f, 14f), style = line)
            drawCircle(fill, 3.5f, Offset(28f, 14f), style = line)
            box(cut, 22.5f, 18f, 3f, 19f, 0f)
        }
        G.LAIN -> {
            drawCircle(fill, 13f, Offset(24f, 23f))
            for (x in listOf(17f, 24f, 31f)) drawCircle(cut, 2.6f, Offset(x, 23f))
        }
    }
}
