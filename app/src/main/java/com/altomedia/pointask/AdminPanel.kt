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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
val AdminStroke = Color(0xFF9F92D9)
val AdminGlass = AdminSoft
private val AdminShape = RoundedCornerShape(20.dp)
private val AdminActiveBrush = Brush.horizontalGradient(listOf(AdminBlue, AdminPurple))

enum class AdminSection(val label: String) {
    DASHBOARD("Dashboard"),
    USERS("Pengguna"),
    TASKS("Task"),
    REPORTS("Laporan"),
    SETTINGS("Pengaturan"),
    AI_BOTS("User Ajaib"),
    BONUSES("Kelola Bonus"),
    REDEMPTIONS("Penukaran"),
    REFERRALS("Referral"),
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val context = LocalContext.current
    LaunchedEffect(Unit) { BotAutoScheduler.schedule(context) }
    var section by rememberSaveable { mutableStateOf(AdminSection.DASHBOARD) }
    var period by rememberSaveable { mutableIntStateOf(7) }
    var notifications by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    val bundle = rememberAdminBundle(refreshKey)
    val pendingRedemptions = bundle?.redemptions?.count { it.status == "pending" } ?: 0
    val goBack = {
        when (section) {
            AdminSection.DASHBOARD -> back()
            AdminSection.BONUSES, AdminSection.REDEMPTIONS, AdminSection.REFERRALS -> section = AdminSection.SETTINGS
            AdminSection.AI_BOTS -> section = AdminSection.DASHBOARD
            else -> section = AdminSection.DASHBOARD
        }
    }
    BackHandler { goBack() }
    Column(Modifier.fillMaxSize().background(if (section == AdminSection.DASHBOARD) Color(0xFF061B72) else Page_)) {
        AdminHeader(
            section = section,
            back = { goBack() },
            home = { section = AdminSection.DASHBOARD },
            settings = { section = AdminSection.SETTINGS },
            notifications = pendingRedemptions,
            onNotifications = { notifications = true },
        )
        Box(Modifier.weight(1f)) {
            if (bundle == null) {
                AdminLoading()
            } else {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = {
                        if (!refreshing) {
                            refreshing = true
                            refreshKey++
                            scope.launch { delay(900); refreshing = false }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    state = pullState,
                    contentAlignment = Alignment.TopCenter,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullState,
                            isRefreshing = refreshing,
                            modifier = Modifier.align(Alignment.TopCenter),
                            containerColor = Color.White,
                            color = AdminBlue,
                        )
                    },
                ) {
                    Crossfade(
                        targetState = section,
                        modifier = Modifier.fillMaxSize(),
                        animationSpec = tween(220),
                        label = "admin-section",
                    ) { current ->
                        when (current) {
                            AdminSection.DASHBOARD -> AdminDashboard(bundle, period, { period = it }) { section = it }
                            AdminSection.USERS -> AdminUsersScreen(bundle.users)
                            AdminSection.TASKS -> AdminTasksScreen(bundle.tasks, bundle.categories) { section = AdminSection.REPORTS }
                            AdminSection.REPORTS -> AdminReportsScreen(bundle, period, { period = it })
                            AdminSection.SETTINGS -> AdminSettingsScreen(bundle) { section = it }
                            AdminSection.AI_BOTS -> UserAjaibScreen()
                            AdminSection.BONUSES -> AdminBonusesScreen(bundle)
                            AdminSection.REDEMPTIONS -> AdminRedemptionsScreen(bundle)
                            AdminSection.REFERRALS -> AdminReferralsScreen(bundle)
                        }
                    }
                }
            }
        }
        AdminBottomNav(section, onSelect = { section = it })
    }
    if (notifications) AdminNotificationsDialog(bundle, onClose = { notifications = false })
}

@Composable
private fun AdminDenied(back: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Page_), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(24.dp).shadow(10.dp, RoundedCornerShape(24.dp), spotColor = Brand.copy(alpha = .18f))
                .clip(RoundedCornerShape(24.dp)).background(Color.White)
                .border(1.2.dp, AdminStroke, RoundedCornerShape(24.dp)).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Image(painterResource(R.drawable.admin_ic_lock), "Akses ditolak", Modifier.size(72.dp))
            Text("Akses ditolak", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("Panel Admin hanya untuk administrator PoinTask.", color = PointaskMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            AdminPrimaryButton("Kembali", onClick = back)
        }
    }
}

