package com.altomedia.pointask

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex

val PointaskBlue = Color(0xFF0B6BFF)
val PointaskMuted = Color(0xFF54718C)

private val FrameFont = FontFamily(Font(R.font.baloo2, FontWeight.ExtraBold))

private val FrameDeep = Color(0xFF0636B8)
private val FramePurple = Color(0xFF6D28D9)
private val FrameCyan = Color(0xFF7DEBFF)
private val PanelTop = Color(0xFFFFFFFF)
private val PanelBottom = Color(0xFFDDEEFF)
private val CancelTop = Color(0xFF2E8CFF)
private val CancelBottom = Color(0xFF0A45D0)
private val ConfirmTop = Color(0xFF4BE05A)
private val ConfirmBottom = Color(0xFF0E9B22)

private val OuterShape = RoundedCornerShape(31.dp)
private val InnerShape = RoundedCornerShape(28.dp)
private val PanelShape = RoundedCornerShape(20.dp)
private val ButtonShape = RoundedCornerShape(18.dp)
private val HeaderShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Frame popup PoinTask: panel biru glossy, robot di kiri atas, tombol X merah,
 * panel isi terang, serta tombol Batal (biru) dan aksi utama (hijau).
 */
@Composable
fun PointaskDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cancelText: String? = "Batal",
    onCancel: () -> Unit = onDismiss,
    confirmEnabled: Boolean = true,
    cancelEnabled: Boolean = true,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
        ),
    ) {
        Box(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier.widthIn(max = 430.dp).fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth()
                        .shadow(22.dp, OuterShape, spotColor = FramePurple.copy(alpha = .55f))
                        .clip(OuterShape)
                        .background(
                            Brush.linearGradient(
                                listOf(FrameCyan, Color(0xFF2D8CFF), PointaskBlue, FramePurple),
                            )
                        )
                        .padding(3.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(InnerShape)
                            .background(Brush.verticalGradient(listOf(Color(0xFF0E6BFF), FrameDeep, Color(0xFF2B1A86))))
                            .border(1.dp, Color.White.copy(alpha = .18f), InnerShape),
                    ) {
                        DialogHeader(title)
                        DialogPanel(Modifier.padding(horizontal = 12.dp), content)
                        DialogActions(
                            cancelText = cancelText,
                            confirmText = confirmText,
                            confirmEnabled = confirmEnabled,
                            cancelEnabled = cancelEnabled,
                            onCancel = onCancel,
                            onConfirm = onConfirm,
                        )
                    }
                }
                Box(
                    Modifier.size(150.dp).offset(x = (-14).dp, y = (-60).dp).zIndex(2.1f)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF64E7FF).copy(alpha = .18f), Color.Transparent),
                            ),
                            CircleShape,
                        ),
                )
                Box(
                    Modifier.width(132.dp).height(10.dp).offset(x = (-2).dp, y = 64.dp)
                        .zIndex(2.4f)
                        .shadow(7.dp, RoundedCornerShape(6.dp), spotColor = Color(0xFF001B66).copy(alpha = .55f))
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF6FE6FF), Color(0xFF1577FF), Color(0xFF0837B8)),
                            )
                        ),
                ) {
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = .55f)))
                }
                Image(
                    painter = painterResource(R.drawable.dlg_robot),
                    contentDescription = null,
                    modifier = Modifier.width(118.dp).height(107.dp)
                        .offset(x = 2.dp, y = (-43).dp).zIndex(3f),
                    contentScale = ContentScale.Fit,
                )
                Sparkles(Modifier.size(40.dp).offset(x = 124.dp, y = (-38).dp).zIndex(3.1f))
                CloseButton(
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-12).dp).zIndex(4f),
                    enabled = dismissible,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun DialogHeader(title: String) {
    Box(
        Modifier.fillMaxWidth().height(78.dp).clip(HeaderShape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF0F6BFF), Color(0xFF0837B8)))),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stripe = Color.White.copy(alpha = .055f)
            val step = size.width / 4.2f
            for (i in -1..4) {
                val x = i * step
                val path = Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + size.width * .12f, 0f)
                    lineTo(x - size.width * .07f, size.height)
                    lineTo(x - size.width * .19f, size.height)
                    close()
                }
                drawPath(path, stripe)
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = .30f)))
        Text(
            title,
            modifier = Modifier.align(Alignment.Center).padding(start = 116.dp, end = 52.dp),
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FrameFont,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = Shadow(Color(0xFF062C86), Offset(1.5f, 3f), 4f)),
        )
    }
}

