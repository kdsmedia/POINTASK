package com.altomedia.pointask

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

private val Panel = RoundedCornerShape(20.dp)
private val Purple = Brush.verticalGradient(listOf(Color(0xFF9A4DFF), Color(0xFF4B16B8)))

@Composable
private fun Bold(text: String, size: Int = 16, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun PoinScreen(back: () -> Unit, redeem: () -> Unit, bonus: () -> Unit) {
    val user = rememberUser()
    val rewardState = rememberRewardState(user?.uid)
    val pointHistory = rememberPointHistory(user?.uid)
    val totals = remember(pointHistory.rows) {
        pointHistory.rows.groupBy { pointTransactionType(it.type) }
            .mapValues { (_, rows) -> rows.sumOf { it.points } }
    }
    Column(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(back, Modifier.size(40.dp))
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Bold("PoinTask", 18, Gold)
                Text("Poin Anda, Reward Anda!", color = Color.White, fontSize = 10.sp)
            }
            Bold("Poin", 22, Color.White)
        }
        Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .14f), Panel).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.art_coins), null, Modifier.weight(.8f).height(64.dp), contentScale = ContentScale.Fit)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Bold("Saldo Poin Anda", 12, Color.White)
                Bold(Rewards.formatPoints(rewardState.points), 30, Gold)
            }
            RedeemButton(onClick = redeem)
        }
    }
    Column(Modifier.padding(9.dp), Arrangement.spacedBy(8.dp)) {
        WhiteCard {
            Title("📊 Ringkasan Poin")
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple("✅", "Poin dari\nTask", Color(0xFF1677F2)) to (totals["task"] ?: 0L),
                    Triple("📅", "Poin\nCheck-in", Color(0xFF1FB34A)) to (totals["checkin"] ?: 0L),
                    Triple("👥", "Poin\nReferral", Color(0xFFFF8A00)) to (totals["referral"] ?: 0L),
                    Triple("🎁", "Poin\nEvent", Color(0xFF7B2FF0)) to (totals["event"] ?: 0L),
                ).forEach { (item, total) ->
                    val (icon, label, color) = item
                    Column(Modifier.weight(1f).fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(color.copy(alpha = .75f), color)), RoundedCornerShape(13.dp))
                        .padding(vertical = 6.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(icon, fontSize = 18.sp)
                        Text(label, color = Color.White, fontSize = 9.5.sp, textAlign = TextAlign.Center)
                        Bold(Rewards.formatPoints(total), 15, Color.White)
                    }
                }
            }
        }
        AdBanner()
        WhiteCard { Title("📈 Grafik Poin 7 Hari Terakhir"); Chart() }
        WhiteCard {
            Title("🕘 Riwayat Poin")
            when {
                !pointHistory.loaded -> Text("Memuat riwayat...", color = PointaskMuted, fontSize = 11.sp)
                pointHistory.rows.isEmpty() -> Text("Belum ada transaksi.", color = Ink)
                else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pointHistory.rows.take(50).forEach { PointHistoryRow(it) }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Hero, Panel).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.art_chest), null, Modifier.width(100.dp))
            Bold("Kumpulkan Poin Lebih Banyak!", 15, Gold)
            Text("Selesaikan Task dan ikuti bonus menarik!", color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
            Button(bonus, Modifier.height(32.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(Gold, Ink)) { Text("Lihat Bonus ›", fontSize = 12.sp) }
        }
    }
}