@Composable
private fun AdminHeader(
    section: AdminSection,
    back: () -> Unit,
    home: () -> Unit,
    settings: () -> Unit,
    notifications: Int,
    onNotifications: () -> Unit,
) {
    if (section == AdminSection.DASHBOARD) {
        Box(
            Modifier.fillMaxWidth().height(78.dp)
                .shadow(14.dp, RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp), spotColor = Color(0xFF00124D).copy(alpha = .55f))
                .clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0B2FA8), Color(0xFF1347E0), Color(0xFF3210A8), Color(0xFF5A13C9)),
                    ),
                ).statusBarsPadding(),
        ) {
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(22.dp)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .18f), Color.Transparent))),
            )
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Color(0xFF35E0FF).copy(alpha = .12f), radius = size.width * .55f, center = Offset(size.width * .12f, size.height * .1f))
                drawCircle(Color(0xFF8B35F0).copy(alpha = .18f), radius = size.width * .35f, center = Offset(size.width * .98f, size.height * .35f))
                for (i in 0..5) {
                    val x = size.width * .62f + i * 18f
                    val h = 16f + i * 10f
                    drawRoundRect(
                        Color(0xFF35E0FF).copy(alpha = .25f + i * .04f),
                        topLeft = Offset(x, size.height - h - 22f),
                        size = androidx.compose.ui.geometry.Size(12f, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f),
                    )
                }
            }
            Image(
                painterResource(R.drawable.dlg_robot), "Robot PoinTask",
                Modifier.align(Alignment.BottomStart).padding(start = 1.dp, bottom = 1.dp).height(52.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            )
            Column(
                Modifier.align(Alignment.TopCenter).padding(top = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painterResource(R.drawable.home_logo), "PoinTask",
                    Modifier.width(126.dp).height(29.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                )
                Box(
                    Modifier.padding(top = 2.dp)
                        .shadow(6.dp, RoundedCornerShape(50), spotColor = Color(0xFF24005F).copy(alpha = .5f))
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFC25BFF), Color(0xFF6B1DE8))))
                        .border(1.dp, AdminOnDark.copy(alpha = .35f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                ) {
                    Text("Panel Admin", color = AdminOnDark, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Row(
                Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(29.dp).shadow(7.dp, CircleShape, spotColor = Color(0xFF00124D).copy(alpha = .55f))
                        .clip(CircleShape).background(AdminOnDark.copy(alpha = .14f))
                        .border(1.dp, AdminOnDark.copy(alpha = .32f), CircleShape)
                        .clickable(onClick = onNotifications),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(R.drawable.prof_bell), "Notifikasi", Modifier.size(18.dp),
                    )
                    if (notifications > 0) Box(
                        Modifier.align(Alignment.TopEnd).size(12.dp).clip(CircleShape)
                            .background(Color(0xFFFF3B4E))
                            .border(1.dp, AdminOnDark, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text(notifications.coerceAtMost(9).toString(), color = AdminOnDark, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold) }
                }
                Box(
                    Modifier.size(29.dp).shadow(7.dp, CircleShape, spotColor = Color(0xFF00124D).copy(alpha = .55f))
                        .clip(CircleShape).background(AdminOnDark.copy(alpha = .14f))
                        .border(1.dp, AdminOnDark.copy(alpha = .32f), CircleShape)
                        .clickable(onClick = settings),
                    contentAlignment = Alignment.Center,
                ) { Image(painterResource(R.drawable.admin_ic_settings), "Pengaturan", Modifier.size(22.dp)) }
            }
            Image(
                painterResource(R.drawable.art_coins), null,
                Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 4.dp).height(17.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            )
        }
        return
    }
    Box(
        Modifier.fillMaxWidth().height(78.dp)
            .shadow(14.dp, RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp), spotColor = Color(0xFF00124D).copy(alpha = .55f))
            .clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF0B2FA8), Color(0xFF1347E0), Color(0xFF3210A8), Color(0xFF5A13C9))),
                RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp),
            ).statusBarsPadding(),
    ) {
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(18.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .16f), Color.Transparent))),
        )
        Column(
            Modifier.align(Alignment.Center).padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painterResource(R.drawable.home_logo), "PoinTask",
                Modifier.width(126.dp).height(29.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            )
            Box(
                Modifier.padding(top = 2.dp)
                    .shadow(5.dp, RoundedCornerShape(50), spotColor = Color(0xFF24005F).copy(alpha = .5f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFC25BFF), Color(0xFF6B1DE8))))
                    .border(1.dp, AdminOnDark.copy(alpha = .35f), RoundedCornerShape(50))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) { Text("Panel Admin", color = AdminOnDark, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold) }
        }
        BackButton(back, Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(38.dp))
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 7.dp).size(38.dp)
                .shadow(6.dp, CircleShape, spotColor = Color(0xFF00124D).copy(alpha = .55f))
                .clip(CircleShape).background(AdminOnDark.copy(alpha = .16f))
                .border(1.dp, AdminOnDark.copy(alpha = .35f), CircleShape).clickable(onClick = home),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(27.dp).clip(CircleShape).background(Color.White.copy(alpha = .94f)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.nav_home), "Dashboard", Modifier.size(21.dp))
            }
        }
    }
}

