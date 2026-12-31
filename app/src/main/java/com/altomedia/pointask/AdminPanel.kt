package com.altomedia.pointask

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val AdminNavy = Color(0xFF06142F)
val AdminDeep = Color(0xFF0A2350)
val AdminBlue = Color(0xFF0B6BFF)
val AdminCyan = Color(0xFF35E0FF)
val AdminPurple = Color(0xFF8B35F0)
val AdminGold = Color(0xFFFFC22E)
val AdminGreen = Color(0xFF19C37D)
val AdminRed = Color(0xFFFF5A6E)
val AdminOnDark = Color.White
val AdminSoft = Color(0xFFF7F5FF)
val AdminBorder = Color(0xFFE4DFFF)
val AdminGlass = AdminSoft
private val AdminShape = RoundedCornerShape(20.dp)
private val AdminActiveBrush = Brush.horizontalGradient(listOf(AdminBlue, AdminPurple))

enum class AdminSection(val label: String) {
    DASHBOARD("Dashboard"),
    USERS("Pengguna"),
    TASKS("Task"),
    REPORTS("Laporan"),
    SETTINGS("Pengaturan"),
    BONUSES("Kelola Bonus"),
    REDEMPTIONS("Penukaran"),
    REFERRALS("Referral"),
}

@Composable
fun AdminPanel(back: () -> Unit) {
    val user = rememberUser()
    var isAdmin by remember(user?.uid) { mutableStateOf(user?.email == ADMIN_EMAIL) }
    var checking by remember(user?.uid) { mutableStateOf(user != null && user.email != ADMIN_EMAIL) }
    LaunchedEffect(user?.uid) {
        if (user != null && !isAdmin) {
            FirebaseDatabase.getInstance().getReference("admins/${user.uid}").get()
                .addOnSuccessListener { isAdmin = it.value == true; checking = false }
                .addOnFailureListener { checking = false }
        }
    }
    if (user == null || (!isAdmin && !checking)) {
        AdminDenied(back)
        return
    }
    if (checking) {
        Box(Modifier.fillMaxSize().background(Page_), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Brand)
        }
        return
    }
    var section by rememberSaveable { mutableStateOf(AdminSection.DASHBOARD) }
    var period by rememberSaveable { mutableIntStateOf(7) }
    val bundle = rememberAdminBundle()
    BackHandler {
        if (section == AdminSection.DASHBOARD) back() else section = AdminSection.DASHBOARD
    }
    Column(Modifier.fillMaxSize().background(Page_)) {
        AdminHeader(section, back, home = { section = AdminSection.DASHBOARD })
        Box(Modifier.weight(1f)) {
            if (bundle == null) {
                AdminLoading()
            } else {
                Crossfade(targetState = section, animationSpec = tween(220), label = "admin-section") { current ->
                    when (current) {
                        AdminSection.DASHBOARD -> AdminDashboard(bundle, period, { period = it }) { section = it }
                        AdminSection.USERS -> AdminUsersScreen(bundle.users)
                        AdminSection.TASKS -> AdminTasksScreen(bundle.tasks, bundle.categories)
                        AdminSection.REPORTS -> AdminReportsScreen(bundle, period, { period = it })
                        AdminSection.SETTINGS -> AdminSettingsScreen(bundle)
                        AdminSection.BONUSES -> AdminBonusesScreen(bundle)
                        AdminSection.REDEMPTIONS -> AdminRedemptionsScreen(bundle)
                        AdminSection.REFERRALS -> AdminReferralsScreen(bundle)
                    }
                }
            }
        }
        AdminBottomNav(section) { section = it }
    }
}

@Composable
private fun AdminDenied(back: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Page_), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).shadow(10.dp, RoundedCornerShape(24.dp), spotColor = Brand.copy(alpha = .18f))
                .clip(RoundedCornerShape(24.dp)).background(Color.White).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("🔒", fontSize = 54.sp)
            Text("Akses ditolak", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("Panel Admin hanya untuk administrator PoinTask.", color = PointaskMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            AdminPrimaryButton("Kembali", onClick = back)
        }
    }
}