@Composable
private fun RedeemButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .padding(start = 4.dp)
            .widthIn(min = 112.dp)
            .height(52.dp)
            .shadow(7.dp, shape, spotColor = Color(0xFF2A0A7A).copy(alpha = .45f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFB566FF), Color(0xFF5A18D8))))
            .border(1.dp, Color.White.copy(alpha = .22f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        Text("🎁", fontSize = 16.sp)
        Text(
            "Tukar Poin", color = Color.White, fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
        )
        Text("›", color = Color.White.copy(alpha = .9f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

private fun redemptionStatusColor(label: String): Color? {
    val upper = label.uppercase()
    return when {
        upper.contains("PENDING") -> Color.Black
        upper.contains("PROSES") -> Color(0xFFF59E0B)
        upper.contains("REJECT") -> Color(0xFFC62828)
        upper.contains("SELESAI") || upper.contains("SETUJU") -> Color(0xFF178A3A)
        else -> null
    }
}

@Composable
private fun PointHistoryRow(row: PointTransaction) {
    val positive = row.points >= 0
    val label = pointHistoryText(row.label.ifBlank { pointTransactionTitle(row.type) })
    val statusColor = redemptionStatusColor(label)
    Row(
        Modifier.fillMaxWidth().background(Page_, RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(pointTransactionIcon(row.type), fontSize = 20.sp)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                label,
                color = statusColor ?: Ink, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold,
            )
            val time = pointTransactionTime(row.at)
            if (time.isNotBlank()) Text(time, color = PointaskMuted, fontSize = 9.sp)
            else if (row.day.isNotBlank()) Text(row.day, color = PointaskMuted, fontSize = 9.sp)
            if (row.reason.isNotBlank()) {
                Text(pointHistoryText(row.reason), color = PointaskMuted, fontSize = 8.5.sp, maxLines = 1)
            }
        }
        val pending = row.type == "redeem" && row.points == 0L &&
            !row.label.contains("REJECT", true) && !row.label.contains("SELESAI", true) &&
            !row.label.contains("SETUJU", true) && !row.label.contains("PROSES", true)
        Text(
            if (pending) "Menunggu" else (if (positive) "+" else "") + Rewards.formatPoints(row.points),
            color = statusColor ?: if (pending) Color(0xFFFF8A00) else if (positive) Color(0xFF1B8F3A) else Color(0xFFC62828),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun Title(text: String) = Box(Modifier.fillMaxWidth()) { Bold(text, 14) }

/** Saldo harian; bernilai nol sampai ledger poin tersedia. */
@Composable
private fun Chart() {
    val days = remember {
        val format = SimpleDateFormat("EEE", Locale("id", "ID"))
        format.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        (6 downTo 0).map { format.format(Date(System.currentTimeMillis() - it * 86_400_000L)) }
    }
    Canvas(Modifier.fillMaxWidth().height(72.dp)) {
        val step = size.width / 7
        val base = size.height - 8.dp.toPx()
        for (i in 0..3) {
            val y = base - i * (base - 8.dp.toPx()) / 3
            drawLine(Color(0x22000000), Offset(0f, y), Offset(size.width, y))
        }
        drawLine(Color(0xFF1677F2), Offset(step / 2, base), Offset(size.width - step / 2, base), 3.dp.toPx())
        for (i in 0..6) drawCircle(if (i == 6) Gold else Color(0xFF1677F2), 5.dp.toPx(), Offset(step * i + step / 2, base))
    }
    Row(Modifier.fillMaxWidth()) {
        days.forEach { Text(it, Modifier.weight(1f), color = Ink, fontSize = 10.sp, textAlign = TextAlign.Center) }
    }
}

@Composable
fun BottomMenu(selected: Menu, onSelect: (Menu) -> Unit) =
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(8.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp)).background(Color.White).padding(3.dp),
        Arrangement.spacedBy(2.dp),
    ) {
        Menu.entries.forEach { m ->
            val on = m == selected
            val icon = when (m) {
                Menu.HOME -> R.drawable.nav_home
                Menu.BONUS -> R.drawable.nav_bonus
                Menu.TASK -> R.drawable.nav_task
                Menu.POIN -> R.drawable.nav_poin
                Menu.PROFIL -> R.drawable.nav_profil
            }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                    .background(if (on) Purple else SolidColor(Color.Transparent))
                    .clickable { onSelect(m) }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painterResource(icon), null, Modifier.size(28.dp),
                    colorFilter = if (on) ColorFilter.tint(Color.White) else null,
                )
                Text(m.label, color = if (on) Color.White else Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