@Composable
private fun AdminBottomNav(section: AdminSection, onSelect: (AdminSection) -> Unit) {
    val items = listOf(
        Triple(AdminSection.DASHBOARD, "Dashboard", R.drawable.nav_home),
        Triple(AdminSection.USERS, "Pengguna", R.drawable.nav_profil),
        Triple(AdminSection.TASKS, "Task", R.drawable.nav_task),
        Triple(AdminSection.REPORTS, "Laporan", R.drawable.nav_poin),
        Triple(AdminSection.SETTINGS, "Pengaturan", R.drawable.admin_ic_settings),
        Triple(AdminSection.AI_BOTS, "User Ajaib", R.drawable.dlg_robot),
    )
    val selected = when (section) {
        AdminSection.BONUSES, AdminSection.REDEMPTIONS, AdminSection.REFERRALS -> AdminSection.SETTINGS
        else -> section
    }
    Box(
        Modifier.fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp), spotColor = Color(0xFF00124D).copy(alpha = .60f))
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0B2B86), Color(0xFF05175E), Color(0xFF020A31))))
            .border(1.dp, Color(0xFF4F8CFF).copy(alpha = .35f), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
        Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .28f)))
        Row(
            Modifier.widthIn(max = 620.dp).fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (target, label, icon) ->
                val active = target == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .shadow(if (active) 7.dp else 0.dp, RoundedCornerShape(16.dp), spotColor = Color(0xFF0066FF).copy(alpha = .55f))
                        .background(
                            if (active) Brush.verticalGradient(listOf(Color(0xFF43A7FF), Color(0xFF0B6BFF), Color(0xFF0241CF)))
                            else SolidColor(Color.Transparent),
                        )
                        .border(1.dp, if (active) Color.White.copy(alpha = .50f) else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable { onSelect(target) }.padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = if (active) .96f else .90f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(painterResource(icon), label, Modifier.size(18.dp))
                    }
                    Text(label, color = if (active) AdminOnDark else Color(0xFFD9E4FF), fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
    Box(
        modifier.fillMaxWidth()
            .shadow(13.dp, AdminShape, spotColor = Color(0xFF34206B).copy(alpha = .20f), ambientColor = Color(0xFF7B2FF0).copy(alpha = .12f))
            .clip(AdminShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFB9C4EE), Color(0xFF7C8BC9))))
            .border(1.2.dp, AdminStroke, AdminShape)
            .padding(bottom = 2.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(AdminShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color.White, Color(0xFFFDFCFF), Color(0xFFF2F2FF)),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = .95f), AdminShape)
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) { content() }
        Box(
            Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.Transparent))),
        )
    }
}

