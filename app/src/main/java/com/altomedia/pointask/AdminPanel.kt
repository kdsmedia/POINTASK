package com.altomedia.pointask

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
val AdminGlass = Color.White.copy(alpha = .07f)
private val AdminShape = RoundedCornerShape(20.dp)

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
        Box(Modifier.fillMaxSize().background(AdminNavy), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AdminCyan)
        }
        return
    }
    var section by rememberSaveable { mutableStateOf(AdminSection.DASHBOARD) }
    var period by rememberSaveable { mutableIntStateOf(7) }
    val bundle = rememberAdminBundle()
    BackHandler {
        if (section == AdminSection.DASHBOARD) back() else section = AdminSection.DASHBOARD
    }
    Column(Modifier.fillMaxSize().background(AdminNavy)) {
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
    Box(Modifier.fillMaxSize().background(AdminNavy), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🔒", fontSize = 54.sp)
            Text("Akses ditolak", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("Panel Admin hanya untuk administrator PoinTask.", color = Color.White.copy(alpha = .75f), fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Button(onClick = back) { Text("Kembali") }
        }
    }
}

@Composable
private fun AdminHeader(section: AdminSection, back: () -> Unit, home: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(
            Brush.horizontalGradient(listOf(AdminDeep, Color(0xFF123A86), AdminPurple)),
        ).statusBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(back, Modifier.size(38.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Poin", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("Task", color = AdminGold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text("PANEL ADMIN · ${section.label.uppercase()}", color = AdminCyan, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(AdminGlass)
                .border(1.dp, AdminCyan.copy(alpha = .5f), RoundedCornerShape(12.dp))
                .clickable(onClick = home),
            contentAlignment = Alignment.Center,
        ) { Text("⌂", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun AdminBottomNav(section: AdminSection, onSelect: (AdminSection) -> Unit) {
    val items = listOf(
        AdminSection.USERS to "👥",
        AdminSection.TASKS to "🧩",
        AdminSection.REPORTS to "📊",
        AdminSection.SETTINGS to "⚙️",
    )
    val selected = when (section) {
        AdminSection.BONUSES, AdminSection.REDEMPTIONS, AdminSection.REFERRALS -> AdminSection.SETTINGS
        else -> section
    }
    Row(
        Modifier.fillMaxWidth().background(AdminDeep.copy(alpha = .97f))
            .border(1.dp, AdminCyan.copy(alpha = .2f))
            .navigationBarsPadding().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { (target, glyph) ->
            val active = target == selected
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (active) AdminCyan.copy(alpha = .13f) else Color.Transparent)
                    .clickable { onSelect(target) }.padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(glyph, fontSize = 20.sp)
                Text(
                    target.label,
                    color = if (active) AdminCyan else Color.White.copy(alpha = .62f),
                    fontSize = 8.sp,
                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun AdminLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = AdminCyan)
            Spacer(Modifier.height(10.dp))
            Text("Memuat data panel admin...", color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
        }
    }
}

@Composable
fun AdminGlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().shadow(10.dp, AdminShape, spotColor = AdminCyan.copy(alpha = .25f))
            .clip(AdminShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF123C82).copy(alpha = .82f), Color(0xFF0A2350).copy(alpha = .92f))))
            .border(1.dp, AdminCyan.copy(alpha = .25f), AdminShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        content = content,
    )
}

@Composable
fun AdminSectionTitle(title: String, subtitle: String = "") {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        if (subtitle.isNotBlank()) Text(subtitle, color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
    }
}

@Composable
fun AdminEmpty(text: String) {
    AdminGlassCard {
        Text("✨", fontSize = 28.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(text, color = Color.White.copy(alpha = .7f), fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AdminChip(text: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (active) AdminNavy else Color.White.copy(alpha = .78f),
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (active) AdminCyan else AdminGlass)
            .border(1.dp, if (active) AdminCyan else Color.White.copy(alpha = .18f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
fun AdminPrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = AdminBlue, contentColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.shadow(8.dp, RoundedCornerShape(12.dp), spotColor = AdminCyan.copy(alpha = .4f)),
    ) { Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun AdminOutlineButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AdminCyan.copy(alpha = .55f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminCyan),
    ) { Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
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
    Dialog(
        onDismissRequest = { if (!saving) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF123C82), Color(0xFF081B3E))))
                    .border(1.dp, AdminCyan.copy(alpha = .45f), RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Column(
                    Modifier.weight(1f, fill = false).heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) { content() }
                if (error.isNotBlank()) Text(error, color = AdminRed, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    AdminOutlineButton("Batal", enabled = !saving, onClick = onClose)
                    Spacer(Modifier.weight(1f))
                    AdminPrimaryButton(if (saving) "Menyimpan..." else saveText, enabled = !saving, onClick = onSave)
                }
            }
        }
    }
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
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF123C82), Color(0xFF081B3E))))
                    .border(1.dp, (if (danger) AdminRed else AdminCyan).copy(alpha = .55f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text(message, color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    AdminOutlineButton("Batal", onClick = onDismiss)
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = if (danger) AdminRed else AdminBlue),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text(confirmText, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun AdminField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 10.sp) },
        singleLine = singleLine,
        modifier = modifier.fillMaxWidth(),
        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AdminCyan,
            unfocusedBorderColor = Color.White.copy(alpha = .22f),
            focusedLabelColor = AdminCyan,
            unfocusedLabelColor = Color.White.copy(alpha = .58f),
            cursorColor = AdminCyan,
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
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(Brush.verticalGradient(listOf(color.copy(alpha = .26f), AdminGlass)))
                                .border(1.dp, color.copy(alpha = .35f), RoundedCornerShape(16.dp))
                                .padding(10.dp),
                        ) {
                            Text(value, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                            Text(label, color = Color.White.copy(alpha = .65f), fontSize = 8.5.sp, maxLines = 2)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun AdminLineChart(values: List<Float>, labels: List<String>, color: Color = AdminCyan) {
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
            drawLine(Color.White.copy(alpha = .10f), Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1f)
            drawPath(path, color, style = Stroke(3f))
            values.forEachIndexed { index, value ->
                val x = index * step
                val y = size.height - (value / max) * (size.height - 12f) - 6f
                drawCircle(color, 3.5f, Offset(x, y))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.take(6).forEach { Text(it, color = Color.White.copy(alpha = .55f), fontSize = 8.sp) }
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
            labels.take(7).forEach { Text(it, color = Color.White.copy(alpha = .55f), fontSize = 8.sp) }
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
        ) { Text(user.name.take(1).uppercase(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
fun AdminUserRow(user: AdminUser, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(AdminGlass)
            .border(1.dp, Color.White.copy(alpha = .09f), RoundedCornerShape(15.dp))
            .clickable(onClick = onClick).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AdminAvatar(user)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(user.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(user.email, color = Color.White.copy(alpha = .55f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${Rewards.formatPoints(user.points)} poin · ${user.vip.uppercase()}", color = AdminCyan, fontSize = 8.5.sp)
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
                    Text("Grafik Pertumbuhan Pengguna", Modifier.weight(1f), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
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
                Text("Rentang tanggal custom (yyyy-MM-dd)", color = Color.White, fontSize = 9.sp)
                AdminField("Mulai", customStart, { customStart = it })
                AdminField("Selesai", customEnd, { customEnd = it })
            }
        }
        item {
            AdminGlassCard {
                Text("Penyelesaian Task", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(taskDates.map { it.second.toFloat() }, taskDates.map { it.first.takeLast(5) }, AdminGreen)
            }
        }
        item {
            AdminGlassCard {
                Text("Distribusi Poin Pengguna", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(distribution.map { it.second }, distribution.map { it.first }, AdminPurple)
            }
        }
        item {
            AdminGlassCard {
                Text("Aktivitas Transaksi", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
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
                        Text(label, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        item { AdminGlassCard { Text("Pengguna Poin Tertinggi", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (topUsers.isEmpty()) item { AdminEmpty("Belum ada data pengguna.") }
        items(topUsers) { user -> AdminUserRow(user) { go(AdminSection.USERS) } }
        item { AdminGlassCard { Text("Task Paling Populer", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (popular.isEmpty()) item { AdminEmpty("Belum ada data task.") }
        items(popular) { (task, count) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(AdminGlass).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(task.title, Modifier.weight(1f), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$count selesai", color = AdminGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            AdminGlassCard {
                Text("Notifikasi Admin", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                val pending = bundle.redemptions.count { it.status == "pending" }
                val newUsers = users.count { it.createdAt >= cutoff }
                Text("👤 $newUsers pengguna baru dalam periode ini", color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
                Text("💸 $pending permintaan penukaran menunggu", color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
                Text("🧩 ${tasks.count { it.active }} task aktif saat ini", color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
                Text("⚠️ ${bundle.logs.count { it.action.contains("Hapus", true) }} tindakan hapus tercatat", color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
            }
        }
        item { AdminGlassCard { Text("Ringkasan Transaksi Terbaru", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (recentTransactions.isEmpty()) item { AdminEmpty("Belum ada transaksi.") }
        items(recentTransactions) { tx ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(AdminGlass).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tx.userName.ifBlank { tx.uid }, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${tx.type}${if (tx.reason.isNotBlank()) " · ${tx.reason}" else ""}", color = Color.White.copy(alpha = .55f), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    if (tx.points >= 0) "+${Rewards.formatPoints(tx.points)}" else Rewards.formatPoints(tx.points),
                    color = if (tx.points >= 0) AdminGreen else AdminRed,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        item { AdminGlassCard { Text("Aktivitas Admin Terbaru", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) } }
        if (bundle.logs.isEmpty()) item { AdminEmpty("Belum ada aktivitas admin.") }
        items(bundle.logs.take(6)) { log ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(AdminGlass).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(log.action, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(log.detail, color = Color.White.copy(alpha = .58f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(adminDate(log.at), color = AdminCyan, fontSize = 8.sp)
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
