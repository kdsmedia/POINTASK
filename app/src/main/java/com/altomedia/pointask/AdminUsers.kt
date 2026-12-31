package com.altomedia.pointask

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

@Composable
fun AdminUsersScreen(users: List<AdminUser>) {
    LaunchedEffect(Unit) { syncBotUsersToUserProfiles() }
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
    var filtersOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val filtered = users.filter { user ->
        val matchesQuery = query.isBlank() ||
            user.name.contains(query, true) ||
            user.email.contains(query, true) ||
            user.uid.contains(query, true)
        val matchesStatus = status == "semua" || user.status == status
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
            else -> it.sortedByDescending { user -> user.points }
        }
    }
    val shown = filtered.take(limit)
    val selected = users.firstOrNull { it.uid == selectedUid }

    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFFF3F4FD)).padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp),
    ) {
        item { AdminUsersHero() }
        item { AdminUsersStats(users) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                AdminSearchField(query, { query = it; limit = 20 }, Modifier.weight(1f))
                AdminFilterButton { filtersOpen = true }
            }
        }
        if (message.isNotBlank()) item {
            Text(
                message,
                color = if (message.startsWith("Gagal")) AdminRed else AdminGreen,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White)
                    .border(1.dp, AdminStroke, RoundedCornerShape(10.dp)).padding(8.dp),
            )
        }
        if (shown.isEmpty()) item { AdminEmpty("Tidak ada pengguna yang cocok dengan filter.") }
        items(shown) { user ->
            AdminUserCard(
                user = user,
                onEdit = { editUser = user },
                onDetail = { selectedUid = user.uid },
                onToggle = { confirm = user to if (user.active) "inactive" else "active" },
            )
        }
        if (filtered.size > shown.size) item {
            AdminPrimaryButton("Muat ${minOf(20, filtered.size - shown.size)} pengguna lagi") { limit += 20 }
        }
        item {
            AdminUsersSummary(
                total = filtered.size,
                onExport = {
                    exportAdminUsers(context, filtered)
                    message = "Data pengguna dibagikan."
                },
            )
        }
    }

    if (filtersOpen) AdminUserFilterDialog(
        status = status,
        vip = vip,
        balance = balance,
        sort = sort,
        onStatus = { status = it; limit = 20 },
        onVip = { vip = it; limit = 20 },
        onBalance = { balance = it; limit = 20 },
        onSort = { sort = it },
        onReset = {
            status = "semua"; vip = "semua"; balance = "semua"; sort = "poin"; limit = 20
        },
        onClose = { filtersOpen = false },
    )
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
private fun AdminUsersHero() {
    Box(
        Modifier.fillMaxWidth().height(64.dp)
            .shadow(7.dp, RoundedCornerShape(16.dp), spotColor = Color(0xFF00124D).copy(alpha = .45f))
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF071D86), Color(0xFF0B2CB8), Color(0xFF4B10B8), Color(0xFF8C28D6)),
                ),
            )
            .border(1.dp, Color(0xFF63C7FF).copy(alpha = .45f), RoundedCornerShape(16.dp)),
    ) {
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(18.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.Transparent))),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp)
                .background(Color(0xFF62D8FF).copy(alpha = .55f)),
        )
        Image(
            painterResource(R.drawable.bonus_friends), null,
            Modifier.align(Alignment.CenterStart).padding(start = 5.dp).size(53.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 65.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Kelola Pengguna", color = AdminOnDark, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text("Lihat, cari, dan kelola akun pengguna.", color = AdminOnDark.copy(alpha = .92f), fontSize = 8.5.sp)
        }
    }
}

@Composable
private fun AdminUsersStats(users: List<AdminUser>) {
    val stats = listOf(
        AdminSmallStat(users.size.toString(), "Total Pengguna", R.drawable.bonus_friends, Color(0xFF0A5BFF), Color(0xFF062DAA)),
        AdminSmallStat(users.count { it.active }.toString(), "Aktif", R.drawable.admin_ic_check, Color(0xFF15B94A), Color(0xFF087A35)),
        AdminSmallStat(users.count { !it.active && !it.deleted }.toString(), "Nonaktif", R.drawable.admin_ic_alert, Color(0xFFFFB21C), Color(0xFFE77800)),
        AdminSmallStat(users.count { it.vip != "vip0" }.toString(), "User VIP", R.drawable.art_crown, Color(0xFF8B1FFF), Color(0xFF5B10C9)),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        stats.forEach { stat -> AdminSmallStatCard(stat, Modifier.weight(1f)) }
    }
}

data class AdminSmallStat(val value: String, val label: String, val icon: Int, val start: Color, val end: Color)