@Composable
private fun AdminHeader(section: AdminSection, back: () -> Unit, home: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Hero, RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
            .statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(back, Modifier.size(38.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.home_logo), "PoinTask", Modifier.height(28.dp))
            Text("PANEL ADMIN · ${section.label.uppercase()}", color = AdminOnDark.copy(alpha = .78f), fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Box(
            Modifier.size(38.dp).shadow(6.dp, CircleShape, spotColor = Color(0xFF001B66).copy(alpha = .35f))
                .clip(CircleShape).background(AdminOnDark.copy(alpha = .16f))
                .border(1.dp, AdminOnDark.copy(alpha = .38f), CircleShape)
                .clickable(onClick = home),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.nav_home), "Dashboard", Modifier.size(22.dp),
                colorFilter = ColorFilter.tint(AdminOnDark),
            )
        }
    }
}
@Composable
private fun AdminBottomNav(section: AdminSection, onSelect: (AdminSection) -> Unit) {
    val items = listOf(
        AdminSection.DASHBOARD to R.drawable.nav_home,
        AdminSection.USERS to R.drawable.nav_profil,
        AdminSection.TASKS to R.drawable.nav_task,
        AdminSection.REPORTS to R.drawable.nav_poin,
        AdminSection.SETTINGS to R.drawable.nav_bonus,
    )
    val selected = when (section) {
        AdminSection.BONUSES, AdminSection.REDEMPTIONS, AdminSection.REFERRALS -> AdminSection.SETTINGS
        else -> section
    }
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Row(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .shadow(8.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp)).background(Color.White).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items.forEach { (target, icon) ->
                val active = target == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                        .background(if (active) AdminActiveBrush else SolidColor(Color.Transparent))
                        .clickable { onSelect(target) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painterResource(icon), target.label, Modifier.size(27.dp),
                        colorFilter = if (active) ColorFilter.tint(AdminOnDark) else null,
                    )
                    Text(
                        target.label,
                        color = if (active) AdminOnDark else Ink,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
@Composable
private fun AdminLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Brand)
            Spacer(Modifier.height(10.dp))
            Text("Memuat data panel admin...", color = PointaskMuted, fontSize = 11.sp)
        }
    }
}

@Composable
fun AdminGlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .shadow(7.dp, AdminShape, spotColor = Brand.copy(alpha = .13f), ambientColor = Color(0xFF7B2FF0).copy(alpha = .10f))
            .clip(AdminShape)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFAF9FF))))
            .border(1.dp, Color.White, AdminShape)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        content = content,
    )
}

@Composable
fun AdminSectionTitle(title: String, subtitle: String = "") {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(5.dp).height(28.dp).clip(RoundedCornerShape(6.dp)).background(AdminActiveBrush))
        Column(Modifier.padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            if (subtitle.isNotBlank()) Text(subtitle, color = PointaskMuted, fontSize = 10.sp)
        }
    }
}

@Composable
fun AdminEmpty(text: String) {
    AdminGlassCard {
        Text("✨", fontSize = 30.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(text, color = PointaskMuted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AdminChip(text: String, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text,
        color = if (active) AdminOnDark else Ink,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .shadow(if (active) 5.dp else 2.dp, shape, spotColor = if (active) Brand.copy(alpha = .35f) else Color.Black.copy(alpha = .10f))
            .clip(shape)
            .background(if (active) AdminActiveBrush else SolidColor(Color.White))
            .border(1.dp, if (active) AdminOnDark.copy(alpha = .25f) else AdminBorder, shape)
            .clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
fun AdminPrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        Modifier
            .shadow(8.dp, shape, spotColor = AdminBlue.copy(alpha = .38f), ambientColor = AdminPurple.copy(alpha = .25f))
            .clip(shape)
            .background(if (enabled) Brush.horizontalGradient(listOf(AdminBlue, AdminPurple)) else SolidColor(AdminBorder))
            .border(1.dp, AdminOnDark.copy(alpha = .25f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = AdminOnDark, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold) }
}

@Composable
fun AdminOutlineButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        Modifier
            .shadow(4.dp, shape, spotColor = Brand.copy(alpha = .16f))
            .clip(shape).background(Color.White)
            .border(1.dp, Brand.copy(alpha = .30f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) Brand else PointaskMuted, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold) }
}

@Composable
fun AdminFormDialog(
    title: String,
    onClose: () -> Unit,
    onSave: () -> Unit,
    saveText: String = "Simpan",
    saving: Boolean = false,
    error: String = "",
    content: @Composable ColumnScope.() -> Unit,
) {
    PointaskDialog(
        title = title,
        confirmText = if (saving) "Menyimpan..." else saveText,
        onConfirm = onSave,
        onDismiss = onClose,
        cancelText = "Batal",
        confirmEnabled = !saving,
        cancelEnabled = !saving,
        content = {
            content()
            if (error.isNotBlank()) Text(error, color = AdminRed, fontSize = 10.sp)
        },
    )
}
@Composable
fun AdminConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "Lanjutkan",
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    PointaskDialog(
        title = title,
        confirmText = confirmText,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        cancelText = "Batal",
        content = {
            Text(message, color = if (danger) AdminRed else Ink, fontSize = 11.sp)
        },
    )
}
@Composable
fun AdminField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 10.sp) },
        singleLine = singleLine,
        modifier = modifier.fillMaxWidth(),
        textStyle = LocalTextStyle.current.copy(color = Ink, fontSize = 12.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Brand,
            unfocusedBorderColor = AdminBorder,
            focusedLabelColor = Brand,
            unfocusedLabelColor = PointaskMuted,
            cursorColor = Brand,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
        ),
    )
}

