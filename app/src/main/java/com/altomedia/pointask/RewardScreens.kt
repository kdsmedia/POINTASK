package com.altomedia.pointask

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CheckInContent() {
    val user = rememberUser()
    val state = rememberRewardState(user?.uid)
    val ad = rememberRewardedAd()
    var message by remember { mutableStateOf("") }
    val checked = state.checkedInToday

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Art(R.drawable.art_calendar, 100.dp)
        Headline("Check-in Harian", "Tonton iklan reward untuk mendapatkan ${PointRules.DAILY_CHECKIN} poin.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Poin Anda", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(Rewards.formatPoints(state.points), color = Brand, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            if (checked) "✅ Check-in hari ini sudah berhasil." else "Check-in hanya dapat dilakukan sekali setiap hari.",
            color = if (checked) Color(0xFF178A3A) else PointaskMuted, fontSize = 11.sp,
        )
        GlowButton(
            text = when {
                checked -> "Sudah Check-in Hari Ini"
                ad.loading -> "Menyiapkan Iklan..."
                ad.ready -> "Tonton Iklan & Check-in +${PointRules.DAILY_CHECKIN}"
                else -> "Muat Iklan"
            },
            enabled = !checked && !ad.loading,
            loading = ad.loading,
            onClick = {
                if (ad.ready) ad.show(
                    onReward = {
                        Rewards.claimCheckIn { result ->
                            message = when (result) {
                                is Rewards.ClaimResult.Success ->
                                    "Berhasil! +${PointRules.DAILY_CHECKIN} poin. Total poin: ${Rewards.formatPoints(result.points)}."
                                Rewards.ClaimResult.AlreadyCheckedIn -> "Anda sudah check-in hari ini."
                                Rewards.ClaimResult.WatchLimitReached -> "Batas tonton hari ini sudah tercapai."
                                is Rewards.ClaimResult.Error -> result.message
                            }
                        }
                    },
                    onUnavailable = { message = it },
                ) else ad.load()
            },
        )
        if (ad.error.isNotEmpty() && !ad.ready) {
            Text("Iklan gagal dimuat. Ketuk Muat Iklan untuk mencoba lagi.", color = Color(0xFFC62828), fontSize = 10.sp)
        }
        if (message.isNotEmpty()) Text(message, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                                        "Berhasil! +${Rewards.WATCH_POINTS} poin. Progres hari ini ${result.watchCount}/${Rewards.DAILY_WATCH_LIMIT}."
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
