package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

@Composable
fun AdminUsersScreen(users: List<AdminUser>) {
    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("semua") }
    var vip by remember { mutableStateOf("semua") }
    var balance by remember { mutableStateOf("semua") }
    var sort by remember { mutableStateOf("poin") }
    var limit by remember { mutableIntStateOf(20) }
    var selectedUid by remember { mutableStateOf<String?>(null) }
    var pointUser by remember { mutableStateOf<AdminUser?>(null) }
    var editUser by remember { mutableStateOf<AdminUser?>(null) }
    var confirm by remember { mutableStateOf<Pair<AdminUser, String>?>(null) }
    var deleteUser by remember { mutableStateOf<AdminUser?>(null) }
    var message by remember { mutableStateOf("") }

    val filtered = users.filter { user ->
        val matchesQuery = query.isBlank() ||
            user.name.contains(query, true) ||
            user.email.contains(query, true) ||
            user.uid.contains(query, true)
        val matchesStatus = when (status) {
            "semua" -> true
            "active" -> user.status == "active"
            "inactive" -> user.status == "inactive"
            "blocked" -> user.status == "blocked"
            "deleted" -> user.status == "deleted"
            else -> true
        }
        val matchesVip = vip == "semua" || user.vip == vip
        val matchesBalance = when (balance) {
            "low" -> user.points < 10000
            "mid" -> user.points in 10000..50000
            "high" -> user.points > 50000
            else -> true
        }
        matchesQuery && matchesStatus && matchesVip && matchesBalance
    }.let {
        when (sort) {
            "nama" -> it.sortedBy { user -> user.name.lowercase() }
            "terbaru" -> it.sortedByDescending { user -> user.createdAt }
            "saldo" -> it.sortedByDescending { user -> user.points }
            else -> it.sortedByDescending { user -> user.points }
        }
    }
    val shown = filtered.take(limit)
    val selected = users.firstOrNull { it.uid == selectedUid }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Kelola Pengguna", "Cari, filter, dan kelola seluruh akun PoinTask") }
        item {
            AdminGlassCard {
                AdminField("Cari nama, email, atau ID pengguna", query, { query = it; limit = 20 })
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("semua" to "Semua", "active" to "Aktif", "inactive" to "Nonaktif", "blocked" to "Blokir", "deleted" to "Terhapus").forEach { (key, label) ->
                        AdminChip(label, status == key) { status = key; limit = 20 }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("semua", "vip0", "vip1", "vip2", "vip3", "vip4", "vip5").forEach { key ->
                        AdminChip(if (key == "semua") "Semua Level" else key.uppercase(), vip == key) { vip = key; limit = 20 }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("semua" to "Semua Saldo", "low" to "< 10rb", "mid" to "10rb–50rb", "high" to "> 50rb").forEach { (key, label) ->
                        AdminChip(label, balance == key) { balance = key; limit = 20 }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("poin" to "Poin", "saldo" to "Saldo", "nama" to "Nama", "terbaru" to "Terbaru").forEach { (key, label) ->
                        AdminChip("Urut: $label", sort == key) { sort = key }
                    }
                }
            }
        }
        if (message.isNotBlank()) item {
            AdminGlassCard { Text(message, color = if (message.startsWith("Gagal")) AdminRed else AdminGreen, fontSize = 10.sp) }
        }
        item {
            AdminGlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${filtered.size} pengguna", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("Menampilkan ${shown.size}", color = AdminCyan, fontSize = 9.sp)
                }
            }
        }
        if (shown.isEmpty()) item { AdminEmpty("Tidak ada pengguna yang cocok dengan filter.") }
        items(shown) { user ->
            Column {
                AdminUserRow(user) { selectedUid = user.uid }
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AdminChip("Detail", false) { selectedUid = user.uid }
                    AdminChip("Poin", false) { pointUser = user }
                    AdminChip(if (user.active) "Nonaktifkan" else "Aktifkan", false) {
                        confirm = user to if (user.active) "inactive" else "active"
                    }
                }
            }
        }
        if (filtered.size > shown.size) item {
            AdminPrimaryButton("Muat ${minOf(20, filtered.size - shown.size)} pengguna lagi") { limit += 20 }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    selected?.let { user ->
        AdminUserDetailDialog(
            user = user,
            onClose = { selectedUid = null },
            onEdit = { editUser = user },
            onPoints = { pointUser = user },
            onStatus = { target -> confirm = user to target },
            onDelete = { deleteUser = user },
        )
    }
    pointUser?.let { user ->
        AdminPointDialog(user, onClose = { pointUser = null }) { message = it }
    }
    editUser?.let { user ->
        AdminEditUserDialog(user, onClose = { editUser = null }) { message = it }
    }
    confirm?.let { (user, target) ->
        val label = when (target) {
            "active" -> "Aktifkan akun ${user.name}?"
            "inactive" -> "Nonaktifkan akun ${user.name}?"
            "blocked" -> "Blokir akun ${user.name}?"
            else -> "Ubah status akun?"
        }
        AdminConfirmDialog(
            title = label,
            message = "Tindakan ini akan langsung berlaku pada aplikasi pengguna dan dicatat di log admin.",
            danger = target == "blocked" || target == "inactive",
            onConfirm = {
                AdminStore.setStatus(user.uid, target) { result ->
                    message = when (result) {
                        is AdminResult.Success -> result.message
                        is AdminResult.Error -> "Gagal: ${result.message}"
                    }
                }
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
    deleteUser?.let { user ->
        AdminConfirmDialog(
            title = "Hapus akun ${user.name}?",
            message = "Akun akan ditandai terhapus dan tidak tampil sebagai pengguna aktif. Tindakan ini memerlukan konfirmasi.",
            confirmText = "Hapus",
            danger = true,
            onConfirm = {
                AdminStore.deleteUser(user.uid) { result ->
                    message = when (result) {
                        is AdminResult.Success -> result.message
                        is AdminResult.Error -> "Gagal: ${result.message}"
                    }
                }
                deleteUser = null
                selectedUid = null
            },
            onDismiss = { deleteUser = null },
        )
    }
}

@Composable
private fun AdminUserDetailDialog(
    user: AdminUser,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onPoints: () -> Unit,
    onStatus: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var feedback by remember { mutableStateOf("") }
    var cancelTx by remember { mutableStateOf<AdminTransaction?>(null) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF123C82), Color(0xFF081B3E))))
                    .border(1.dp, AdminCyan.copy(alpha = .4f), RoundedCornerShape(22.dp))
                    .padding(14.dp).heightIn(max = 640.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AdminAvatar(user, 52)
                    Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                        Text(user.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(user.email, color = Color.White.copy(alpha = .65f), fontSize = 9.sp)
                        Text("ID ${user.uid}", color = AdminCyan, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    AdminChip("Tutup", false, onClose)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    InfoPill("Status", if (user.active) "Aktif" else user.status, Modifier.weight(1f))
                    InfoPill("Level", user.vip.uppercase(), Modifier.weight(1f))
                    InfoPill("Poin", Rewards.formatPoints(user.points), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    InfoPill("Task", user.tasksDone.toString(), Modifier.weight(1f))
                    InfoPill("Referral", user.referrals.toString(), Modifier.weight(1f))
                    InfoPill("Check-in", user.checkins.toString(), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminChip("Edit Profil", false, onEdit)
                    AdminChip("Kelola Poin", false, onPoints)
                    AdminChip("Aktifkan", user.status == "active") { onStatus("active") }
                    AdminChip("Nonaktifkan", user.status == "inactive") { onStatus("inactive") }
                    AdminChip("Blokir", user.status == "blocked") { onStatus("blocked") }
                    AdminChip("Hapus", false, onDelete)
                }
                if (feedback.isNotBlank()) Text(feedback, color = if (feedback.startsWith("Gagal")) AdminRed else AdminGreen, fontSize = 9.sp)
                Text("Riwayat Transaksi", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminTransactionHistory(user.uid) { cancelTx = it }
                Text("Daftar Terdaftar: ${adminDate(user.createdAt)} · Login terakhir: ${adminDate(user.lastLoginAt)}", color = Color.White.copy(alpha = .55f), fontSize = 8.5.sp)
            }
        }
    }
    cancelTx?.let { tx ->
        AdminConfirmDialog(
            title = "Batalkan transaksi?",
            message = "Transaksi ${tx.type} senilai ${Rewards.formatPoints(tx.points)} poin akan dibalik dan dicatat sebagai transaksi koreksi admin.",
            confirmText = "Batalkan",
            danger = true,
            onConfirm = {
                AdminStore.reverseTransaction(user.uid, tx, "Koreksi dari detail pengguna") { result ->
                    feedback = when (result) {
                        is AdminResult.Success -> result.message
                        is AdminResult.Error -> "Gagal: ${result.message}"
                    }
                }
                cancelTx = null
            },
            onDismiss = { cancelTx = null },
        )
    }
}

@Composable
private fun InfoPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(11.dp)).background(AdminGlass)
            .border(1.dp, Color.White.copy(alpha = .09f), RoundedCornerShape(11.dp)).padding(6.dp),
    ) {
        Text(label, color = Color.White.copy(alpha = .55f), fontSize = 7.5.sp)
        Text(value, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AdminTransactionHistory(uid: String, onReverse: (AdminTransaction) -> Unit) {
    var entries by remember(uid) { mutableStateOf<List<AdminTransaction>>(emptyList()) }
    DisposableEffect(uid) {
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/transactions")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                entries = snapshot.children.mapNotNull { child ->
                    val at = (child.child("at").value as? Number)?.toLong() ?: 0L
                    val type = child.child("type").getValue(String::class.java).orEmpty()
                    val points = (child.child("points").value as? Number)?.toLong() ?: 0L
                    val reason = child.child("reason").getValue(String::class.java).orEmpty()
                    if (at == 0L) null else AdminTransaction(
                        id = child.key.orEmpty(), uid = uid, type = type.ifBlank { "transaksi" },
                        points = points, reason = reason, at = at,
                    )
                }.sortedByDescending { it.at }
            }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    if (entries.isEmpty()) {
        Text("Belum ada transaksi.", color = Color.White.copy(alpha = .55f), fontSize = 9.sp)
    } else {
        Column(Modifier.fillMaxWidth()) {
            entries.take(40).forEach { tx ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${adminDate(tx.at)} · ${tx.type}", color = Color.White.copy(alpha = .72f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (tx.reason.isNotBlank()) Text(tx.reason, color = Color.White.copy(alpha = .45f), fontSize = 7.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        if (tx.points >= 0) "+${Rewards.formatPoints(tx.points)}" else Rewards.formatPoints(tx.points),
                        color = if (tx.points >= 0) AdminGreen else AdminRed,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (tx.points != 0L) AdminChip("Batalkan", false) { onReverse(tx) }
                }
            }
        }
    }
}

