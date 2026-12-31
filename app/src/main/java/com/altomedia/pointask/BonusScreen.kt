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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Round = RoundedCornerShape(18.dp)
private val PillShape = RoundedCornerShape(12.dp)
private val ActionShape = RoundedCornerShape(14.dp)
private val Card_ = Brush.horizontalGradient(listOf(Color(0xFFEDE9FF), Color(0xFFB9B4FF), Color(0xFF5B7BFF)))
private val Pill = Brush.horizontalGradient(listOf(Color(0xFF4B16B8), Color(0xFF8B35F0)))

@Composable
private fun Bold(text: String, size: Int = 16, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun BonusScreen(back: () -> Unit, checkin: () -> Unit, referral: () -> Unit, spin: () -> Unit, lucky: () -> Unit, airdrop: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BackButton(back, Modifier.size(40.dp))
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Bold("PoinTask", 18, Gold)
            Text("Dapatkan Bonus, Tingkatkan Poin Anda!", color = Color.White, fontSize = 10.sp)
        }
        Bold("Bonus", 22, Color.White)
    }
    val config = AppConfig.current
    var adMessage by remember { mutableStateOf("") }
    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), Arrangement.spacedBy(6.dp)) {
        if (config.checkinActive) BonusCard("📅 Check-in 7 Hari", "Check-in 7 hari berturut-turut. Bonus ${Rewards.checkinPoints(1)}–${Rewards.checkinPoints(7)} poin.",
            R.drawable.bonus_checkin, "Check-in Sekarang ›", checkin)
        if (config.referralActive) BonusCard("👥 Bonus Referral", "Ajak teman bergabung. Anda dan teman masing-masing mendapat ${PointRules.REFERRAL_BONUS} poin, maksimal ${PointRules.MAX_REFERRALS} teman.",
            R.drawable.bonus_friends, "Mulai Referral ›", referral)
        BonusCard("🎡 Spin Bonus", "Putar roda keberuntungan dan menangkan poin.",
            R.drawable.bonus_wheel, "Let's Go ›", spin)
        DailyWatchCard { adMessage = it }
        if (adMessage.isNotBlank()) {
            Text(adMessage, color = Ink, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        }
        AdBanner()
        if (config.promoActive) BonusCard("🎁 Lucky Box", "Buka kotak hadiah berisi bonus.", R.drawable.bonus_lucky, "Buka Lucky Box ›", lucky)
        if (config.eventActive) BonusCard("📣 Weekly Airdrop", "Ikuti undian mingguan dan menangkan hadiah poin besar.", R.drawable.bonus_event, "Ikuti Airdrop ›", airdrop)
    }
}

@Composable
private fun BonusCard(title: String, body: String, art: Int, action: String, onClick: () -> Unit) =
    Column(
        Modifier.fillMaxWidth().background(Card_, Round).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                Box(
                    Modifier.background(Pill, PillShape).padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Image(
                painterResource(R.drawable.btn_lets_go),
                contentDescription = action,
                modifier = Modifier.height(30.dp).aspectRatio(551f / 172f)
                    .shadow(8.dp, ActionShape, spotColor = Gold.copy(alpha = .7f), ambientColor = Violet.copy(alpha = .35f))
                    .clip(ActionShape).clickable(onClick = onClick),
                contentScale = ContentScale.Fit,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                body, Modifier.weight(1.25f).padding(horizontal = 2.dp, vertical = 1.dp),
                color = Ink, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold,
            )
            Image(
                painterResource(art), null,
                Modifier.weight(.75f).height(42.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
