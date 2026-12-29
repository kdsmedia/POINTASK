package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ReferralWib = ZoneId.of("Asia/Jakarta")
private val ReferralDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("id", "ID"))

private fun referralDate(epochMillis: Long): String =
    if (epochMillis <= 0) "-" else ReferralDate.format(Instant.ofEpochMilli(epochMillis).atZone(ReferralWib))

@Composable
fun ReferralContent() {
    ReferralCodeSection()
    ReferralInputSection()
    AdBanner()
    InvitedUsersSection()
}

@Composable
private fun ReferralInputSection() {
    val user = rememberUser() ?: return
    val state = rememberRewardState(user.uid)
    var code by remember(user.uid) { mutableStateOf("") }
    var message by remember(user.uid) { mutableStateOf("") }
    var claiming by remember(user.uid) { mutableStateOf(false) }
    val claimed = state.referralClaimed

    Column(
        Modifier.fillMaxWidth().background(Page_, RoundedCornerShape(14.dp)).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Punya Kode Referral?", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Masukkan kode 6 digit dari teman. Kode hanya bisa diklaim satu kali seumur hidup akun.",
            color = PointaskMuted, fontSize = 10.sp,
        )
        OutlinedTextField(
            value = code,
            onValueChange = { input -> code = input.filter { it.isDigit() }.take(6) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !claimed && !claiming && state.loaded,
            label = { Text("Kode referral") },
            placeholder = { Text("Contoh: 123456") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        )
        Button(
            onClick = {
                claiming = true
                message = ""
                ReferralStore.claim(code) { result ->
                    claiming = false
                    message = when (result) {
                        is ReferralStore.ClaimResult.Success -> {
                            code = ""
                            "Berhasil! +${result.bonus} poin masuk ke saldo Anda. Bonus untuk pengundang diproses otomatis."
                        }
                        ReferralStore.ClaimResult.AlreadyClaimed ->
                            "Kode referral sudah pernah digunakan. Fitur ini hanya bisa dipakai sekali."
                        ReferralStore.ClaimResult.OwnCode ->
                            "Anda tidak dapat menggunakan kode referral milik sendiri."
                        ReferralStore.ClaimResult.InvalidCode ->
                            "Kode referral tidak valid."
                        ReferralStore.ClaimResult.LimitReached ->
                            "Kode referral sudah mencapai batas ${PointRules.MAX_REFERRALS} teman."
                        is ReferralStore.ClaimResult.Error -> result.message
                    }
                }
            },
            enabled = !claimed && !claiming && state.loaded && code.length == 6,
            modifier = Modifier.fillMaxWidth().height(42.dp),
            colors = ButtonDefaults.buttonColors(Brand, Color.White),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(
                when {
                    claimed -> "Sudah Diklaim"
                    claiming -> "Memproses..."
                    !state.loaded -> "Memuat..."
                    else -> "Klaim"
                },
                fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        if (claimed) {
            Text(
                "Kode referral sudah diklaim permanen. Kolom input dan tombol klaim dinonaktifkan.",
                color = Color(0xFF178A3A), fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        if (message.isNotEmpty()) {
            Text(
                message,
                color = when {
                    message.startsWith("Berhasil") -> Color(0xFF178A3A)
                    message.startsWith("Anda") || message.startsWith("Kode") -> Color(0xFFB45309)
                    else -> Color(0xFFC62828)
                },
                fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun InvitedUsersSection() {
    val user = rememberUser() ?: return
    val entries = rememberReferralEntries(user.uid)
    Column(
        Modifier.fillMaxWidth().background(Page_, RoundedCornerShape(14.dp)).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Teman yang Diundang", Modifier.weight(1f), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text("${entries?.size ?: 0}", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
        val list = entries
        when {
            list == null -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Brand)
            list.isEmpty() -> Text(
                "Belum ada teman yang menggunakan kode referral Anda.",
                color = PointaskMuted, fontSize = 10.sp,
            )
            else -> list.forEach { entry -> ReferralRow(entry) }
        }
    }
}

@Composable
private fun ReferralRow(entry: ReferralEntry) {
    val success = entry.status == "success"
    val title = entry.name.ifBlank { entry.email.ifBlank { "Pengguna" } }
    Column(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (entry.email.isNotBlank() && entry.email != title) {
                    Text(
                        entry.email, color = PointaskMuted, fontSize = 9.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                if (success) "Berhasil" else "Pending",
                Modifier.background(
                    if (success) Color(0xFF16A34A) else Color(0xFFF59E0B),
                    RoundedCornerShape(8.dp),
                ).padding(horizontal = 7.dp, vertical = 2.dp),
                color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Bergabung ${referralDate(entry.joinedAt)}", color = PointaskMuted, fontSize = 9.sp)
            Text(
                if (success) "+${entry.bonus} poin" else "Menunggu bonus",
                color = if (success) Color(0xFF178A3A) else Color(0xFFB45309),
                fontSize = 9.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}
