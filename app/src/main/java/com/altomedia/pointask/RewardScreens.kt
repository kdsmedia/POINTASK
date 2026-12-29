package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CheckInContent() {
    val user = rememberUser()
    val state = rememberRewardState(user?.uid)
    val history = rememberCheckinDates(user?.uid)
    var message by remember { mutableStateOf("") }
    var claiming by remember { mutableStateOf(false) }
    var today by remember { mutableStateOf(Rewards.today()) }

    LaunchedEffect(Unit) {
        Rewards.startClock()
        delay(1_000)
        today = Rewards.today()
        while (true) {
            delay(60_000)
            today = Rewards.today()
        }
    }

    val checked = state.lastCheckin == today
    val checkedDates = if (state.lastCheckin.isBlank()) history else history + state.lastCheckin
    val totalCheckins = maxOf(state.checkinCount, checkedDates.size)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Art(R.drawable.art_calendar, 100.dp)
        Headline("Check-in Harian", "Dapatkan ${PointRules.DAILY_CHECKIN} poin setiap hari. Reset pukul 00.00 WIB.")
        CheckInCalendar(checkedDates = checkedDates, today = today)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Poin Anda", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(Rewards.formatPoints(state.points), color = Brand, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Total check-in", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${totalCheckins}x", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            if (checked) "✅ Check-in hari ini sudah berhasil." else "Check-in hanya dapat dilakukan sekali setiap hari.",
            color = if (checked) Color(0xFF178A3A) else PointaskMuted, fontSize = 11.sp,
        )
        GlowButton(
            text = when {
                !state.loaded -> "Memuat data..."
                claiming -> "Memproses..."
                checked -> "Sudah Check-in Hari Ini"
                else -> "Check-in Sekarang +${PointRules.DAILY_CHECKIN}"
            },
            enabled = state.loaded && !checked && !claiming,
            loading = claiming,
            onClick = {
                claiming = true
                message = ""
                Rewards.claimCheckIn { result ->
                    claiming = false
                    message = when (result) {
                        is Rewards.ClaimResult.Success -> buildString {
                            append("Berhasil! +${PointRules.DAILY_CHECKIN} poin. Total poin: ${Rewards.formatPoints(result.points)}.")
                            result.warning?.let { append(" ").append(it) }
                        }
                        Rewards.ClaimResult.AlreadyCheckedIn -> "Anda sudah check-in hari ini. Reset berikutnya pukul 00.00 WIB."
                        Rewards.ClaimResult.WatchLimitReached -> "Batas klaim hari ini sudah tercapai."
                        is Rewards.ClaimResult.Error -> result.message
                    }
                }
            },
        )
        if (message.isNotEmpty()) Text(
            message,
            color = when {
                message.startsWith("Berhasil") && (message.contains("gagal", ignoreCase = true) || message.contains("belum tersimpan", ignoreCase = true)) -> Color(0xFFB45309)
                message.startsWith("Berhasil") -> Color(0xFF178A3A)
                message.startsWith("Gagal") -> Color(0xFFC62828)
                else -> Ink
            },
            fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun CheckInCalendar(checkedDates: Set<String>, today: String) {
    val todayDate = remember(today) { runCatching { LocalDate.parse(today) }.getOrNull() }
    val currentMonth = remember(todayDate) {
        todayDate?.let { YearMonth.from(it) } ?: YearMonth.now(ZoneId.of("Asia/Jakarta"))
    }
    var month by remember(today) { mutableStateOf(currentMonth) }
    val monthFormat = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID")) }
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    val days = month.lengthOfMonth()

    Column(
        Modifier.fillMaxWidth().background(Page_, RoundedCornerShape(14.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Kalender Check-in", Modifier.weight(1f), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "‹",
                Modifier.clickable { month = month.minusMonths(1) }.padding(horizontal = 7.dp, vertical = 1.dp),
                color = Brand, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
            )
            Text(month.format(monthFormat), color = Ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Text(
                "›",
                Modifier.clickable(enabled = month < currentMonth) { month = month.plusMonths(1) }
                    .padding(horizontal = 7.dp, vertical = 1.dp),
                color = if (month < currentMonth) Brand else PointaskMuted.copy(alpha = .45f),
                fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { label ->
                Text(
                    label, Modifier.weight(1f), color = PointaskMuted, fontSize = 8.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
            }
        }
        val cells: List<LocalDate?> = List<LocalDate?>(leading) { null } + (1..days).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val key = date.toString()
                        val isChecked = key in checkedDates
                        val isToday = key == today
                        val isFuture = todayDate != null && date.isAfter(todayDate)
                        val marker = Modifier.size(28.dp).clip(CircleShape)
                            .background(if (isChecked) Color(0xFF16A34A) else Color.Transparent)
                        Box(
                            Modifier.weight(1f).padding(1.dp).height(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                if (isToday) marker.border(2.dp, Brand, CircleShape) else marker,
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    color = when {
                                        isChecked -> Color.White
                                        isFuture -> PointaskMuted.copy(alpha = .5f)
                                        else -> Ink
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = if (isChecked || isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(
            "Hijau = sudah check-in • ${PointRules.DAILY_CHECKIN} poin/hari • reset 00.00 WIB",
            color = PointaskMuted, fontSize = 9.sp,
        )
    }
}

@Composable
fun DailyWatchCard(onMessage: (String) -> Unit) {
    val user = rememberUser()
    val state = rememberRewardState(user?.uid)
    val ad = rememberRewardedAd()
    val count = state.watchCountToday
    val limitReached = count >= Rewards.DAILY_WATCH_LIMIT

    WhiteCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("🎬 Tonton Iklan Harian", Modifier.weight(1f), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text("$count/${Rewards.DAILY_WATCH_LIMIT}", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            "Dapatkan ${Rewards.WATCH_POINTS} poin setiap tonton. Maksimal ${Rewards.DAILY_WATCH_LIMIT}x per hari.",
            color = Ink, fontSize = 11.sp,
        )
        LinearProgressIndicator(
            progress = { count / Rewards.DAILY_WATCH_LIMIT.toFloat() },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = Brand,
            trackColor = Page_,
        )
        GlowButton(
            text = when {
                limitReached -> "Batas ${Rewards.DAILY_WATCH_LIMIT}x Tercapai"
                ad.loading -> "Menyiapkan Iklan..."
                ad.ready -> "Tonton Iklan +${Rewards.WATCH_POINTS} Poin"
                else -> "Muat Iklan"
            },
            enabled = !limitReached && !ad.loading,
            loading = ad.loading,
            onClick = {
                if (ad.ready) ad.show(
                    onReward = {
                        Rewards.claimWatch { result ->
                            onMessage(
                                when (result) {
                                    is Rewards.ClaimResult.Success ->
                                        "Berhasil! +${Rewards.WATCH_POINTS} poin. Progres hari ini ${result.count}/${Rewards.DAILY_WATCH_LIMIT}."
                                    Rewards.ClaimResult.WatchLimitReached ->
                                        "Batas ${Rewards.DAILY_WATCH_LIMIT}x tonton hari ini sudah tercapai."
                                    Rewards.ClaimResult.AlreadyCheckedIn -> "Klaim tidak dapat diproses."
                                    is Rewards.ClaimResult.Error -> result.message
                                }
                            )
                        }
                    },
                    onUnavailable = onMessage,
                ) else ad.load()
            },
        )
        if (ad.error.isNotEmpty() && !ad.ready) {
            Text("Iklan gagal dimuat. Ketuk Muat Iklan untuk mencoba lagi.", color = Color(0xFFC62828), fontSize = 10.sp)
        }
        Text("Poin masuk otomatis setelah iklan selesai ditonton.", color = PointaskMuted, fontSize = 10.sp)
    }
}
