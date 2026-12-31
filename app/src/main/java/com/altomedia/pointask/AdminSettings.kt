package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminSettingsScreen(bundle: AdminBundle, go: (AdminSection) -> Unit = {}) {
    var config by remember(bundle.config) { mutableStateOf(bundle.config) }
    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var adminUid by remember { mutableStateOf("") }
    LaunchedEffect(bundle.config.vipMultiplier) {
        val parsed = bundle.config.vipMultiplier.toDoubleOrNull()?.coerceIn(1.0, 10.0) ?: 1.0
        if (config.vipMultiplierValue != parsed) config = config.copy(vipMultiplierValue = parsed)
    }
    var admins by remember { mutableStateOf<List<Pair<String, Boolean>>>(emptyList()) }
    var notifTitle by remember { mutableStateOf("") }
    var notifBody by remember { mutableStateOf("") }
    var notifUrl by remember { mutableStateOf("") }
    var sendingNotif by remember { mutableStateOf(false) }
    var notifMessage by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("admins")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                admins = snapshot.children.map { it.key.orEmpty() to (it.value == true) }
            }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Pengaturan Admin", "Konfigurasi sistem poin, bonus, keamanan, dan akses", R.drawable.admin_ic_settings) }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.admin_ic_category, "Modul Admin")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminChip("Kelola Bonus", false) { go(AdminSection.BONUSES) }
                    AdminChip("Penukaran", false) { go(AdminSection.REDEMPTIONS) }
                    AdminChip("Referral", false) { go(AdminSection.REFERRALS) }
                    AdminChip("Laporan", false) { go(AdminSection.REPORTS) }
                }
            }
        }
        if (message.isNotBlank()) item {
            AdminGlassCard { Text(message, color = if (message.startsWith("Gagal")) AdminRed else AdminGreen, fontSize = 10.sp) }
        }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.prof_bell, "Kirim Notifikasi ke Pengguna")
                Text(
                    "Pesan akan muncul di notifikasi dalam aplikasi seluruh pengguna. Isi URL jika ingin menampilkan tombol aksi.",
                    color = Ink.copy(alpha = .76f), fontSize = 8.5.sp,
                )
                AdminField("Judul (opsional)", notifTitle, { notifTitle = it.take(120) })
                AdminField("Isi pesan (wajib)", notifBody, { notifBody = it.take(1000) }, singleLine = false)
                AdminField("URL / link (opsional)", notifUrl, { notifUrl = it.take(2048) })
                if (notifMessage.isNotBlank()) {
                    Text(notifMessage, color = if (notifMessage.startsWith("Gagal")) AdminRed else AdminGreen, fontSize = 9.sp)
                }
                AdminPrimaryButton(if (sendingNotif) "Mengirim..." else "KIRIM", enabled = !sendingNotif && notifBody.isNotBlank()) {
                    sendingNotif = true
                    AdminStore.sendNotification(notifTitle, notifBody, notifUrl) { result ->
                        sendingNotif = false
                        notifMessage = when (result) {
                            is AdminResult.Success -> result.message
                            is AdminResult.Error -> "Gagal: ${result.message}"
                        }
                        if (result is AdminResult.Success) {
                            notifTitle = ""
                            notifBody = ""
                            notifUrl = ""
                        }
                    }
                }
            }
        }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.nav_profil, "Profil Administrator")
                Text("Email: ${com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email.orEmpty()}", color = AdminBlue, fontSize = 9.sp)
                Text("UID: ${com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()}", color = Ink.copy(alpha = .74f), fontSize = 8.5.sp)
                Text("Role: Super Admin · akses penuh ke seluruh modul", color = AdminGold, fontSize = 8.5.sp)
            }
        }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.art_coins, "Pengaturan Sistem Poin")
                AdminField("Nilai 1 USD dalam poin", config.pointValue.toString(), { config = config.copy(pointValue = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Minimum penukaran poin", config.minRedeem.toString(), { config = config.copy(minRedeem = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Bonus check-in harian", config.checkinBonus.toString(), { config = config.copy(checkinBonus = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Bonus referral", config.referralBonus.toString(), { config = config.copy(referralBonus = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Maksimal referral", config.maxReferral.toString(), { config = config.copy(maxReferral = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Multiplier VIP", config.vipMultiplier, {
                    config = config.copy(
                        vipMultiplier = it,
                        vipMultiplierValue = it.toDoubleOrNull()?.coerceIn(1.0, 10.0) ?: 1.0,
                    )
                })
                AdminField("Pengumuman aplikasi", config.announcement, { config = config.copy(announcement = it) }, singleLine = false)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mode maintenance", Modifier.weight(1f), color = Ink.copy(alpha = .78f), fontSize = 9.sp)
                    AdminChip(if (config.maintenance) "Aktif" else "Nonaktif", config.maintenance) { config = config.copy(maintenance = !config.maintenance) }
                }
                Text("Notifikasi admin", color = Ink.copy(alpha = .78f), fontSize = 9.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminChip("Pengguna baru", config.notifyNewUser) { config = config.copy(notifyNewUser = !config.notifyNewUser) }
                    AdminChip("Penukaran", config.notifyRedemption) { config = config.copy(notifyRedemption = !config.notifyRedemption) }
                    AdminChip("Task", config.notifyTask) { config = config.copy(notifyTask = !config.notifyTask) }
                    AdminChip("Mencurigakan", config.notifySuspicious) { config = config.copy(notifySuspicious = !config.notifySuspicious) }
                    AdminChip("Sistem", config.notifySystem) { config = config.copy(notifySystem = !config.notifySystem) }
                }
                AdminPrimaryButton(if (saving) "Menyimpan..." else "Simpan Pengaturan", enabled = !saving) {
                    saving = true
                    AdminStore.saveConfig(config) { result ->
                        saving = false
                        message = when (result) {
                            is AdminResult.Success -> result.message
                            is AdminResult.Error -> "Gagal: ${result.message}"
                        }
                    }
                }
            }
        }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.admin_ic_lock, "Hak Akses Administrator")
                Text("Admin utama: $ADMIN_EMAIL", color = AdminBlue, fontSize = 9.sp)
                AdminField("UID admin baru", adminUid, { adminUid = it })
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminPrimaryButton("Berikan Akses") {
                        if (adminUid.isBlank()) message = "Gagal: UID admin kosong."
                        else AdminStore.setAdmin(adminUid.trim(), true) { result ->
                            message = if (result is AdminResult.Success) result.message else "Gagal: ${(result as AdminResult.Error).message}"
                            adminUid = ""
                        }
                    }
                    AdminOutlineButton("Cabut Akses") {
                        if (adminUid.isBlank()) message = "Gagal: UID admin kosong."
                        else AdminStore.setAdmin(adminUid.trim(), false) { result ->
                            message = if (result is AdminResult.Success) result.message else "Gagal: ${(result as AdminResult.Error).message}"
                        }
                    }
                }
                admins.forEach { (uid, enabled) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(uid, Modifier.weight(1f), color = Ink.copy(alpha = .78f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (enabled) "Admin" else "Dicabut", color = if (enabled) AdminGreen else AdminRed, fontSize = 8.sp)
                    }
                }
            }
        }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.prof_lock, "Keamanan & Database")
                Text("Akses panel divalidasi oleh Firebase Rules (email admin terverifikasi). Semua tindakan sensitif memakai konfirmasi dan dicatat di log admin.", color = Ink.copy(alpha = .78f), fontSize = 9.sp)
                Text("Realtime Database: PoinTask · Firebase project: pointask", color = AdminBlue, fontSize = 8.5.sp)
            }
        }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.admin_ic_clock, "Log Aktivitas Administrator")
                if (bundle.logs.isEmpty()) Text("Belum ada log.", color = Ink.copy(alpha = .76f), fontSize = 9.sp)
                bundle.logs.take(25).forEach { log ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text("${log.action} · ${adminDate(log.at)}", color = Ink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("${log.detail} ${if (log.target.isNotBlank()) "(${log.target})" else ""}", color = Ink.copy(alpha = .76f), fontSize = 8.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        item {
            AdminGlassCard {
                Text("Tentang Aplikasi", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text("PoinTask · Complete Tasks. Earn Points.", color = AdminGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Versi ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", color = Ink.copy(alpha = .74f), fontSize = 9.sp)
                Text("Panel Admin terintegrasi dengan seluruh fitur pengguna, task, bonus, referral, penukaran, dan transaksi poin.", color = Ink.copy(alpha = .76f), fontSize = 8.5.sp)
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
fun AdminBonusesScreen(bundle: AdminBundle) {
    var config by remember(bundle.config) { mutableStateOf(bundle.config) }
    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var startText by remember { mutableStateOf(if (config.bonusStartAt > 0) adminDate(config.bonusStartAt) else "") }
    var endText by remember { mutableStateOf(if (config.bonusEndAt > 0) adminDate(config.bonusEndAt) else "") }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Pengelolaan Bonus", "Atur nominal, jadwal, batas, dan status bonus", R.drawable.nav_bonus) }
        item {
            AdminStatGrid(
                listOf(
                    Triple("Bonus Dibagikan", Rewards.formatPoints(bundle.totals.bonus), AdminGold),
                    Triple("Bonus Referral", bundle.referrals.count { it.status == "success" }.toString(), AdminCyan),
                    Triple("Bonus Check-in", bundle.users.sumOf { it.checkins }.toString(), AdminGreen),
                    Triple("Bonus Event", Rewards.formatPoints(config.eventBonus), AdminPurple),
                ),
            )
        }
        item {
            AdminGlassCard {
                AdminField("Bonus check-in harian", config.checkinBonus.toString(), { config = config.copy(checkinBonus = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Bonus referral", config.referralBonus.toString(), { config = config.copy(referralBonus = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Bonus event", config.eventBonus.toString(), { config = config.copy(eventBonus = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Bonus VIP", config.vipBonus.toString(), { config = config.copy(vipBonus = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Bonus promosi", config.promoBonus.toString(), { config = config.copy(promoBonus = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Batas klaim referral", config.maxReferral.toString(), { config = config.copy(maxReferral = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminChip("Check-in", config.checkinActive) { config = config.copy(checkinActive = !config.checkinActive) }
                    AdminChip("Referral", config.referralActive) { config = config.copy(referralActive = !config.referralActive) }
                    AdminChip("Event", config.eventActive) { config = config.copy(eventActive = !config.eventActive) }
                    AdminChip("VIP", config.vipActive) { config = config.copy(vipActive = !config.vipActive) }
                    AdminChip("Promosi", config.promoActive) { config = config.copy(promoActive = !config.promoActive) }
                }
                AdminField("Bonus mulai (dd MMM HH:mm)", startText, { startText = it })
                AdminField("Bonus berakhir (dd MMM HH:mm)", endText, { endText = it })
                AdminField("Batas klaim bonus", config.bonusLimit.toString(), { config = config.copy(bonusLimit = it.filter(Char::isDigit).toLongOrNull() ?: 0) })
                AdminField("Syarat bonus", config.bonusTerms, { config = config.copy(bonusTerms = it) }, singleLine = false)
                AdminPrimaryButton(if (saving) "Menyimpan..." else "Simpan Bonus", enabled = !saving) {
                    config = config.copy(bonusStartAt = parseBonusDate(startText), bonusEndAt = parseBonusDate(endText))
                    saving = true
                    AdminStore.saveConfig(config) { result ->
                        saving = false
                        message = if (result is AdminResult.Success) result.message else "Gagal: ${(result as AdminResult.Error).message}"
                    }
                }
                if (message.isNotBlank()) Text(message, color = if (message.startsWith("Gagal")) AdminRed else AdminGreen, fontSize = 9.sp)
            }
        }
        item {
            AdminGlassCard {
                AdminSettingsHeading(R.drawable.admin_ic_clock, "Riwayat Distribusi Bonus")
                val bonusLogs = bundle.logs.filter { it.action.contains("Bonus", true) || it.detail.contains("bonus", true) }
                if (bonusLogs.isEmpty()) Text("Belum ada distribusi bonus tercatat.", color = Ink.copy(alpha = .76f), fontSize = 9.sp)
                bonusLogs.take(20).forEach { log ->
                    Text("${log.action} · ${log.detail} · ${adminDate(log.at)}", color = Ink.copy(alpha = .76f), fontSize = 8.5.sp)
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun AdminSettingsHeading(icon: Int, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Image(painterResource(icon), null, Modifier.size(24.dp))
        Text(title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}

private fun parseBonusDate(value: String): Long = runCatching {
    SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).apply { isLenient = true }.parse(value)?.time ?: 0L
}.getOrDefault(0L)
@Composable
fun AdminRedemptionsScreen(bundle: AdminBundle) {
    var confirm by remember { mutableStateOf<Pair<AdminRedemption, String>?>(null) }
    var message by remember { mutableStateOf("") }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Pengelolaan Penukaran Poin", "Tinjau dan proses permintaan penukaran pengguna", R.drawable.admin_ic_download) }
        item {
            AdminStatGrid(
                listOf(
                    Triple("Total Permintaan", bundle.redemptions.size.toString(), AdminBlue),
                    Triple("Menunggu", bundle.redemptions.count { it.status == "pending" }.toString(), AdminGold),
                    Triple("Diproses", bundle.redemptions.count { it.status == "processing" }.toString(), AdminPurple),
                    Triple("Selesai", bundle.redemptions.count { it.status == "done" }.toString(), AdminGreen),
                ),
            )
        }
        if (message.isNotBlank()) item { AdminGlassCard { Text(message, color = AdminGreen, fontSize = 9.sp) } }
        if (bundle.redemptions.isEmpty()) item { AdminEmpty("Belum ada permintaan penukaran poin.") }
        items(bundle.redemptions) { redemption ->
            val clipboard = LocalClipboardManager.current
            val user = bundle.users.firstOrNull { it.uid == redemption.uid }
            val account = PayoutAccount(
                method = redemption.payoutMethod.ifBlank { user?.payoutMethod.orEmpty() },
                bank = redemption.payoutBank.ifBlank { user?.payoutBank.orEmpty() },
                number = redemption.payoutNumber.ifBlank { user?.payoutNumber.orEmpty() },
                name = redemption.payoutName.ifBlank { user?.payoutName.orEmpty() },
            )
            AdminGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(redemption.name.ifBlank { redemption.uid }, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${Rewards.formatPoints(redemption.points)} poin · ${redemption.method.ifBlank { "penukaran" }}", color = AdminBlue, fontSize = 9.sp)
                        Text("${redemption.destination} · ${adminDate(redemption.at)}", color = Ink.copy(alpha = .76f), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(redemption.status.uppercase(), color = if (redemption.status == "done") AdminGreen else AdminGold, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
                if (account.isConfigured) {
                    Text("REKENING TUJUAN", color = AdminBlue, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                    Text(account.label, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "No. Rekening: ${account.displayNumber()}",
                            color = Ink, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        AdminChip("SALIN", false) { clipboard.setText(AnnotatedString(account.number)) }
                    }
                    Text("Atas nama: ${account.name}", color = Ink.copy(alpha = .82f), fontSize = 9.sp)
                } else {
                    Text("Data rekening: ${redemption.destination.ifBlank { "belum tersedia" }}", color = AdminRed, fontSize = 9.sp)
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AdminChip("Setujui", false) { confirm = redemption to "approved" }
                    AdminChip("Tolak", false) { confirm = redemption to "rejected" }
                    AdminChip("Proses", false) { confirm = redemption to "processing" }
                    AdminChip("Selesai", false) { confirm = redemption to "done" }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    confirm?.let { (redemption, status) ->
        AdminConfirmDialog(
            title = "Ubah status penukaran?",
            message = "Status ${redemption.id} akan menjadi $status. Jika disetujui, poin pengguna akan dipotong sesuai nominal dan dicatat dalam transaksi.",
            danger = status == "rejected",
            onConfirm = {
                AdminStore.updateRedemption(redemption, status) { result ->
                    message = if (result is AdminResult.Success) result.message else "Gagal: ${(result as AdminResult.Error).message}"
                }
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
fun AdminReferralsScreen(bundle: AdminBundle) {
    var message by remember { mutableStateOf("") }
    val suspicious = bundle.referrals.filter {
        it.status != "success" || it.bonus <= 0 || it.ownerUid == it.inviteeUid ||
            bundle.referrals.count { entry -> entry.ownerUid == it.ownerUid }.toLong() > bundle.config.maxReferral
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Pengelolaan Referral", "Pantau pengundang, undangan, bonus, dan anomali", R.drawable.bonus_friends) }
        item {
            AdminStatGrid(
                listOf(
                    Triple("Total Referral", bundle.referrals.size.toString(), AdminBlue),
                    Triple("Berhasil", bundle.referrals.count { it.status == "success" }.toString(), AdminGreen),
                    Triple("Bonus Referral", Rewards.formatPoints(bundle.referrals.sumOf { it.bonus }), AdminGold),
                    Triple("Mencurigakan", suspicious.size.toString(), AdminRed),
                ),
            )
        }
        if (message.isNotBlank()) item { AdminGlassCard { Text(message, color = AdminBlue, fontSize = 9.sp) } }
        if (bundle.referrals.isEmpty()) item { AdminEmpty("Belum ada aktivitas referral.") }
        items(bundle.referrals) { referral ->
            AdminGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(referral.inviteeName.ifBlank { referral.inviteeUid }, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Diundang oleh ${referral.ownerName}", color = Ink.copy(alpha = .78f), fontSize = 8.5.sp)
                        Text("${referral.email} · ${adminDate(referral.joinedAt)}", color = Ink.copy(alpha = .78f), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (referral.bonus > 0) "+${Rewards.formatPoints(referral.bonus)}" else "Pending", color = if (referral.bonus > 0) AdminGreen else AdminGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(referral.status.ifBlank { "pending" }, color = Ink.copy(alpha = .76f), fontSize = 7.5.sp)
                    }
                }
                AdminChip("Tandai Ditinjau", false) {
                    AdminStore.log("Review referral", "Referral ${referral.inviteeUid} ditinjau", referral.ownerUid)
                    message = "Referral ditandai sudah ditinjau."
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}
