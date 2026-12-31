package com.altomedia.pointask

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    var clockReady by remember { mutableStateOf(false) }
    var rewardPopup by remember { mutableStateOf<Rewards.ClaimResult.Success?>(null) }
    val ad = rememberRewardedAd()
    val config = AppConfig.current

    LaunchedEffect(Unit) {
        Rewards.startClock()
        while (!Rewards.isClockSynced()) {
            Rewards.startClock()
            delay(500)
        }
        clockReady = true
        today = Rewards.today()
        while (true) {
            delay(60_000)
            today = Rewards.today()
        }
    }

    val checked = state.lastCheckin == today
    val checkedDates = if (state.lastCheckin.isBlank()) history else history + state.lastCheckin
    val totalCheckins = maxOf(state.checkinCount, checkedDates.size)
    val claimedDays = Rewards.claimedStreakDays(state.lastCheckin, state.streakDay, today)
    val nextDay = Rewards.claimableStreakDay(state.lastCheckin, state.streakDay, today)
    val nextPoints = Rewards.checkinPoints(nextDay)
    val broken = Rewards.streakBroken(state.lastCheckin, today)

    fun claim() {
        claiming = true
        message = ""
        Rewards.claimCheckIn { result ->
            claiming = false
            today = Rewards.today()
            message = when (result) {
                is Rewards.ClaimResult.Success -> buildString {
                    append("Berhasil! +${Rewards.formatPoints(result.awarded)} poin (Hari ${result.day}). Total poin: ${Rewards.formatPoints(result.points)}.")
                    result.warning?.let { append(" ").append(it) }
                }
                Rewards.ClaimResult.AlreadyCheckedIn -> "Anda sudah check-in hari ini. Streak berlanjut besok pukul 00.00 WIB."
                Rewards.ClaimResult.WatchLimitReached -> "Batas klaim hari ini sudah tercapai."
                is Rewards.ClaimResult.Error -> result.message
            }
            if (result is Rewards.ClaimResult.Success) rewardPopup = result
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Art(R.drawable.art_calendar, 92.dp)
        Headline("Check-in 7 Hari", "Bonus makin besar setiap hari: ${Rewards.checkinPoints(1)} → ${Rewards.checkinPoints(7)} poin. Reset pukul 00.00 WIB.")
        StreakBoard(claimedDays = claimedDays, todayDay = nextDay, checked = checked)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Poin Anda", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(Rewards.formatPoints(state.points), color = Brand, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Total check-in", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${totalCheckins}x", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            text = when {
                !clockReady -> "Menyinkronkan waktu server. Tunggu sebentar..."
                !config.checkinActive -> "Check-in sedang dinonaktifkan oleh administrator."
                checked -> "✅ Check-in hari ini selesai. Kembali besok untuk melanjutkan streak."
                broken -> "⚠️ Satu hari terlewat. Streak dimulai lagi dari Hari 1."
                else -> "Check-in sekali sehari. Jangan lewatkan agar bonus terus naik."
            },
            color = when {
                checked -> Color(0xFF178A3A)
                broken -> Color(0xFFB45309)
                else -> PointaskMuted
            },
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
        GlowButton(
            text = when {
                !clockReady -> "Menyinkronkan waktu..."
                !config.checkinActive -> "Check-in Dinonaktifkan"
                !state.loaded -> "Memuat data..."
                claiming -> "Memproses..."
                checked -> "Sudah Check-in Hari Ini"
                ad.loading -> "Menyiapkan Iklan..."
                ad.ready -> "Tonton Iklan & Check-in • +${Rewards.formatPoints(nextPoints)} poin"
                else -> "Muat Iklan Check-in"
            },
            enabled = state.loaded && clockReady && !checked && !claiming && config.checkinActive && !ad.loading,
            loading = claiming || ad.loading,
            onClick = {
                if (ad.ready) {
                    ad.show(
                        onReward = { claim() },
                        onUnavailable = { message = it },
                    )
                } else {
                    message = "Menyiapkan iklan check-in..."
                    ad.load()
                }
            },
        )
        Text(
            "Tonton iklan hadiah sampai selesai. Poin check-in diberikan setelah iklan selesai.",
            color = PointaskMuted, fontSize = 9.sp, textAlign = TextAlign.Center,
        )
        if (ad.error.isNotEmpty() && !ad.ready) {
            Text("Iklan gagal dimuat. Ketuk Muat Iklan Check-in untuk mencoba lagi.", color = Color(0xFFC62828), fontSize = 10.sp)
        }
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
        CheckInCalendar(checkedDates = checkedDates, today = today)
    }

    rewardPopup?.let { result ->
        CheckinRewardDialog(result) { rewardPopup = null }
    }
}

