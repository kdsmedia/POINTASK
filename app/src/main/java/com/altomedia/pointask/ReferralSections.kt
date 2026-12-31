package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
private val ReferralCardShape = RoundedCornerShape(22.dp)

private fun referralDate(epochMillis: Long): String =
    if (epochMillis <= 0) "-" else ReferralDate.format(Instant.ofEpochMilli(epochMillis).atZone(ReferralWib))

@Composable
fun ReferralScreen() {
    val user = rememberUser()
    val entries = rememberReferralEntries(user?.uid)
    Column(
        Modifier.fillMaxWidth().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ReferralHero()
        ReferralCodeSection()
        ReferralStats(entries)
        ReferralInputSection()
        AdBanner()
        InvitedUsersSection(entries)
    }
}

@Composable
private fun ReferralHero() {
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 3.dp)) {
        Box(
            Modifier.matchParentSize().offset(y = 7.dp).clip(shape)
                .background(Brush.horizontalGradient(listOf(Color(0xFFC9B8FF), Color(0xFF8B35F0)))),
        )
        Row(
            Modifier.fillMaxWidth()
                .shadow(
                    16.dp, shape,
                    spotColor = Violet.copy(alpha = .38f),
                    ambientColor = Brand.copy(alpha = .24f),
                )
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFF8F5FF), Color(0xFFE6DDFF), Color(0xFFCDBDFF)),
                    )
                )
                .border(1.dp, Color.White.copy(alpha = .72f), shape)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "BONUS REFERRAL",
                    color = Brand,
                    fontSize = 9.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Ajak Teman,\nRaih ${PointRules.REFERRAL_BONUS} Poin",
                    color = Ink,
                    fontSize = 22.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Anda dan teman masing-masing dapat ${PointRules.REFERRAL_BONUS} poin. Maksimal ${PointRules.MAX_REFERRALS} teman.",
                    color = Color(0xFF5B5478),
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(88.dp).background(
                        Brush.radialGradient(listOf(Color.White.copy(alpha = .9f), Color.Transparent)),
                        CircleShape,
                    ),
                )
                Art(R.drawable.art_gifts, 104.dp)
            }
        }
    }
}