@Composable
private fun DialogPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(top = 4.dp)
            .shadow(5.dp, PanelShape, spotColor = PointaskBlue.copy(alpha = .25f))
            .clip(PanelShape)
            .background(Brush.verticalGradient(listOf(PanelTop, PanelBottom)))
            .drawBehind {
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = .32f), Color.Transparent),
                        start = Offset(size.width * .55f, 0f),
                        end = Offset(size.width, size.height),
                    )
                )
            }
            .border(
                1.5.dp,
                Brush.verticalGradient(listOf(Color(0xFFB9EDFF), Color(0xFF63C6FF))),
                PanelShape,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 118.dp, max = 330.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun DialogActions(
    cancelText: String?,
    confirmText: String,
    confirmEnabled: Boolean,
    cancelEnabled: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (cancelText == null) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            FrameButton(confirmText, Modifier.fillMaxWidth(0.6f), confirmEnabled, true, onConfirm)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FrameButton(cancelText, Modifier.weight(1f), cancelEnabled, false, onCancel)
            FrameButton(confirmText, Modifier.weight(1f), confirmEnabled, true, onConfirm)
        }
    }
}

@Composable
private fun FrameButton(
    text: String,
    modifier: Modifier,
    enabled: Boolean,
    confirm: Boolean,
    onClick: () -> Unit,
) {
    val top = if (confirm) ConfirmTop else CancelTop
    val bottom = if (confirm) ConfirmBottom else CancelBottom
    Box(
        modifier.height(54.dp)
            .shadow(7.dp, ButtonShape, spotColor = bottom.copy(alpha = .5f))
            .clip(ButtonShape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(
                1.5.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.White.copy(alpha = .15f))),
                ButtonShape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().height(18.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .25f), Color.Transparent))),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            if (confirm) CheckGlyph() else CancelGlyph()
            Text(
                text,
                color = Color.White.copy(alpha = if (enabled) 1f else .55f),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FrameFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!enabled) Box(Modifier.matchParentSize().background(Color(0xFF06205C).copy(alpha = .22f)))
    }
}

@Composable
private fun CancelGlyph() {
    Canvas(Modifier.size(23.dp)) {
        val stroke = 2.2.dp.toPx()
        drawCircle(Color.White, radius = size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        drawLine(
            Color.White,
            Offset(size.width * .30f, size.height * .70f),
            Offset(size.width * .70f, size.height * .30f),
            stroke, StrokeCap.Round,
        )
    }
}

@Composable
private fun CheckGlyph() {
    Canvas(Modifier.size(23.dp)) {
        drawCircle(Color.White)
        val path = Path().apply {
            moveTo(size.width * .24f, size.height * .52f)
            lineTo(size.width * .43f, size.height * .70f)
            lineTo(size.width * .77f, size.height * .33f)
        }
        drawPath(path, ConfirmBottom, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun CloseButton(modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Box(modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize().background(
                Brush.radialGradient(listOf(Color(0xFF4FE3FF).copy(alpha = .55f), Color.Transparent)),
                CircleShape,
            )
        )
        Box(
            Modifier.size(42.dp)
                .shadow(8.dp, CircleShape, spotColor = Color(0xFFFF2D2D).copy(alpha = .7f))
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFFF6B6B), Color(0xFFC90D0D))))
                .border(2.dp, Color(0xFF8DF3FF), CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(13.dp).offset(x = (-9).dp, y = (-9).dp)
                    .background(Color.White.copy(alpha = .45f), CircleShape)
            )
            Canvas(Modifier.size(17.dp)) {
                val stroke = 3.2.dp.toPx()
                drawLine(Color.White, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
                drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun Sparkles(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun ray(cx: Float, top: Float, bottom: Float, barWidth: Float, angle: Float) {
            rotate(angle, pivot = Offset(cx, (top + bottom) / 2f)) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFD23F), Color(0xFFFFA300))),
                    topLeft = Offset(cx - barWidth / 2f, top),
                    size = Size(barWidth, bottom - top),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        ray(w * .22f, h * .18f, h * .55f, w * .17f, -14f)
        ray(w * .52f, h * .02f, h * .60f, w * .17f, 6f)
        ray(w * .82f, h * .20f, h * .52f, w * .15f, 34f)
    }
}