@Composable
fun AdminStatGrid(stats: List<Triple<String, String, Color>>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth > 620.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            stats.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { (label, value, color) ->
                        Column(
                            Modifier.weight(1f)
                                .shadow(6.dp, RoundedCornerShape(17.dp), spotColor = color.copy(alpha = .24f))
                                .clip(RoundedCornerShape(17.dp))
                                .background(Brush.verticalGradient(listOf(Color.White, color.copy(alpha = .14f))))
                                .border(1.dp, Color.White, RoundedCornerShape(17.dp))
                                .padding(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                                Spacer(Modifier.width(5.dp))
                                Text(value, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(label, color = PointaskMuted, fontSize = 8.5.sp, maxLines = 2)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
@Composable
fun AdminLineChart(values: List<Float>, labels: List<String>, color: Color = AdminBlue) {
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            val max = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            val step = if (values.size > 1) size.width / (values.size - 1) else size.width
            val path = Path()
            values.forEachIndexed { index, value ->
                val x = index * step
                val y = size.height - (value / max) * (size.height - 12f) - 6f
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawLine(Ink.copy(alpha = .10f), Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1f)
            drawPath(path, color, style = Stroke(3f))
            values.forEachIndexed { index, value ->
                val x = index * step
                val y = size.height - (value / max) * (size.height - 12f) - 6f
                drawCircle(color, 3.5f, Offset(x, y))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.take(6).forEach { Text(it, color = PointaskMuted, fontSize = 8.sp) }
        }
    }
}

@Composable
fun AdminBarChart(values: List<Float>, labels: List<String>, color: Color = AdminGold) {
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val max = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            val slot = size.width / values.size.coerceAtLeast(1)
            values.forEachIndexed { index, value ->
                val h = (value / max) * (size.height - 14f)
                drawRoundRect(
                    color.copy(alpha = .75f),
                    Offset(index * slot + slot * .2f, size.height - h - 2f),
                    androidx.compose.ui.geometry.Size(slot * .6f, h),
                    androidx.compose.ui.geometry.CornerRadius(5f, 5f),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.take(7).forEach { Text(it, color = PointaskMuted, fontSize = 8.sp) }
        }
    }
}

@Composable
fun AdminAvatar(user: AdminUser, size: Int = 38) {
    if (user.photo.isNotBlank()) {
        AsyncImage(
            model = user.photo,
            contentDescription = user.name,
            modifier = Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)),
        )
    } else {
        Box(
            Modifier.size(size.dp).clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(AdminBlue, AdminPurple))),
            contentAlignment = Alignment.Center,
        ) { Text(user.name.take(1).uppercase(), color = AdminOnDark, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
fun AdminUserRow(user: AdminUser, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(15.dp), spotColor = Brand.copy(alpha = .10f))
            .clip(RoundedCornerShape(15.dp)).background(Color.White)
            .border(1.dp, AdminBorder, RoundedCornerShape(15.dp))
            .clickable(onClick = onClick).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AdminAvatar(user)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(user.name, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(user.email, color = PointaskMuted, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${Rewards.formatPoints(user.points)} poin · ${user.vip.uppercase()}", color = AdminBlue, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            when (user.status) {
                "active" -> "Aktif"
                "blocked" -> "Blokir"
                "deleted" -> "Hapus"
                else -> "Nonaktif"
            },
            color = if (user.active) AdminGreen else AdminRed,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
@Composable
private fun AdminDashboard(bundle: AdminBundle, period: Int, onPeriod: (Int) -> Unit, go: (AdminSection) -> Unit) {
    val users = bundle.users
    val active = users.count { it.active }
    val inactive = users.count { !it.active && !it.deleted }
    val vip = users.count { it.vip != "vip0" }
    val totalPoints = users.sumOf { it.points }
    val tasks = bundle.tasks
    val activeTasks = tasks.count { it.active }
    var customStart by remember { mutableStateOf("") }
    var customEnd by remember { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val startMs = if (period == 0) parseAdminDay(customStart) ?: (now - 14 * 86_400_000L) else now - period * 86_400_000L
    val endMs = if (period == 0) (parseAdminDay(customEnd) ?: now).coerceAtLeast(startMs) else now
    val dayCount = (((endMs - startMs) / 86_400_000L).toInt() + 1).coerceIn(1, 365)
    val cutoff = startMs
    fun dateSeries(map: Map<String, Long>) = (0 until dayCount).map { offset ->
        val day = Rewards.wibDate(startMs + offset * 86_400_000L)
        day to (map[day] ?: 0L)
    }
    val dates = dateSeries(bundle.dailyUsers)
    val transactionDates = dateSeries(bundle.dailyTransactions)
    val taskDates = dateSeries(bundle.dailyTasks)
    val distribution = listOf(
        "0" to users.count { it.points == 0L }.toFloat(),
        "1–10rb" to users.count { it.points in 1..10_000 }.toFloat(),
        "10rb–50rb" to users.count { it.points in 10_001..50_000 }.toFloat(),
        "50rb–100rb" to users.count { it.points in 50_001..100_000 }.toFloat(),
        ">100rb" to users.count { it.points > 100_000 }.toFloat(),
    )
    val topUsers = users.sortedByDescending { it.points }.take(5)
    val popular = tasks.map { it to (bundle.taskCounts[it.id] ?: 0L) }.sortedByDescending { it.second }.take(4)
    val recentTransactions = bundle.transactions.take(6)
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Dashboard", "Ringkasan kondisi PoinTask secara real-time") }
        item {
            AdminStatGrid(
                listOf(
                    Triple("Total Pengguna", users.size.toString(), AdminBlue),
                    Triple("Pengguna Aktif", active.toString(), AdminGreen),
                    Triple("Nonaktif", inactive.toString(), AdminRed),
                    Triple("Pengguna VIP", vip.toString(), AdminGold),
                    Triple("Total Task", tasks.size.toString(), AdminPurple),
                    Triple("Task Aktif", activeTasks.toString(), AdminGreen),
                    Triple("Task Nonaktif", (tasks.size - activeTasks).toString(), AdminRed),
                    Triple("Poin Beredar", Rewards.formatPoints(totalPoints), AdminGold),
                    Triple("Bonus Dibagikan", Rewards.formatPoints(bundle.totals.bonus), AdminCyan),
                    Triple("Penukaran Poin", Rewards.formatPoints(bundle.totals.redeemed), AdminRed),
                    Triple("Total Transaksi", bundle.totals.transactions.toString(), AdminPurple),
                    Triple("Pengguna Baru", users.count { it.createdAt >= cutoff }.toString(), AdminGreen),
                ),
            )
        }
        item {
            AdminGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Grafik Pertumbuhan Pengguna", Modifier.weight(1f), color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    listOf(7, 30, 90, 0).forEach { p ->
                        AdminChip(if (p == 0) "Custom" else "${p}H", period == p) { onPeriod(p) }
                        Spacer(Modifier.width(4.dp))
                    }
                }
                AdminLineChart(dates.map { it.second.toFloat() }, dates.map { it.first.takeLast(5) })
            }
        }
        if (period == 0) item {
            AdminGlassCard {
                Text("Rentang tanggal custom (yyyy-MM-dd)", color = Ink, fontSize = 9.sp)
                AdminField("Mulai", customStart, { customStart = it })
                AdminField("Selesai", customEnd, { customEnd = it })
            }
        }
        item {
            AdminGlassCard {
                Text("Penyelesaian Task", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(taskDates.map { it.second.toFloat() }, taskDates.map { it.first.takeLast(5) }, AdminGreen)
            }
        }
        item {
            AdminGlassCard {
                Text("Distribusi Poin Pengguna", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(distribution.map { it.second }, distribution.map { it.first }, AdminPurple)
            }
        }
        item {
            AdminGlassCard {
                Text("Aktivitas Transaksi", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(transactionDates.map { it.second.toFloat() }, transactionDates.map { it.first.takeLast(5) })
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple("Kelola Bonus", AdminSection.BONUSES, "🎁"),
                    Triple("Penukaran", AdminSection.REDEMPTIONS, "💸"),
                    Triple("Referral", AdminSection.REFERRALS, "👥"),
                ).forEach { (label, target, icon) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(AdminGlass)
                            .border(1.dp, AdminCyan.copy(alpha = .22f), RoundedCornerShape(15.dp))
                            .clickable { go(target) }.padding(9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(icon, fontSize = 20.sp)
                        Text(label, color = Ink, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        item { AdminGlassCard { Text("Pengguna Poin Tertinggi", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (topUsers.isEmpty()) item { AdminEmpty("Belum ada data pengguna.") }
        items(topUsers) { user -> AdminUserRow(user) { go(AdminSection.USERS) } }
        item { AdminGlassCard { Text("Task Paling Populer", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (popular.isEmpty()) item { AdminEmpty("Belum ada data task.") }
        items(popular) { (task, count) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(AdminGlass).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(task.title, Modifier.weight(1f), color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$count selesai", color = AdminGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            AdminGlassCard {
                Text("Notifikasi Admin", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                val pending = bundle.redemptions.count { it.status == "pending" }
                val newUsers = users.count { it.createdAt >= cutoff }
                Text("👤 $newUsers pengguna baru dalam periode ini", color = Ink.copy(alpha = .7f), fontSize = 9.sp)
                Text("💸 $pending permintaan penukaran menunggu", color = Ink.copy(alpha = .7f), fontSize = 9.sp)
                Text("🧩 ${tasks.count { it.active }} task aktif saat ini", color = Ink.copy(alpha = .7f), fontSize = 9.sp)
                Text("⚠️ ${bundle.logs.count { it.action.contains("Hapus", true) }} tindakan hapus tercatat", color = Ink.copy(alpha = .7f), fontSize = 9.sp)
            }
        }
        item { AdminGlassCard { Text("Ringkasan Transaksi Terbaru", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (recentTransactions.isEmpty()) item { AdminEmpty("Belum ada transaksi.") }
        items(recentTransactions) { tx ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(AdminGlass).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tx.userName.ifBlank { tx.uid }, color = Ink, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${tx.type}${if (tx.reason.isNotBlank()) " · ${tx.reason}" else ""}", color = Ink.copy(alpha = .55f), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    if (tx.points >= 0) "+${Rewards.formatPoints(tx.points)}" else Rewards.formatPoints(tx.points),
                    color = if (tx.points >= 0) AdminGreen else AdminRed,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        item { AdminGlassCard { Text("Aktivitas Admin Terbaru", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (bundle.logs.isEmpty()) item { AdminEmpty("Belum ada aktivitas admin.") }
        items(bundle.logs.take(6)) { log ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(AdminGlass).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(log.action, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(log.detail, color = Ink.copy(alpha = .58f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(adminDate(log.at), color = AdminBlue, fontSize = 8.sp)
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

private fun parseAdminDay(value: String): Long? = runCatching {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(value)?.time
}.getOrNull()
fun adminDate(value: Long): String {
    if (value <= 0L) return "-"
    return SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).format(Date(value))
}

@Composable
fun rememberAdminBundle(): AdminBundle? {
    var usersSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var tasksSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var logsSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var redemptionsSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var referralsSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var categoriesSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var configSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    DisposableEffect(Unit) {
        val db = FirebaseDatabase.getInstance()
        val refs = listOf(
            db.getReference("users") to { s: DataSnapshot -> usersSnap = s },
            db.getReference("tasks") to { s: DataSnapshot -> tasksSnap = s },
            db.getReference("adminLogs") to { s: DataSnapshot -> logsSnap = s },
            db.getReference("redemptions") to { s: DataSnapshot -> redemptionsSnap = s },
            db.getReference("referrals") to { s: DataSnapshot -> referralsSnap = s },
            db.getReference("taskCategories") to { s: DataSnapshot -> categoriesSnap = s },
            db.getReference("config/admin") to { s: DataSnapshot -> configSnap = s },
        )
        val listeners = refs.map { (ref, setter) ->
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) = setter(snapshot)
                override fun onCancelled(error: DatabaseError) = Unit
            }
            ref.addValueEventListener(listener)
            ref to listener
        }
        onDispose { listeners.forEach { (ref, listener) -> ref.removeEventListener(listener) } }
    }
    return remember(usersSnap, tasksSnap, logsSnap, redemptionsSnap, referralsSnap, categoriesSnap, configSnap) {
        if (usersSnap == null || tasksSnap == null) null
        else buildAdminBundle(usersSnap!!, tasksSnap!!, logsSnap, redemptionsSnap, referralsSnap, categoriesSnap, configSnap)
    }
}

private fun buildAdminBundle(
    usersSnap: DataSnapshot,
    tasksSnap: DataSnapshot,
    logsSnap: DataSnapshot?,
    redemptionsSnap: DataSnapshot?,
    referralsSnap: DataSnapshot?,
    categoriesSnap: DataSnapshot?,
    configSnap: DataSnapshot?,
): AdminBundle {
    val users = usersSnap.children.map { it.toAdminUser() }
    val names = users.associate { it.uid to it.name }
    val tasks = tasksSnap.children.map { it.toAdminTask() }
    val logs = logsSnap?.children?.map { it.toAdminLog() }?.sortedByDescending { it.at }.orEmpty()
    val redemptions = redemptionsSnap?.children?.map { it.toAdminRedemption() }?.sortedByDescending { it.at }.orEmpty()
    val referrals = mutableListOf<AdminReferral>()
    referralsSnap?.children?.forEach { owner ->
        owner.children.forEach { entry ->
            referrals += AdminReferral(
                ownerUid = owner.key.orEmpty(),
                ownerName = names[owner.key] ?: owner.key.orEmpty(),
                inviteeUid = entry.key.orEmpty(),
                inviteeName = entry.adminText("name").ifBlank { names[entry.key] ?: entry.key.orEmpty() },
                email = entry.adminText("email"),
                status = entry.adminText("status"),
                bonus = entry.adminNumber("bonus"),
                joinedAt = entry.adminNumber("joinedAt"),
            )
        }
    }
    val categories = categoriesSnap?.children?.map { it.toAdminCategory() }?.sortedBy { it.order }.orEmpty()
    var earned = 0L
    var redeemed = 0L
    var bonus = 0L
    var transactionCount = 0L
    var taskClaims = 0L
    val taskCounts = mutableMapOf<String, Long>()
    val dailyUsers = mutableMapOf<String, Long>()
    val dailyTransactions = mutableMapOf<String, Long>()
    val dailyBonus = mutableMapOf<String, Long>()
    val dailyTasks = mutableMapOf<String, Long>()
    val transactions = mutableListOf<AdminTransaction>()
    usersSnap.children.forEach { user ->
        val created = user.adminNumber("createdAt")
        if (created > 0) dailyUsers[Rewards.wibDate(created)] = (dailyUsers[Rewards.wibDate(created)] ?: 0L) + 1L
        taskClaims += user.child("rewards/taskClaims").childrenCount
        user.child("rewards/taskClaims").children.forEach { claim ->
            taskCounts[claim.key.orEmpty()] = (taskCounts[claim.key.orEmpty()] ?: 0L) + 1L
            val at = claim.adminNumber("at")
            if (at > 0) dailyTasks[Rewards.wibDate(at)] = (dailyTasks[Rewards.wibDate(at)] ?: 0L) + 1L
        }
        user.child("transactions").children.forEach { tx ->
            transactionCount++
            val points = tx.adminNumber("points")
            val at = tx.adminNumber("at")
            val type = tx.adminText("type").ifBlank { "transaksi" }
            transactions += AdminTransaction(
                id = tx.key.orEmpty(),
                uid = user.key.orEmpty(),
                userName = names[user.key] ?: user.key.orEmpty(),
                type = type,
                points = points,
                reason = tx.adminText("reason"),
                at = at,
            )
            if (at > 0) dailyTransactions[Rewards.wibDate(at)] = (dailyTransactions[Rewards.wibDate(at)] ?: 0L) + 1L
            if (points >= 0) {
                earned += points
                if (tx.adminText("type") != "task" && tx.adminText("type") != "admin") {
                    bonus += points
                    if (at > 0) dailyBonus[Rewards.wibDate(at)] = (dailyBonus[Rewards.wibDate(at)] ?: 0L) + points
                }
            } else redeemed += -points
        }
    }
    return AdminBundle(
        users = users,
        tasks = tasks,
        logs = logs,
        redemptions = redemptions,
        referrals = referrals,
        categories = categories,
        config = configSnap?.toAdminConfig() ?: AdminConfig(),
        totals = AdminTotals(earned, redeemed, bonus, transactionCount, taskClaims, users.count { it.createdAt > 0 }.toLong()),
        taskCounts = taskCounts,
        dailyUsers = dailyUsers,
        dailyTransactions = dailyTransactions,
        dailyBonus = dailyBonus,
        dailyTasks = dailyTasks,
        transactions = transactions.sortedByDescending { it.at },
    )
}
