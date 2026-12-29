package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val AirdropCardShape = RoundedCornerShape(18.dp)
private val AirdropPillShape = RoundedCornerShape(12.dp)
private val AirdropMuted = Color(0xFF6C7284)

private sealed interface AirdropDialog {
    data class Joined(val category: AirdropCategory) : AirdropDialog
    data class Insufficient(val category: AirdropCategory, val points: Long) : AirdropDialog
    data class Already(val category: AirdropCategory) : AirdropDialog
    data class Notice(val title: String, val body: String) : AirdropDialog
}

@Composable
fun AirdropScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val user = rememberUser()
    val uid = user?.uid
    val rewardState = rememberRewardState(uid)
    var state by remember(uid) { mutableStateOf(AirdropStore.load(context, uid)) }
    var now by remember { mutableStateOf(AirdropRules.now()) }
    var busyCategory by remember(uid) { mutableStateOf<String?>(null) }
    var message by remember(uid) { mutableStateOf("") }
    var dialog by remember(uid) { mutableStateOf<AirdropDialog?>(null) }
    var showHistory by remember(uid) { mutableStateOf(false) }
    var crediting by remember(uid) { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            now = AirdropRules.now()
            delay(1_000)
        }
    }

    LaunchedEffect(uid, state.entries.size, AirdropRules.currentPeriod(now)) {
        if (uid == null) return@LaunchedEffect
        val drawn = AirdropStore.ensureDraws(context, uid, now)
        if (drawn.isNotEmpty()) state = AirdropStore.load(context, uid)
    }

    LaunchedEffect(uid, state.winners) {
        if (uid == null || crediting) return@LaunchedEffect
        val unpaid = state.winners.firstOrNull { it.uid == uid && !it.paid } ?: return@LaunchedEffect
        crediting = true
        AirdropStore.creditWinner(uid, unpaid) { result ->
            when (result) {
                is AirdropStore.CreditResult.Success, is AirdropStore.CreditResult.AlreadyPaid ->
                    state = AirdropStore.markWinnerPaid(context, uid, unpaid)
                is AirdropStore.CreditResult.Error -> message = result.message
            }
            crediting = false
        }
    }

    fun join(category: AirdropCategory) {
        val currentUser = user
        if (uid == null || currentUser == null) {
            dialog = AirdropDialog.Notice("Belum Masuk", "Silakan masuk terlebih dahulu untuk mengikuti Weekly Airdrop.")
            return
        }
        val period = AirdropRules.currentPeriod(now)
        if (AirdropStore.isJoined(state, uid, category.id, period)) {
            dialog = AirdropDialog.Already(category)
            return
        }
        if (rewardState.points < category.cost) {
            dialog = AirdropDialog.Insufficient(category, rewardState.points)
            return
        }
        busyCategory = category.id
        message = ""
        AirdropStore.debit(uid, category, period) { result ->
            busyCategory = null
            when (result) {
                is AirdropStore.JoinResult.Success, is AirdropStore.JoinResult.AlreadyJoined -> {
                    val name = currentUser.displayName?.trim()?.takeIf { it.isNotEmpty() }
                        ?: currentUser.email?.substringBefore('@').orEmpty().ifBlank { "Pengguna" }
                    val saved = AirdropStore.addEntry(
                        context = context,
                        uid = uid,
                        name = name,
                        email = currentUser.email.orEmpty(),
                        category = category,
                        period = period,
                    )
                    state = AirdropStore.load(context, uid)
                    if (!saved) {
                        message = "Pendaftaran tersimpan di akun, tetapi riwayat lokal belum tersimpan."
                    }
                    dialog = if (result is AirdropStore.JoinResult.AlreadyJoined) {
                        AirdropDialog.Already(category)
                    } else {
                        AirdropDialog.Joined(category)
                    }
                }
                is AirdropStore.JoinResult.Insufficient ->
                    dialog = AirdropDialog.Insufficient(category, result.points)
                is AirdropStore.JoinResult.Error -> message = result.message
            }
        }
    }

    val period = AirdropRules.currentPeriod(now)
    val latestPeriod = AirdropRules.lastCompletedPeriod(now)
    val completedDraw = !now.isBefore(AirdropRules.drawAt(latestPeriod))

    Column(
        Modifier.fillMaxWidth().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AirdropHero(period, now, rewardState.points)
        LocalModeNotice()
        if (message.isNotBlank()) {
            Text(message, color = Color(0xFFC62828), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AirdropRules.CATEGORIES.forEachIndexed { index, category ->
                val joined = uid != null && AirdropStore.isJoined(state, uid, category.id, period)
                val participants = AirdropStore.entriesFor(state, category.id, period).size
                AirdropCategoryCard(
                    category = category,
                    index = index,
                    participants = participants,
                    joined = joined,
                    busy = busyCategory == category.id,
                    modifier = Modifier.weight(1f),
                    onJoin = { join(category) },
                )
            }
        }

        AdBanner(AdIds.bannerTop)

        AirdropSection("🏆 Weekly Winners", "Undian ${AirdropRules.drawLabel(latestPeriod)}") {
            AirdropRules.CATEGORIES.forEach { category ->
                val winner = AirdropStore.winnerFor(state, category.id, latestPeriod)
                WinnerRow(
                    category = category,
                    winner = winner,
                    drawn = completedDraw || ("${category.id}|$latestPeriod" in state.drawn),
                    date = winner?.drawnAt ?: 0L,
                )
            }
        }

        AirdropSection("👥 Peserta Airdrop", "Periode ${AirdropRules.periodLabel(period)}") {
            AirdropRules.CATEGORIES.forEach { category ->
                val entries = AirdropStore.entriesFor(state, category.id, period)
                Text(
                    "${category.name} • ${entries.size} peserta",
                    color = Ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (entries.isEmpty()) {
                    Text("Belum ada peserta.", color = AirdropMuted, fontSize = 10.5.sp)
                } else {
                    val winner = AirdropStore.winnerFor(state, category.id, period)
                    entries.forEach { entry ->
                        ParticipantRow(entry, winner?.uid == entry.uid)
                    }
                }
            }
        }

        AirdropSection("📜 Riwayat Pemenang", "Hasil undian minggu sebelumnya") {
            TextButton(
                onClick = { showHistory = !showHistory },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            ) {
                Text(
                    if (showHistory) "Sembunyikan riwayat" else "Lihat riwayat pemenang",
                    color = Brand,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (showHistory) {
                val groups = state.winners.sortedByDescending { it.period }.groupBy { it.period }
                if (groups.isEmpty()) {
                    Text("Belum ada riwayat pemenang.", color = AirdropMuted, fontSize = 10.5.sp)
                } else {
                    groups.forEach { (groupPeriod, winners) ->
                        Text(
                            AirdropRules.periodLabel(groupPeriod),
                            color = Brand,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        winners.forEach winnerLoop@ { winner ->
                            val category = AirdropRules.category(winner.categoryId) ?: return@winnerLoop
                            Text(
                                "${category.name}: ${winner.name.ifBlank { winner.email }} • ${Rewards.formatPoints(winner.prize)} poin",
                                color = Ink,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    dialog?.let { current ->
        when (current) {
            is AirdropDialog.Joined -> PointaskDialog(
                title = "Pendaftaran Berhasil",
                confirmText = "Mantap",
                cancelText = null,
                onConfirm = { dialog = null },
                onDismiss = { dialog = null },
            ) {
                Text(
                    "Anda terdaftar di ${current.category.name}. Biaya ${Rewards.formatPoints(current.category.cost)} poin sudah dipotong. Hadiah ${Rewards.formatPoints(current.category.prize)} poin menanti!",
                    color = Color.White,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
            is AirdropDialog.Insufficient -> PointaskDialog(
                title = "Saldo Tidak Cukup",
                confirmText = "Mengerti",
                cancelText = null,
                onConfirm = { dialog = null },
                onDismiss = { dialog = null },
            ) {
                Text(
                    "Saldo Anda ${Rewards.formatPoints(current.points)} poin. ${current.category.name} membutuhkan ${Rewards.formatPoints(current.category.cost)} poin. Kumpulkan poin dari bonus dan tugas terlebih dahulu.",
                    color = Color.White,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
            is AirdropDialog.Already -> PointaskDialog(
                title = "Sudah Terdaftar",
                confirmText = "Mengerti",
                cancelText = null,
                onConfirm = { dialog = null },
                onDismiss = { dialog = null },
            ) {
                Text(
                    "Anda sudah terdaftar di ${current.category.name} untuk periode ini. Setiap kategori hanya bisa diikuti satu kali per periode undian.",
                    color = Color.White,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
            is AirdropDialog.Notice -> PointaskDialog(
                title = current.title,
                confirmText = "Mengerti",
                cancelText = null,
                onConfirm = { dialog = null },
                onDismiss = { dialog = null },
            ) {
                Text(current.body, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun AirdropHero(period: String, now: java.time.ZonedDateTime, points: Long) {
    Column(
        Modifier.fillMaxWidth().clip(AirdropCardShape)
            .background(Brush.linearGradient(listOf(Color(0xFF2A1178), Color(0xFF4A22D9), Color(0xFF8B35F0))))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("WEEKLY AIRDROP", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                Text("Bonus Events", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }
            Art(R.drawable.art_trophy, 58.dp)
        }
        Text(
            "Periode ${AirdropRules.periodLabel(period)}",
            color = Color.White.copy(alpha = .9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.weight(1f).clip(AirdropPillShape).background(Color.White.copy(alpha = .12f)).padding(9.dp),
            ) {
                Text("Undian berikutnya", color = Color.White.copy(alpha = .72f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(AirdropRules.countdown(now), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(
                Modifier.weight(1f).clip(AirdropPillShape).background(Color.White.copy(alpha = .12f)).padding(9.dp),
            ) {
                Text("Saldo poin", color = Color.White.copy(alpha = .72f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(Rewards.formatPoints(points), color = Gold, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun LocalModeNotice() {
    Row(
        Modifier.fillMaxWidth().clip(AirdropPillShape)
            .background(Color(0xFFFFF7E3)).border(1.dp, Color(0x33FFB300), AirdropPillShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text("ℹ️", fontSize = 14.sp)
        Text(
            "Mode lokal: peserta dan pemenang disimpan di perangkat ini. Undian hanya mencakup peserta yang terdaftar di perangkat ini, bukan undian global.",
            modifier = Modifier.padding(start = 7.dp),
            color = Color(0xFF7A4A00),
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AirdropCategoryCard(
    category: AirdropCategory,
    index: Int,
    participants: Int,
    joined: Boolean,
    busy: Boolean,
    modifier: Modifier = Modifier,
    onJoin: () -> Unit,
) {
    val colors = when (index % 3) {
        0 -> listOf(Color(0xFFF1EDFF), Color(0xFFD8CDFF))
        1 -> listOf(Color(0xFFFFF8E4), Color(0xFFFFE3A5))
        else -> listOf(Color(0xFFE8FAF4), Color(0xFFC5F1E3))
    }
    val accent = when (index % 3) {
        0 -> Brand
        1 -> Color(0xFFB36A00)
        else -> Color(0xFF087F5B)
    }
    Column(
        modifier.clip(AirdropCardShape)
            .background(Brush.horizontalGradient(colors))
            .border(1.dp, accent.copy(alpha = .18f), AirdropCardShape)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Art(R.drawable.art_trophy, 30.dp)
        Text(
            category.name,
            color = Ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "Hadiah ${Rewards.formatPoints(category.prize)}",
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "Biaya ${Rewards.formatPoints(category.cost)}",
            color = Ink,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "$participants peserta",
            color = AirdropMuted,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Box(
            Modifier.fillMaxWidth().clip(AirdropPillShape)
                .background(
                    when {
                        joined -> Brush.horizontalGradient(listOf(Color(0xFF2E7D32), Color(0xFF43A047)))
                        busy -> Brush.horizontalGradient(listOf(Color(0xFF8E8E8E), Color(0xFF616161)))
                        else -> Brush.horizontalGradient(listOf(Color(0xFF4A22D9), Color(0xFF8B35F0)))
                    }
                )
                .clickable(enabled = !joined && !busy, onClick = onJoin)
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                when {
                    busy -> "PROSES"
                    joined -> "TERDAFTAR"
                    else -> "JOIN NOW"
                },
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AirdropSection(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(AirdropCardShape).background(Color.White)
            .border(1.dp, Color(0x14000000), AirdropCardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = AirdropMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun WinnerRow(category: AirdropCategory, winner: AirdropWinner?, drawn: Boolean, date: Long) {
    Row(
        Modifier.fillMaxWidth().clip(AirdropPillShape).background(Color(0xFFF7F7FC)).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFFFE9A8)),
            contentAlignment = Alignment.Center,
        ) {
            Text("🏆", fontSize = 16.sp)
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(category.name, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                when {
                    winner != null -> winner.name.ifBlank { winner.email }.ifBlank { "Pengguna" }
                    drawn -> "Tidak Ada Pemenang"
                    else -> "Menunggu undian"
                },
                color = if (winner != null) Color(0xFF087F5B) else AirdropMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (winner != null) {
                Text(
                    AirdropRules.formatDateTime(winner.drawnAt),
                    color = AirdropMuted,
                    fontSize = 9.sp,
                )
            } else if (date > 0L) {
                Text(AirdropRules.formatDateTime(date), color = AirdropMuted, fontSize = 9.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("${Rewards.formatPoints(category.prize)} poin", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            Text("Airdrop", color = AirdropMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun ParticipantRow(entry: AirdropEntry, winner: Boolean) {
    val name = entry.name.ifBlank { entry.email }.ifBlank { "Pengguna" }
    Row(
        Modifier.fillMaxWidth().clip(AirdropPillShape).background(Color(0xFFFAFAFF)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Brand, Violet))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.firstOrNull()?.uppercase() ?: "P",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(name, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                AirdropRules.formatDateTime(entry.joinedAt),
                color = AirdropMuted,
                fontSize = 9.sp,
            )
        }
        Text(
            if (winner) "Pemenang" else "Terdaftar",
            color = if (winner) Color(0xFF087F5B) else Brand,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
