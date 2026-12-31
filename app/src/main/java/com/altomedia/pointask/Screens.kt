package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

enum class Sub(val title: String) { CHECKIN("Check-in Harian"), REFERRAL("Referral"), SPIN("Spin Bonus"), LUCKY("Lucky Box"), AIRDROP("Weekly Airdrop"), REDEEM("Penukaran"), RANKING("Peringkat & Badge") }

@Composable
fun Screen(tab: Menu, sub: Sub?, open: (Sub) -> Unit, go: (Menu) -> Unit, back: () -> Unit, openAdmin: () -> Unit = {}) {
    val current = sub
    if (current != null) {
        Header(current.title, back)
        if (current == Sub.SPIN) {
            Column(Modifier.padding(10.dp)) {
                SpinBonusBlock()
                AdBanner()
            }
            return
        }
        if (current == Sub.LUCKY) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdBanner(AdIds.bannerTop)
                LuckyBoxBlock()
                AdBanner(AdIds.bannerBottom)
            }
            return
        }
        if (current == Sub.RANKING) {
            RankingScreen()
            return
        }
        if (current == Sub.AIRDROP) {
            AirdropScreen()
            return
        }
        if (current == Sub.REFERRAL) {
            ReferralScreen()
            return
        }
        Column(Modifier.padding(10.dp)) {
            WhiteCard {
                when (current) {
                    Sub.CHECKIN -> CheckInContent()
                    Sub.REFERRAL -> Unit
                    Sub.REDEEM -> {
                        Art(R.drawable.art_prize, 140.dp)
                        Headline("Tukar Poin Anda", "Minimum ${Rewards.formatPoints(PointRules.MIN_REDEEM)} poin (setara 1 USD).")
                        RedeemPayoutCard(onEdit = { go(Menu.PROFIL) })
                    }
                    Sub.SPIN, Sub.LUCKY, Sub.AIRDROP, Sub.RANKING -> Unit
                }
                if (current != Sub.CHECKIN && current != Sub.REFERRAL && current != Sub.REDEEM) Text("Segera hadir", color = Brand, fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    when (tab) {
        Menu.HOME -> HomeScreen(go, open)
        Menu.BONUS -> BonusScreen(
            back = { go(Menu.HOME) },
            checkin = { open(Sub.CHECKIN) },
            referral = { open(Sub.REFERRAL) },
            spin = { open(Sub.SPIN) },
            lucky = { open(Sub.LUCKY) },
            airdrop = { open(Sub.AIRDROP) },
        )
        Menu.TASK -> TaskScreen(back = { go(Menu.HOME) })
        Menu.POIN -> PoinScreen(back = { go(Menu.HOME) }, redeem = { open(Sub.REDEEM) }, bonus = { go(Menu.BONUS) })
        Menu.PROFIL -> ProfilPage(back = { go(Menu.HOME) }, history = { go(Menu.POIN) }, onAdmin = openAdmin)
    }
}

@Composable
private fun RedeemPayoutCard(onEdit: () -> Unit) {
    val user = rememberUser() ?: return
    val ref = remember(user.uid) { FirebaseDatabase.getInstance().getReference("users/${user.uid}/payout") }
    val pointsRef = remember(user.uid) { FirebaseDatabase.getInstance().getReference("users/${user.uid}/rewards/points") }
    var payout by remember(user.uid) { mutableStateOf(PayoutAccount()) }
    var points by remember(user.uid) { mutableStateOf(0L) }
    var request by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    DisposableEffect(pointsRef) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) { points = (snap.value as? Number)?.toLong() ?: 0L }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        pointsRef.addValueEventListener(listener)
        onDispose { pointsRef.removeEventListener(listener) }
    }

    DisposableEffect(ref) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) { payout = snap.toPayoutAccount() }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    val method = payout.type
    Column(
        Modifier.fillMaxWidth().background(Page_, RoundedCornerShape(14.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rekening Tujuan", Modifier.weight(1f), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            if (method != null && payout.isConfigured) {
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                    Text("Ubah", color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (method != null && payout.isConfigured) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(method.logo), method.label, Modifier.size(36.dp))
                Column(Modifier.padding(start = 8.dp)) {
                    Text(payout.label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    Text(payout.name, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(payout.displayNumber(), color = PointaskMuted, fontSize = 11.sp)
                }
            }
            Text("Rekening otomatis terisi dari Profil.", color = PointaskMuted, fontSize = 10.sp)
        } else {
            Text("Rekening belum diatur. Lengkapi dulu agar penukaran poin langsung memakai rekening Anda.", color = PointaskMuted, fontSize = 11.sp)
            Button(
                onClick = onEdit, Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(Brand, Color.White),
            ) { Text("Atur Rekening", fontSize = 11.sp) }
        }
        if (payout.isConfigured) {
            Button(
                onClick = {
                    if (points < PointRules.MIN_REDEEM) message = "Saldo minimal ${Rewards.formatPoints(PointRules.MIN_REDEEM)} poin untuk penukaran."
                    else request = true
                },
                Modifier.fillMaxWidth().height(38.dp),
                colors = ButtonDefaults.buttonColors(Color(0xFF7B2FF0), Color.White),
            ) { Text("Ajukan Penukaran", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        if (message.isNotBlank()) Text(message, color = Brand, fontSize = 10.sp)
    }
    if (request) {
        RedeemRequestDialog(
            uid = user.uid,
            name = user.displayName.orEmpty(),
            email = user.email.orEmpty(),
            points = points,
            payout = payout,
            onClose = { request = false },
            onSubmitted = { message = it },
        )
    }
}