@Composable
fun AdminSectionTitle(title: String, subtitle: String = "", icon: Int? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Image(painterResource(icon), null, Modifier.size(31.dp))
            Spacer(Modifier.width(7.dp))
        }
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
        Image(
            painterResource(R.drawable.admin_ic_sparkle), null,
            Modifier.size(34.dp).align(Alignment.CenterHorizontally),
        )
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
            .shadow(if (active) 7.dp else 3.dp, shape, spotColor = if (active) Brand.copy(alpha = .45f) else Color.Black.copy(alpha = .12f))
            .clip(shape)
            .background(
                if (active) Brush.verticalGradient(listOf(Color(0xFF4DA8FF), AdminBlue, Color(0xFF3D10B0)))
                else Brush.verticalGradient(listOf(Color.White, Color(0xFFF1F2FB))),
            )
            .border(1.dp, if (active) Color.White.copy(alpha = .55f) else AdminStroke, shape)
            .clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
fun AdminPrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        Modifier
            .shadow(11.dp, shape, spotColor = AdminBlue.copy(alpha = .45f), ambientColor = AdminPurple.copy(alpha = .30f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1E63), Color(0xFF040C2E))))
            .padding(bottom = 3.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().clip(shape)
                .background(
                    if (enabled) Brush.horizontalGradient(listOf(Color(0xFF3D9BFF), AdminBlue, Color(0xFF6E22DA)))
                    else SolidColor(AdminBorder),
                )
                .border(1.dp, Color.White.copy(alpha = .40f), shape)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, color = if (enabled) AdminOnDark else Color(0xFF5A6480), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold) }
    }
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
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) Brand else PointaskMuted, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold) }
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

private fun adminStatIcon(label: String): Int = when {
    label.contains("Referral", true) -> R.drawable.bonus_friends
    label.contains("Check", true) -> R.drawable.home_calendar
    label.contains("Event", true) -> R.drawable.bonus_event
    label.contains("Bonus", true) -> R.drawable.art_gift
    label.contains("Menunggu", true) -> R.drawable.admin_ic_clock
    label.contains("Diproses", true) -> R.drawable.admin_ic_play
    label.contains("Selesai", true) || label.contains("Berhasil", true) -> R.drawable.admin_ic_check
    label.contains("Mencurigakan", true) -> R.drawable.admin_ic_alert
    label.contains("Task", true) -> R.drawable.nav_task
    label.contains("Pengguna", true) -> R.drawable.nav_profil
    label.contains("Poin", true) -> R.drawable.art_coins
    label.contains("Permintaan", true) || label.contains("Penukaran", true) -> R.drawable.admin_ic_download
    else -> R.drawable.admin_ic_chart
}