@Composable
private fun AdminPointDialog(user: AdminUser, onClose: () -> Unit, onDone: (String) -> Unit) {
    var mode by remember { mutableStateOf("tambah") }
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    AdminFormDialog(
        title = "Kelola Poin · ${user.name}",
        onClose = onClose,
        saving = saving,
        error = error,
        onSave = {
            val value = amount.filter(Char::isDigit).toLongOrNull() ?: 0L
            if (value <= 0) {
                error = "Masukkan nominal poin yang valid."
            } else {
                saving = true
                val delta = when (mode) {
                    "kurang" -> -value
                    "atur" -> value - user.points
                    else -> value
                }
                AdminStore.changePoints(user.uid, delta, reason.ifBlank { "Penyesuaian admin" }) { result ->
                    saving = false
                    when (result) {
                        is AdminResult.Success -> { onDone(result.message); onClose() }
                        is AdminResult.Error -> error = result.message
                    }
                }
            }
        },
    ) {
        Text("Saldo saat ini: ${Rewards.formatPoints(user.points)} poin", color = AdminCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("tambah" to "Tambah", "kurang" to "Kurangi", "atur" to "Atur Saldo", "bonus" to "Bonus").forEach { (key, label) ->
                AdminChip(label, mode == key) { mode = key }
            }
        }
        AdminField(if (mode == "atur") "Saldo target" else "Nominal poin", amount, { amount = it.filter(Char::isDigit) })
        AdminField("Alasan / catatan", reason, { reason = it }, singleLine = false)
        Text("Perubahan saldo dicatat lengkap: nominal, alasan, waktu, admin, saldo sebelum dan sesudah.", color = Color.White.copy(alpha = .55f), fontSize = 8.5.sp)
    }
}

