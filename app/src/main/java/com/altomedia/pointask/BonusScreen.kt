package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Round = RoundedCornerShape(22.dp)
private val Card_ = Brush.horizontalGradient(listOf(Color(0xFFEDE9FF), Color(0xFFB9B4FF), Color(0xFF5B7BFF)))
private val Pill = Brush.horizontalGradient(listOf(Color(0xFF4B16B8), Color(0xFF8B35F0)))

@Composable
private fun Bold(text: String, size: Int = 16, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun BonusScreen(back: () -> Unit, checkin: () -> Unit, referral: () -> Unit) {
    var soon by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Brand).clickable(onClick = back), Alignment.Center) {
            Bold("←", 20, Color.White)
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Bold("PoinTask", 18, Gold)
            Text("Dapatkan Bonus, Tingkatkan Poin Anda!", color = Color.White, fontSize = 10.sp)
        }
        Bold("Bonus", 22, Color.White)
    }
    Column(Modifier.padding(8.dp), Arrangement.spacedBy(8.dp)) {
        BonusCard("📅 Check-in Harian", "Check-in setiap hari dan dapatkan ${PointRules.DAILY_CHECKIN} poin.",
            R.drawable.bonus_checkin, "Check-in Sekarang ›", checkin)
        BonusCard("👥 Bonus Referral", "Ajak teman bergabung. ${PointRules.REFERRAL_BONUS} poin per teman, maksimal ${PointRules.MAX_REFERRALS} teman.",
            R.drawable.bonus_friends, "Mulai Referral ›", referral)
        AdBanner()
        BonusCard("🎡 Spin Bonus", "Putar roda keberuntungan.", R.drawable.bonus_wheel, "Putar Sekarang ›") { soon = "Spin Bonus" }
        BonusCard("🎁 Lucky Box", "Buka kotak hadiah berisi bonus.", R.drawable.bonus_lucky, "Buka Lucky Box ›") { soon = "Lucky Box" }
        BonusCard("📣 Bonus Event", "Ikuti event dan promo menarik.", R.drawable.bonus_event, "Lihat Event ›") { soon = "Bonus Event" }
    }
    soon?.let {
        PointaskDialog(
            title = it,
            confirmText = "Mengerti",
            onConfirm = { soon = null },
            onDismiss = { soon = null },
            cancelText = null,
        ) { Text("Fitur ini belum tersedia.") }
    }
}

@Composable
private fun BonusCard(title: String, body: String, art: Int, action: String, onClick: () -> Unit) =
    Column(Modifier.fillMaxWidth().background(Card_, Round).padding(8.dp)) {
        Box(Modifier.background(Pill, Round).padding(horizontal = 12.dp, vertical = 5.dp)) { Bold(title, 14, Color.White) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(body, Modifier.weight(1f).padding(4.dp), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Image(painterResource(art), null, Modifier.weight(1.15f).height(64.dp), contentScale = ContentScale.Fit)
        }
        Button(onClick, Modifier.align(Alignment.End).height(32.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(Color(0xFF5A1FD6))) { Text(action, fontSize = 12.sp) }
    }