@Composable
fun AdminSmallStatCard(stat: AdminSmallStat, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier.height(64.dp)
            .shadow(8.dp, shape, spotColor = stat.end.copy(alpha = .55f), ambientColor = stat.start.copy(alpha = .25f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(stat.end, Color(0xFF04113D))))
            .padding(bottom = 3.dp),
    ) {
        Column(
            Modifier.fillMaxSize().clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = .22f),
                            stat.start,
                            stat.end,
                        ),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = .68f), shape)
                .padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(painterResource(stat.icon), null, Modifier.size(20.dp))
            Text(stat.value, color = AdminOnDark, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(stat.label, color = AdminOnDark.copy(alpha = .95f), fontSize = 7.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(13.dp)
                .clip(RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .48f), Color.Transparent))),
        )
    }
}

@Composable
private fun AdminSearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(38.dp).clip(RoundedCornerShape(13.dp)).background(Color.White)
            .border(1.dp, AdminStroke.copy(alpha = .80f), RoundedCornerShape(13.dp)).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.admin_ic_search), null, Modifier.size(17.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Medium, fontFamily = LilitaOne),
            cursorBrush = SolidColor(AdminBlue),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isBlank()) Text("Cari nama, email atau ID pengguna...", color = PointaskMuted, fontSize = 10.sp)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun AdminFilterButton(onClick: () -> Unit) {
    Row(
        Modifier.height(38.dp).shadow(5.dp, RoundedCornerShape(13.dp), spotColor = AdminBlue.copy(alpha = .35f))
            .clip(RoundedCornerShape(13.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0B7BFF), Color(0xFF034FE8))))
            .border(1.dp, AdminOnDark.copy(alpha = .30f), RoundedCornerShape(13.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(painterResource(R.drawable.admin_ic_filter), null, Modifier.size(14.dp))
        Text("Filter", color = AdminOnDark, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun AdminUserFilterDialog(
    status: String,
    vip: String,
    balance: String,
    sort: String,
    onStatus: (String) -> Unit,
    onVip: (String) -> Unit,
    onBalance: (String) -> Unit,
    onSort: (String) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
) {
    PointaskDialog(
        title = "Filter Pengguna",
        confirmText = "Terapkan",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = "Reset",
        onCancel = { onReset(); onClose() },
    ) {
        Text("Status akun", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("semua" to "Semua", "active" to "Aktif", "inactive" to "Nonaktif", "blocked" to "Blokir", "deleted" to "Terhapus").forEach { (key, label) ->
                AdminChip(label, status == key) { onStatus(key) }
            }
        }
        Text("Level pengguna", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("semua", "vip0", "vip1", "vip2", "vip3", "vip4", "vip5").forEach { key ->
                AdminChip(if (key == "semua") "Semua" else key.uppercase(), vip == key) { onVip(key) }
            }
        }
        Text("Saldo poin", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("semua" to "Semua", "low" to "< 10rb", "mid" to "10rb–50rb", "high" to "> 50rb").forEach { (key, label) ->
                AdminChip(label, balance == key) { onBalance(key) }
            }
        }
        Text("Urutkan", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("poin" to "Poin", "nama" to "Nama", "terbaru" to "Terbaru").forEach { (key, label) ->
                AdminChip(label, sort == key) { onSort(key) }
            }
        }
    }
}

@Composable
private fun AdminUserCard(
    user: AdminUser,
    onEdit: () -> Unit,
    onDetail: () -> Unit,
    onToggle: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth()
            .shadow(9.dp, RoundedCornerShape(14.dp), spotColor = Color(0xFF6B5A9A).copy(alpha = .28f), ambientColor = Color(0xFF2B5BC7).copy(alpha = .12f))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFC9D2F5), Color(0xFF8B97D0))))
            .border(1.2.dp, AdminStroke, RoundedCornerShape(14.dp))
            .padding(bottom = 3.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFDFCFF), Color(0xFFF0F2FF))))
                .border(1.dp, Color.White.copy(alpha = .95f), RoundedCornerShape(14.dp))
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Box(
            Modifier.size(60.dp)
                .shadow(7.dp, CircleShape, spotColor = Color(0xFF1C45A8).copy(alpha = .35f))
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color.White, Color(0xFFD8DDF5))))
                .border(1.dp, Color.White, CircleShape)
                .padding(2.dp),
        ) {
            if (user.photo.isNotBlank()) {
                AsyncImage(
                    model = user.photo,
                    contentDescription = user.name,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
            } else {
                Box(
                    Modifier.fillMaxSize().clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF46A6FF), AdminBlue, AdminPurple))),
                    contentAlignment = Alignment.Center,
                ) { Text(user.name.take(1).uppercase(), color = AdminOnDark, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
            }
            if (user.vip != "vip0") Image(
                painterResource(R.drawable.art_crown), "VIP",
                Modifier.align(Alignment.TopEnd).size(17.dp),
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.name.ifBlank { "Pengguna" }, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                AdminUserStatusPill(user)
            }
            Text(user.email.ifBlank { "-" }, color = PointaskMuted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("ID: ${adminMemberId(user)}", color = PointaskMuted, fontSize = 7.5.sp, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.art_coins), null, Modifier.size(25.dp))
                Text(Rewards.formatPoints(user.points), color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text("Poin", color = PointaskMuted, fontSize = 7.5.sp)
            AdminVipPill(user)
        }
        Box(Modifier.padding(horizontal = 5.dp).width(1.dp).height(62.dp).background(Color(0xFFE8EAF5)))
        Column(Modifier.width(78.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AdminUserAction("Edit", R.drawable.admin_ic_edit, Color(0xFF0B7BFF), Color.White, onEdit)
            AdminUserAction("Detail", R.drawable.admin_ic_info, Color(0xFFB58BFF), Color(0xFF4B1BA8), onDetail)
            if (user.active) AdminUserAction("Nonaktifkan", R.drawable.admin_ic_cross, Color(0xFFFFD7DB), Color(0xFFD63737), onToggle)
            else AdminUserAction("Aktifkan", R.drawable.admin_ic_check, Color(0xFFBFF5D2), Color(0xFF0B9B4B), onToggle)
        }
        }
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(18.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .40f), Color.Transparent))),
        )
    }
}