@Composable
private fun AdminEditUserDialog(user: AdminUser, onClose: () -> Unit, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(user.name) }
    var email by remember { mutableStateOf(user.email) }
    var photo by remember { mutableStateOf(user.photo) }
    var vip by remember { mutableStateOf(user.vip) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    AdminFormDialog(
        title = "Edit Pengguna",
        onClose = onClose,
        saving = saving,
        error = error,
        onSave = {
            if (name.isBlank() || email.isBlank()) {
                error = "Nama dan email wajib diisi."
            } else {
                saving = true
                AdminStore.updateProfile(user.uid, name, email, photo) { result ->
                    when (result) {
                        is AdminResult.Success -> {
                            AdminStore.setVip(user.uid, vip) { }
                            saving = false
                            onDone(result.message)
                            onClose()
                        }
                        is AdminResult.Error -> { saving = false; error = result.message }
                    }
                }
            }
        },
    ) {
        AdminField("Nama", name, { name = it })
        AdminField("Email", email, { email = it })
        AdminField("URL foto profil", photo, { photo = it })
        Text("Level member", color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("vip0", "vip1", "vip2", "vip3", "vip4", "vip5").forEach { level ->
                AdminChip(level.uppercase(), vip == level) { vip = level }
            }
        }
        Text("ID pengguna: ${user.uid}", color = AdminCyan, fontSize = 8.5.sp)
    }
}
