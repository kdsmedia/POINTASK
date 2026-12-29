package com.altomedia.pointask

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun ProfileHeaderBackground(modifier: Modifier = Modifier) = Canvas(modifier) {
    drawRect(
        Brush.linearGradient(
            listOf(Color(0xFF2A18C4), Color(0xFF3B2BE8), Color(0xFF6C2BE0), Color(0xFF9B4DFF)),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0x997FA8FF), Color(0x007FA8FF)),
            center = Offset(size.width * 0.84f, size.height * 0.22f),
            radius = size.width * 0.55f,
        ),
        radius = size.width * 0.55f,
        center = Offset(size.width * 0.84f, size.height * 0.22f),
    )
    band(size.width * 0.52f, size.width * 0.20f)
    band(size.width * 0.80f, size.width * 0.09f)
    sparkle(Offset(size.width * 0.13f, size.height * 0.20f), size.width * 0.014f)
    sparkle(Offset(size.width * 0.26f, size.height * 0.09f), size.width * 0.009f)
    sparkle(Offset(size.width * 0.30f, size.height * 0.42f), size.width * 0.011f)
}

private fun DrawScope.band(left: Float, width: Float) {
    val drop = size.height * 0.55f
    drawPath(
        Path().apply {
            moveTo(left, 0f)
            lineTo(left + width, 0f)
            lineTo(left + width - drop, size.height)
            lineTo(left - drop, size.height)
            close()
        },
        Color.White.copy(alpha = 0.055f),
    )
}

private fun DrawScope.sparkle(center: Offset, r: Float) {
    drawPath(
        Path().apply {
            moveTo(center.x, center.y - r)
            quadraticBezierTo(center.x, center.y, center.x + r, center.y)
            quadraticBezierTo(center.x, center.y, center.x, center.y + r)
            quadraticBezierTo(center.x, center.y, center.x - r, center.y)
            quadraticBezierTo(center.x, center.y, center.x, center.y - r)
            close()
        },
        Color.White.copy(alpha = 0.7f),
    )
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier) = Canvas(modifier) {
    val r = size.minDimension / 2f
    drawCircle(Brush.linearGradient(listOf(Color(0xFF63B3FF), Color(0xFF1565FF))), r, Offset(r, r))
    drawPath(
        Path().apply {
            moveTo(size.width * 0.26f, size.height * 0.52f)
            lineTo(size.width * 0.43f, size.height * 0.69f)
            lineTo(size.width * 0.76f, size.height * 0.33f)
        },
        Color.White,
        style = Stroke(size.minDimension * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

@Composable
fun PeopleGlyph(modifier: Modifier = Modifier, color: Color = Color.White) = Canvas(modifier) {
    val w = size.width
    val h = size.height

    fun person(cx: Float, top: Float, r: Float, bodyW: Float, bodyH: Float, alpha: Float) {
        drawCircle(color.copy(alpha = alpha), r, Offset(cx, top + r))
        drawRoundRect(
            color.copy(alpha = alpha),
            topLeft = Offset(cx - bodyW / 2f, top + 2f * r + r * 0.2f),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyW / 2f, bodyW / 2f),
        )
    }
    person(w * 0.22f, h * 0.20f, w * 0.11f, w * 0.30f, h * 0.30f, 0.7f)
    person(w * 0.78f, h * 0.20f, w * 0.11f, w * 0.30f, h * 0.30f, 0.7f)
    person(w * 0.50f, h * 0.06f, w * 0.15f, w * 0.44f, h * 0.42f, 1f)
}

@Composable
fun CheckBubble(modifier: Modifier = Modifier) = Canvas(modifier) {
    val r = size.minDimension / 2f
    drawCircle(Brush.linearGradient(listOf(Color.White, Color(0xFFDCEBFF))), r, Offset(r, r))
    drawPath(
        Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.68f)
            lineTo(size.width * 0.73f, size.height * 0.35f)
        },
        Color(0xFF1D7BFF),
        style = Stroke(size.minDimension * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

@Composable
fun BarsGlyph(modifier: Modifier = Modifier) = Canvas(modifier) {
    val barW = size.width * 0.20f
    val gap = size.width * 0.10f
    val start = size.width * 0.10f
    listOf(0.45f, 0.70f, 1f).forEachIndexed { i, fraction ->
        val h = size.height * fraction
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF5AB0FF), Color(0xFF1565FF))),
            topLeft = Offset(start + i * (barW + gap), size.height - h),
            size = Size(barW, h),
            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
        )
    }
}