@Composable
private fun StreakBoard(claimedDays: Int, todayDay: Int, checked: Boolean) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFF7F9FF), Color(0xFFFFFBF2))))
            .border(1.dp, Color(0x14000000), RoundedCornerShape(18.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hadiah 7 Hari", Modifier.weight(1f), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text("$claimedDays/${Rewards.CHECKIN_MAX_DAY} selesai", color = Brand, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { claimedDays / Rewards.CHECKIN_MAX_DAY.toFloat() },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = Color(0xFFFF9F1C),
            trackColor = Color(0xFFFFE8C2),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..Rewards.CHECKIN_MAX_DAY).chunked(4).forEach { days ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEach { day ->
                        StreakDayCard(
                            day = day,
                            claimed = day <= claimedDays,
                            today = !checked && day == todayDay,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(4 - days.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun StreakDayCard(day: Int, claimed: Boolean, today: Boolean, modifier: Modifier = Modifier) {
    val points = Rewards.checkinPoints(day)
    val background = when {
        claimed -> Brush.linearGradient(listOf(Color(0xFF16A34A), Color(0xFF22C55E)))
        today -> Brush.linearGradient(listOf(Color(0xFFFFC94A), Color(0xFFFF8A00)))
        else -> Brush.linearGradient(listOf(Color.White, Color(0xFFF3F5FF)))
    }
    val foreground = if (claimed || today) Color.White else Ink
    val secondary = if (claimed || today) Color.White.copy(alpha = .86f) else PointaskMuted
    Column(
        modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(
                1.dp,
                when {
                    today -> Color.White.copy(alpha = .85f)
                    claimed -> Color.White.copy(alpha = .25f)
                    else -> Color(0x12000000)
                },
                RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 3.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(if (claimed) "✓" else "🎁", color = foreground, fontSize = 17.sp)
        Text("Hari $day", color = foreground, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text("+${Rewards.formatPoints(points)}", color = foreground, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(
            when {
                claimed -> "Selesai"
                today -> "Hari ini"
                else -> "Terkunci"
            },
            color = secondary, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        )
    }
}

@Composable
private fun CheckinRewardDialog(result: Rewards.ClaimResult.Success, onDismiss: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    LaunchedEffect(Unit) {
        delay(3_200)
        visible = false
        delay(220)
        onDismiss()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + scaleIn(initialScale = .72f),
                exit = fadeOut() + scaleOut(targetScale = .82f),
            ) {
                Column(
                    Modifier.fillMaxWidth(.84f).clip(RoundedCornerShape(26.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFF8E5), Color.White)))
                        .border(1.dp, Color(0x33FFB300), RoundedCornerShape(26.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text("🎉", fontSize = 40.sp)
                    Text("Check-in Berhasil!", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Hari ${result.day} dari ${Rewards.CHECKIN_MAX_DAY}", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("+${Rewards.formatPoints(result.awarded)} poin", color = Color(0xFF178A3A), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Total poin: ${Rewards.formatPoints(result.points)}", color = PointaskMuted, fontSize = 11.sp)
                    Text(
                        if (result.day >= Rewards.CHECKIN_MAX_DAY) {
                            "Siklus baru dimulai besok: +${Rewards.checkinPoints(1)} poin"
                        } else {
                            "Besok: +${Rewards.checkinPoints(result.day + 1)} poin"
                        },
                        color = Color(0xFF8A5A00), fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    GlowButton("Lanjut", onClick = onDismiss)
                }
            }
        }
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
            "Hijau = sudah check-in • Bonus harian ${Rewards.checkinPoints(1)}–${Rewards.checkinPoints(7)} poin • reset 00.00 WIB",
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