@Composable
fun AdminStatGrid(stats: List<Triple<String, String, Color>>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth > 620.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            stats.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { (label, value, color) ->
                        val shape = RoundedCornerShape(17.dp)
                        Box(
                            Modifier.weight(1f)
                                .shadow(9.dp, shape, spotColor = color.copy(alpha = .35f), ambientColor = color.copy(alpha = .15f))
                                .clip(shape)
                                .background(Brush.verticalGradient(listOf(color.copy(alpha = .55f), color.copy(alpha = .90f))))
                                .border(1.2.dp, AdminStroke.copy(alpha = .90f), shape)
                                .padding(bottom = 2.dp),
                        ) {
                            Column(
                                Modifier.fillMaxWidth().clip(shape)
                                    .background(Brush.verticalGradient(listOf(Color.White, color.copy(alpha = .18f))))
                                    .border(1.dp, Color.White.copy(alpha = .72f), shape)
                                    .padding(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(painterResource(adminStatIcon(label)), null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(value, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                Text(label, color = PointaskMuted, fontSize = 8.sp, maxLines = 2)
                            }
                            Box(
                                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(12.dp)
                                    .clip(RoundedCornerShape(topStart = 17.dp, topEnd = 17.dp))
                                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .45f), Color.Transparent))),
                            )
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
            .border(1.2.dp, AdminStroke, RoundedCornerShape(15.dp))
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
    val tasks = bundle.tasks
    val now = System.currentTimeMillis()
    val range = if (period == 30 || period == 90) period else 7
    val startMs = now - range * 86_400_000L
    val previousStart = startMs - range * 86_400_000L
    fun sumRange(start: Long, end: Long, pick: (AdminTransaction) -> Long): Long =
        bundle.transactions.filter { it.at in start..end }.sumOf(pick)
    fun growth(current: Long, previous: Long): String {
        if (previous <= 0L) return if (current > 0L) "+100%" else "+0%"
        val pct = (current - previous) * 100.0 / previous
        return (if (pct >= 0) "+" else "") + String.format(Locale.US, "%.1f", pct) + "%"
    }
    val newUsers = users.count { it.createdAt in startMs..now }
    val prevUsers = users.count { it.createdAt in previousStart until startMs }
    val newTasks = tasks.count { it.createdAt in startMs..now }
    val prevTasks = tasks.count { it.createdAt in previousStart until startMs }
    val bonusNow = sumRange(startMs, now) { if (it.points > 0 && it.type != "task" && it.type != "admin") it.points else 0L }
    val bonusPrev = sumRange(previousStart, startMs - 1) { if (it.points > 0 && it.type != "task" && it.type != "admin") it.points else 0L }
    val pointsNow = sumRange(startMs, now) { if (it.points > 0) it.points else 0L }
    val pointsPrev = sumRange(previousStart, startMs - 1) { if (it.points > 0) it.points else 0L }
    val totalPoints = users.sumOf { it.points }
    val kpis = listOf(
        AdminKpi("Total Pengguna", Rewards.formatPoints(users.size.toLong()), growth(newUsers.toLong(), prevUsers.toLong()), Color(0xFF0A5BFF), Color(0xFF062DAA), R.drawable.nav_profil),
        AdminKpi("Total Task", tasks.size.toString(), growth(newTasks.toLong(), prevTasks.toLong()), Color(0xFF15B94A), Color(0xFF087A35), R.drawable.nav_task),
        AdminKpi("Total Bonus", Rewards.formatPoints(bundle.totals.bonus), growth(bonusNow, bonusPrev), Color(0xFFFFB21C), Color(0xFFE77800), R.drawable.nav_bonus),
        AdminKpi("Total Poin Beredar", Rewards.formatPoints(totalPoints), growth(pointsNow, pointsPrev), Color(0xFF8B1FFF), Color(0xFF5B10C9), R.drawable.art_coins),
    )
    val dates = (0 until range).map { offset ->
        val at = startMs + offset * 86_400_000L
        at to SimpleDateFormat("EEE", Locale("id", "ID")).format(Date(at)).take(3)
    }
    val userMap = users.groupBy { Rewards.wibDate(it.createdAt) }.mapValues { it.value.size.toLong() }
    val pointMap = bundle.transactions.filter { it.points > 0 }.groupBy { Rewards.wibDate(it.at) }
        .mapValues { entry -> entry.value.sumOf { it.points } }
    val userSeries = dates.map { (at, _) -> (userMap[Rewards.wibDate(at)] ?: 0L).toFloat() }
    val pointSeries = dates.map { (at, _) -> (pointMap[Rewards.wibDate(at)] ?: 0L).toFloat() }
    val labels = dates.map { it.second }
    val feed = buildList {
        users.sortedByDescending { it.createdAt }.take(2).forEach {
            add(AdminFeed("Pengguna baru mendaftar", it.createdAt, "+0", true, R.drawable.nav_profil))
        }
        bundle.transactions.sortedByDescending { it.at }.take(12).forEach { tx ->
            val title = when (tx.type) {
                "task" -> "Tugas diselesaikan oleh ${tx.userName.ifBlank { "pengguna" }}"
                "checkin", "bonus" -> "Bonus harian diklaim oleh ${tx.userName.ifBlank { "pengguna" }}"
                "referral" -> "Referral baru dari ${tx.userName.ifBlank { "pengguna" }}"
                "redeem", "payout" -> "Penukaran poin oleh ${tx.userName.ifBlank { "pengguna" }}"
                else -> "${tx.type.replaceFirstChar { it.uppercase() }} oleh ${tx.userName.ifBlank { "pengguna" }}"
            }
            val icon = when (tx.type) {
                "task" -> R.drawable.task_survey
                "checkin", "bonus" -> R.drawable.nav_bonus
                "referral" -> R.drawable.bonus_friends
                else -> R.drawable.art_coins
            }
            add(AdminFeed(title, tx.at, if (tx.points >= 0) "+${Rewards.formatPoints(tx.points)}" else Rewards.formatPoints(tx.points), tx.points >= 0, icon))
        }
        bundle.redemptions.take(4).forEach { redemption ->
            add(AdminFeed("Penukaran poin ke ${redemption.method.ifBlank { "DANA" }}", redemption.at, "-${Rewards.formatPoints(redemption.points)}", false, R.drawable.art_coins))
        }
        bundle.referrals.take(4).forEach { referral ->
            add(AdminFeed("Referral baru dari ${referral.inviteeName.ifBlank { "pengguna" }}", referral.joinedAt, if (referral.bonus > 0) "+${Rewards.formatPoints(referral.bonus)}" else "+0", referral.bonus > 0, R.drawable.bonus_friends))
        }
    }.filter { it.at > 0 }.sortedByDescending { it.at }.take(5)
    LazyColumn(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF071D86), Color(0xFF0B2CB8), Color(0xFF2A0B7A))),
        ).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp),
    ) {
        item { AdminWelcomeBanner() }
        item { AdminKpiGrid(kpis) }
        item {
            AdminDashboardCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.admin_ic_chart), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Grafik Pengguna & Poin", Modifier.weight(1f), color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    AdminPeriodTabs(range, onPeriod)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    AdminLegend(AdminBlue, "Pengguna")
                    Spacer(Modifier.width(16.dp))
                    AdminLegend(AdminPurple, "Poin")
                }
                AdminDualLineChart(userSeries, pointSeries, labels, AdminBlue, AdminPurple)
            }
        }
        item { AdminActivityCard(feed) { go(AdminSection.REPORTS) } }
        item {
            AdminDashboardCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.admin_ic_bolt), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Pengelolaan Cepat", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    AdminQuickAction("Tambah Task", R.drawable.nav_task, Color(0xFF5B8DEF), Color(0xFFE8F0FF)) { go(AdminSection.TASKS) }
                    AdminQuickAction("Atur Bonus", R.drawable.nav_bonus, Color(0xFF35B96B), Color(0xFFE4FBEC)) { go(AdminSection.BONUSES) }
                    AdminQuickAction("Buat Event", R.drawable.bonus_event, Color(0xFFF09A45), Color(0xFFFFF0DF)) { go(AdminSection.BONUSES) }
                    AdminQuickAction("Pengaturan Aplikasi", R.drawable.admin_ic_settings, Color(0xFFA34BEA), Color(0xFFF4E5FF)) { go(AdminSection.SETTINGS) }
                }
            }
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}