@Composable
private fun ReferralStats(entries: List<ReferralEntry>?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        StatCard("+${PointRules.REFERRAL_BONUS}", "Per teman", 0, Modifier.weight(1f))
        StatCard("${PointRules.MAX_REFERRALS}", "Maks. teman", 1, Modifier.weight(1f))
        StatCard(entries?.size?.toString() ?: "...", "Diundang", 2, Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(value: String, label: String, index: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val colors = when (index % 3) {
        0 -> listOf(Color(0xFFFFF8E1), Color(0xFFFFE3A3))
        1 -> listOf(Color(0xFFF1EDFF), Color(0xFFD8CDFF))
        else -> listOf(Color(0xFFE8FAF4), Color(0xFFC5F1E3))
    }
    val accent = when (index % 3) {
        0 -> Color(0xFFB36A00)
        1 -> Brand
        else -> Color(0xFF087F5B)
    }
    Column(
        modifier.shadow(8.dp, shape, spotColor = accent.copy(alpha = .18f))
            .clip(shape).background(Brush.verticalGradient(colors))
            .border(1.dp, Color.White.copy(alpha = .7f), shape)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = accent, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, color = Ink.copy(alpha = .72f), fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ReferralInputSection() {
    val user = rememberUser() ?: return
    val state = rememberRewardState(user.uid)
    var code by remember(user.uid) { mutableStateOf("") }
    var message by remember(user.uid) { mutableStateOf("") }
    var claiming by remember(user.uid) { mutableStateOf(false) }
    val claimed = state.referralClaimed
    val config = AppConfig.current
    val canClaim = !claimed && !claiming && state.loaded && code.length == 6 && config.referralActive

    Column(
        Modifier.fillMaxWidth()
            .shadow(
                14.dp, ReferralCardShape,
                spotColor = Brand.copy(alpha = .16f),
                ambientColor = Violet.copy(alpha = .12f),
            )
            .clip(ReferralCardShape)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF8F5FF))))
            .border(1.dp, Color(0xFFE4DEFF), ReferralCardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(Brand, Violet))),
                contentAlignment = Alignment.Center,
            ) {
                Text("🎟️", fontSize = 18.sp)
            }
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text("Punya Kode Referral?", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Masukkan kode 6 digit dari teman. Kode hanya bisa diklaim satu kali seumur hidup akun.",
                    color = PointaskMuted, fontSize = 10.sp, lineHeight = 13.sp,
                )
            }
        }
        OutlinedTextField(
            value = code,
            onValueChange = { input -> code = input.filter { it.isDigit() }.take(6) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !claimed && !claiming && state.loaded && config.referralActive,
            label = { Text("Kode referral") },
            placeholder = { Text("Contoh: 123456") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Brand,
                unfocusedBorderColor = Color(0xFFD8D0F5),
                focusedLabelColor = Brand,
                cursorColor = Brand,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
            ),
        )
        Box(
            Modifier.fillMaxWidth().height(46.dp)
                .shadow(if (canClaim) 8.dp else 0.dp, RoundedCornerShape(14.dp), spotColor = Violet.copy(alpha = .38f))
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (canClaim) {
                        Brush.horizontalGradient(listOf(Brand, Violet))
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xFFBDB6D6), Color(0xFFD8D2EA)))
                    }
                )
                .clickable(enabled = canClaim) {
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
            contentAlignment = Alignment.Center,
        ) {
            Text(
                when {
                    !config.referralActive -> "Referral Dinonaktifkan"
                    claimed -> "Sudah Diklaim"
                    claiming -> "Memproses..."
                    !state.loaded -> "Memuat..."
                    else -> "Klaim Sekarang"
                },
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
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
private fun InvitedUsersSection(entries: List<ReferralEntry>?) {
    Column(
        Modifier.fillMaxWidth()
            .shadow(
                14.dp, ReferralCardShape,
                spotColor = Brand.copy(alpha = .15f),
                ambientColor = Violet.copy(alpha = .12f),
            )
            .clip(ReferralCardShape)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF8F5FF))))
            .border(1.dp, Color(0xFFE4DEFF), ReferralCardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF16A34A), Color(0xFF4ADE80)))),
                contentAlignment = Alignment.Center,
            ) {
                Text("👥", fontSize = 18.sp)
            }
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text("Teman yang Diundang", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text("Daftar referral yang masuk lewat kode Anda", color = PointaskMuted, fontSize = 10.sp)
            }
            Box(
                Modifier.clip(CircleShape).background(Brush.horizontalGradient(listOf(Brand, Violet)))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text("${entries?.size ?: 0}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        when {
            entries == null -> LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = Brand,
                trackColor = Color(0xFFE4DEFF),
            )
            entries.isEmpty() -> Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF7F4FF)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("✨", fontSize = 20.sp)
                Text(
                    "Belum ada teman yang menggunakan kode referral Anda. Bagikan kode untuk mulai mengumpulkan bonus.",
                    modifier = Modifier.padding(start = 8.dp),
                    color = PointaskMuted, fontSize = 10.sp, lineHeight = 14.sp,
                )
            }
            else -> entries.forEach { entry -> ReferralRow(entry) }
        }
    }
}

@Composable
private fun ReferralRow(entry: ReferralEntry) {
    val success = entry.status == "success"
    val title = entry.name.ifBlank { entry.email.ifBlank { "Pengguna" } }
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier.fillMaxWidth()
            .shadow(4.dp, shape, spotColor = Color(0xFF4A22D9).copy(alpha = .10f))
            .clip(shape).background(Color.White)
            .border(1.dp, Color(0xFFEDE9FA), shape)
            .padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Brand, Violet))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title.firstOrNull()?.uppercase() ?: "P",
                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(
                title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (entry.email.isNotBlank() && entry.email != title) entry.email
                else "Bergabung ${referralDate(entry.joinedAt)}",
                color = PointaskMuted, fontSize = 9.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (success) "Berhasil" else "Pending",
                Modifier.clip(CircleShape)
                    .background(
                        if (success) Brush.horizontalGradient(listOf(Color(0xFF16A34A), Color(0xFF4ADE80)))
                        else Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFFBBF24)))
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold,
            )
            Text(
                if (success) "+${entry.bonus} poin" else "Menunggu bonus",
                modifier = Modifier.padding(top = 3.dp),
                color = if (success) Color(0xFF178A3A) else Color(0xFFB45309),
                fontSize = 9.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}