@Composable
private fun AdminCopyIdButton(uid: String) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier.size(28.dp).clip(shape).background(Color.White)
            .border(1.dp, AdminStroke, shape)
            .clickable {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("ID pengguna", uid))
                Toast.makeText(context, "ID pengguna disalin", Toast.LENGTH_SHORT).show()
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.admin_ic_copy), "Salin ID pengguna", Modifier.size(18.dp))
    }
}

@Composable
private fun AdminUserStatusPill(user: AdminUser) {
    val active = user.active
    Box(
        Modifier.clip(RoundedCornerShape(8.dp))
            .background(if (active) Color(0xFFDDFBE8) else Color(0xFFFFE1E1))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Image(
                painterResource(if (active) R.drawable.admin_ic_check else R.drawable.admin_ic_cross),
                null, Modifier.size(10.dp),
            )
            Text(
                if (active) "Aktif" else "Nonaktif",
                color = if (active) Color(0xFF0B9B4B) else Color(0xFFD63737),
                fontSize = 6.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AdminVipPill(user: AdminUser) {
    val isVip = user.vip != "vip0"
    val label = when {
        isVip -> "VIP"
        user.points < 1000 -> "Basic"
        else -> "Reguler"
    }
    Box(
        Modifier.clip(RoundedCornerShape(7.dp))
            .background(if (isVip) Color(0xFFE6C9FF) else Color(0xFFD9E8FF))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Image(
                painterResource(if (isVip) R.drawable.art_crown else R.drawable.admin_ic_star),
                null, Modifier.size(11.dp),
            )
            Text(
                label,
                color = if (isVip) Color(0xFF8B1FFF) else Color(0xFF2B5BC7),
                fontSize = 6.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AdminUserAction(label: String, icon: Int, background: Color, content: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(21.dp)
            .shadow(4.dp, RoundedCornerShape(7.dp), spotColor = background.copy(alpha = .40f))
            .clip(RoundedCornerShape(7.dp)).background(Brush.verticalGradient(listOf(background.copy(alpha = .82f), background)))
            .border(1.dp, Color.White.copy(alpha = .80f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(icon), null, Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, color = content, fontSize = 6.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun AdminUsersSummary(total: Int, onExport: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(40.dp)
            .shadow(5.dp, RoundedCornerShape(14.dp), spotColor = Color(0xFF00124D).copy(alpha = .35f))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0B4FE8), Color(0xFF3A10B8), Color(0xFF7A18D0))))
            .border(1.dp, Color(0xFF62B9FF).copy(alpha = .45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.admin_ic_info), null, Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("Total $total pengguna terdaftar", color = AdminOnDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text("Kelola akun dengan aman dan mudah.", color = AdminOnDark.copy(alpha = .92f), fontSize = 7.5.sp, maxLines = 1)
        }
        Row(
            Modifier.shadow(8.dp, RoundedCornerShape(11.dp), spotColor = Color(0xFFE7A500).copy(alpha = .55f))
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFFFC533), Color(0xFFFF9D00))))
                .border(1.dp, Color.White.copy(alpha = .70f), RoundedCornerShape(11.dp))
                .clickable(onClick = onExport).padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Image(painterResource(R.drawable.admin_ic_download), null, Modifier.size(14.dp))
            Text("Export Data", color = AdminNavy, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

private fun adminMemberId(user: AdminUser): String {
    val digits = user.uid.filter(Char::isDigit).takeLast(7)
    if (digits.length >= 4) return "PT$digits"
    val fallback = (user.uid.hashCode().toLong() and 0xFFFFFF).toString().padStart(7, '0')
    return "PT$fallback"
}

private fun exportAdminUsers(context: android.content.Context, users: List<AdminUser>) {
    val content = buildString {
        appendLine("Nama;Email;ID;Poin;Status;VIP")
        users.forEach { appendLine("${it.name};${it.email};${it.uid};${it.points};${it.status};${it.vip}") }
    }
    runCatching {
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Data pengguna PoinTask")
            putExtra(android.content.Intent.EXTRA_TEXT, content)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Bagikan data pengguna"))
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
    var isAdmin by remember(user.uid) { mutableStateOf(false) }
    DisposableEffect(user.uid) {
        val ref = FirebaseDatabase.getInstance().getReference("admins/${user.uid}")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) { isAdmin = snapshot.value == true }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    PointaskDialog(
        title = "Detail Pengguna",
        confirmText = "Tutup",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = null,
    ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AdminAvatar(user, 52)
                    Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                        Text(user.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(user.email, color = Ink.copy(alpha = .74f), fontSize = 9.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "ID ${user.uid}", Modifier.weight(1f), color = AdminBlue,
                                fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            AdminCopyIdButton(user.uid)
                        }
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
                    AdminChip(if (isAdmin) "Cabut Admin" else "Jadikan Admin", isAdmin) {
                        AdminStore.setAdmin(user.uid, !isAdmin) { result ->
                            feedback = when (result) {
                                is AdminResult.Success -> result.message
                                is AdminResult.Error -> "Gagal: ${result.message}"
                            }
                        }
                    }
                    if (user.email.isNotBlank()) AdminChip("Reset Password", false) {
                        AdminStore.sendPasswordReset(user.email) { result ->
                            feedback = when (result) {
                                is AdminResult.Success -> result.message
                                is AdminResult.Error -> "Gagal: ${result.message}"
                            }
                        }
                    }
                    AdminChip("Hapus", false, onDelete)
                }
                if (feedback.isNotBlank()) Text(feedback, color = if (feedback.startsWith("Gagal")) AdminRed else AdminGreen, fontSize = 9.sp)
                Text("Riwayat Transaksi", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminTransactionHistory(user.uid) { cancelTx = it }
                Text("Daftar Terdaftar: ${adminDate(user.createdAt)} · Login terakhir: ${adminDate(user.lastLoginAt)}", color = Ink.copy(alpha = .76f), fontSize = 8.5.sp)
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
        modifier.clip(RoundedCornerShape(11.dp)).background(AdminSoft)
            .border(1.dp, AdminBorder, RoundedCornerShape(11.dp)).padding(6.dp),
    ) {
        Text(label, color = PointaskMuted, fontSize = 7.5.sp)
        Text(value, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    val title = child.child("title").getValue(String::class.java).orEmpty()
                    if (at == 0L) null else AdminTransaction(
                        id = child.key.orEmpty(), uid = uid, type = type.ifBlank { "transaksi" },
                        points = points, reason = reason.ifBlank { title }, at = at,
                    )
                }.sortedByDescending { it.at }
            }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    if (entries.isEmpty()) {
        Text("Belum ada transaksi.", color = Ink.copy(alpha = .76f), fontSize = 9.sp)
    } else {
        Column(Modifier.fillMaxWidth()) {
            entries.take(40).forEach { tx ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${adminDate(tx.at)} · ${tx.type}", color = Ink.copy(alpha = .78f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (tx.reason.isNotBlank()) Text(tx.reason, color = Ink.copy(alpha = .78f), fontSize = 7.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Text("Saldo saat ini: ${Rewards.formatPoints(user.points)} poin", color = AdminBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("tambah" to "Tambah", "kurang" to "Kurangi", "atur" to "Atur Saldo", "bonus" to "Bonus").forEach { (key, label) ->
                AdminChip(label, mode == key) { mode = key }
            }
        }
        AdminField(if (mode == "atur") "Saldo target" else "Nominal poin", amount, { amount = it.filter(Char::isDigit) })
        AdminField("Alasan / catatan", reason, { reason = it }, singleLine = false)
        Text("Perubahan saldo dicatat lengkap: nominal, alasan, waktu, admin, saldo sebelum dan sesudah.", color = Ink.copy(alpha = .76f), fontSize = 8.5.sp)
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
        Text("Level member", color = Ink.copy(alpha = .78f), fontSize = 9.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("vip0", "vip1", "vip2", "vip3", "vip4", "vip5").forEach { level ->
                AdminChip(level.uppercase(), vip == level) { vip = level }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ID pengguna: ${user.uid}", Modifier.weight(1f), color = AdminBlue, fontSize = 8.5.sp)
            AdminCopyIdButton(user.uid)
        }
    }
}