private data class AdminKpi(
    val label: String,
    val value: String,
    val growth: String,
    val startColor: Color,
    val endColor: Color,
    val icon: Int,
)

private data class AdminFeed(
    val title: String,
    val at: Long,
    val amount: String,
    val positive: Boolean,
    val icon: Int,
)

@Composable
private fun AdminWelcomeBanner() {
    Box(
        Modifier.fillMaxWidth().height(46.dp)
            .shadow(9.dp, RoundedCornerShape(20.dp), spotColor = Color(0xFF00124D).copy(alpha = .55f))
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0A4FE3), Color(0xFF0735A9), Color(0xFF2910A5))))
            .border(1.dp, Color(0xFF4BB8FF).copy(alpha = .45f), RoundedCornerShape(20.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color(0xFF35E0FF).copy(alpha = .13f), radius = size.width * .3f, center = Offset(size.width * .9f, size.height * .1f))
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Selamat Datang, Admin!", color = AdminOnDark, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text("Kelola PoinTask dengan mudah dan profesional.", color = AdminOnDark.copy(alpha = .92f), fontSize = 7.5.sp)
        }
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Image(painterResource(R.drawable.art_coins), null, Modifier.height(29.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
            Canvas(Modifier.width(48.dp).height(38.dp)) {
                for (i in 0..5) {
                    val h = 10f + i * 5f
                    drawRoundRect(
                        Color(0xFF35E0FF).copy(alpha = .62f + i * .05f),
                        topLeft = Offset(i * 8f, size.height - h - 4f),
                        size = androidx.compose.ui.geometry.Size(5f, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f),
                    )
                }
                drawLine(Color(0xFF5CFFE8), Offset(35f, 10f), Offset(45f, 5f), 2.5f)
                drawLine(Color(0xFF5CFFE8), Offset(45f, 5f), Offset(42f, 13f), 2.5f)
            }
        }
    }
}

@Composable
private fun AdminKpiGrid(items: List<AdminKpi>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { kpi -> AdminKpiCard(kpi, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AdminKpiCard(kpi: AdminKpi, modifier: Modifier = Modifier) {
    Row(
        modifier.height(70.dp)
            .shadow(8.dp, RoundedCornerShape(14.dp), spotColor = kpi.endColor.copy(alpha = .55f))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(kpi.startColor, kpi.endColor)))
            .border(1.dp, AdminOnDark.copy(alpha = .32f), RoundedCornerShape(14.dp))
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painterResource(kpi.icon), null,
            Modifier.width(38.dp).fillMaxHeight().padding(1.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        )
        Column(Modifier.padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(kpi.label, color = AdminOnDark.copy(alpha = .95f), fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(kpi.value, color = AdminOnDark, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.admin_ic_trend_up), null, Modifier.size(11.dp))
                Spacer(Modifier.width(2.dp))
                Text(kpi.growth, color = Color(0xFF8DFFA8), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun AdminPeriodTabs(period: Int, onPeriod: (Int) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF2F3F8)).padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(7, 30, 90).forEach { value ->
            val active = period == value
            Box(
                Modifier.clip(RoundedCornerShape(11.dp))
                    .background(if (active) SolidColor(AdminBlue) else SolidColor(Color.Transparent))
                    .clickable { onPeriod(value) }.padding(horizontal = 5.dp, vertical = 3.dp),
            ) { Text("$value Hari", color = if (active) AdminOnDark else Ink, fontSize = 7.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun AdminLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, color = Ink, fontSize = 7.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AdminDualLineChart(users: List<Float>, points: List<Float>, labels: List<String>, userColor: Color, pointColor: Color) {
    val max = (users + points).maxOrNull()?.coerceAtLeast(1f) ?: 1f
    val top = if (max <= 10f) 10f else (max * 1.2f)
    Row(Modifier.fillMaxWidth()) {
        Column(
            Modifier.width(25.dp).height(78.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            (4 downTo 0).forEach { i ->
                Text(compactAdminNumber(top * i / 4f), color = PointaskMuted, fontSize = 6.sp, modifier = Modifier.padding(end = 4.dp))
            }
        }
        Canvas(Modifier.weight(1f).height(78.dp)) {
            val grid = size.height - 8f
            for (i in 0..4) {
                val y = i * grid / 4f
                drawLine(Ink.copy(alpha = .10f), Offset(0f, y), Offset(size.width, y), 1f)
            }
            fun drawSeries(values: List<Float>, color: Color) {
                if (values.isEmpty()) return
                val step = if (values.size > 1) size.width / (values.size - 1) else size.width
                fun y(value: Float) = grid - (value / top) * grid
                val line = Path()
                values.forEachIndexed { index, value ->
                    val x = index * step
                    if (index == 0) line.moveTo(x, y(value)) else line.lineTo(x, y(value))
                }
                val area = Path().apply {
                    addPath(line)
                    lineTo(size.width, grid)
                    lineTo(0f, grid)
                    close()
                }
                drawPath(area, color.copy(alpha = .14f))
                drawPath(line, color, style = Stroke(2f))
                values.forEachIndexed { index, value ->
                    drawCircle(Color.White, 3.5f, Offset(index * step, y(value)))
                    drawCircle(color, 2.5f, Offset(index * step, y(value)))
                }
            }
            drawSeries(users, userColor)
            drawSeries(points, pointColor)
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 25.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEach { Text(it, color = PointaskMuted, fontSize = 7.sp) }
    }
}

private fun compactAdminNumber(value: Float): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format(Locale.US, "%.0fK", value / 1_000f)
    else -> value.toInt().toString()
}

@Composable
private fun AdminDashboardCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth()
            .shadow(10.dp, shape, spotColor = Color(0xFF00124D).copy(alpha = .38f), ambientColor = Color(0xFF2B5BC7).copy(alpha = .16f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFC5CFF2), Color(0xFF8793CE))))
            .border(1.2.dp, AdminStroke, shape)
            .padding(bottom = 2.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(shape)
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFDFCFF), Color(0xFFF2F3FF))))
                .border(1.dp, Color.White.copy(alpha = .95f), shape)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) { content() }
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(15.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .50f), Color.Transparent))),
        )
    }
}

@Composable
private fun AdminActivityCard(feed: List<AdminFeed>, onAll: () -> Unit) {
    AdminDashboardCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.admin_ic_clock), null, Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text("Aktivitas Terbaru", Modifier.weight(1f), color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            Row(
                Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onAll).padding(horizontal = 5.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Lihat Semua", color = AdminBlue, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(2.dp))
                Image(painterResource(R.drawable.admin_ic_arrow_right), null, Modifier.size(10.dp))
            }
        }
        if (feed.isEmpty()) {
            Text("Belum ada aktivitas.", color = PointaskMuted, fontSize = 10.sp)
        } else {
            feed.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(item.icon), null, Modifier.size(23.dp))
                    Text(item.title, Modifier.weight(1f).padding(horizontal = 5.dp), color = Ink, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(relativeAdminTime(item.at), color = PointaskMuted, fontSize = 6.5.sp)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(9.dp))
                            .background(if (item.positive) Color(0xFFDDFBE8) else Color(0xFFFFE1E1))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(item.amount, color = if (item.positive) Color(0xFF0B9B4B) else Color(0xFFD63737), fontSize = 7.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

private fun relativeAdminTime(at: Long): String {
    if (at <= 0L) return "-"
    val diff = (System.currentTimeMillis() - at).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "${diff / 1000}s lalu"
        diff < 3_600_000L -> "${diff / 60_000L} menit lalu"
        diff < 86_400_000L -> "${diff / 3_600_000L} jam lalu"
        else -> "${diff / 86_400_000L} hari lalu"
    }
}

@Composable
private fun RowScope.AdminQuickAction(label: String, icon: Int?, color: Color, tint: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.weight(1f)
            .shadow(8.dp, shape, spotColor = color.copy(alpha = .32f), ambientColor = color.copy(alpha = .12f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(color.copy(alpha = .45f), color.copy(alpha = .85f))))
            .border(1.2.dp, AdminStroke.copy(alpha = .90f), shape)
            .padding(bottom = 2.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(shape)
                .background(Brush.verticalGradient(listOf(Color.White, tint)))
                .border(1.dp, Color.White.copy(alpha = .90f), shape)
                .clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Image(painterResource(icon ?: R.drawable.admin_ic_settings), null, Modifier.size(30.dp))
            Text(label, color = color, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, lineHeight = 9.5.sp)
        }
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(10.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .50f), Color.Transparent))),
        )
    }
}

@Composable
private fun AdminNotificationsDialog(bundle: AdminBundle?, onClose: () -> Unit) {
    val pending = bundle?.redemptions?.count { it.status == "pending" } ?: 0
    val newUsers = bundle?.users?.count { it.createdAt >= System.currentTimeMillis() - 86_400_000L } ?: 0
    PointaskDialog(
        title = "Notifikasi Admin",
        confirmText = "Mengerti",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = null,
    ) {
        AdminNotificationLine(R.drawable.art_coins, "$pending permintaan penukaran menunggu persetujuan.")
        AdminNotificationLine(R.drawable.nav_profil, "$newUsers pengguna baru dalam 24 jam terakhir.")
        AdminNotificationLine(R.drawable.nav_task, "${bundle?.tasks?.count { it.active } ?: 0} task aktif saat ini.")
        AdminNotificationLine(R.drawable.admin_ic_alert, "${bundle?.logs?.count { it.action.contains("Hapus", true) } ?: 0} tindakan hapus tercatat.")
    }
}

@Composable
private fun AdminNotificationLine(icon: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(painterResource(icon), null, Modifier.size(24.dp))
        Text(text, color = Ink, fontSize = 11.sp)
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
fun rememberAdminBundle(refreshKey: Int = 0): AdminBundle? {
    var usersSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var tasksSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var logsSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var redemptionsSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var referralsSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var categoriesSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    var configSnap by remember { mutableStateOf<DataSnapshot?>(null) }
    DisposableEffect(refreshKey) {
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
