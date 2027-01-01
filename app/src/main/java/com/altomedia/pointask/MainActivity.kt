package com.altomedia.pointask

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(clear), SystemBarStyle.light(clear, clear))
        Thread { com.google.android.gms.ads.MobileAds.initialize(applicationContext) }.start()
        AppInstallStore.schedule(applicationContext)
        Rewards.startClock()
        setContent { Responsive { PoinTaskApp() } }
    }
}

@Composable
fun PoinTaskApp() {
    var splash by rememberSaveable { mutableStateOf(true) }
    // Splash tetap tampil, tetapi tidak menahan aplikasi lebih lama dari yang dibutuhkan.
    LaunchedEffect(Unit) { delay(1200); splash = false }
    val user = rememberUser()
    val accountStatus = rememberAccountStatus(user?.uid)
    val config = AppConfig.current
    val adminAccess = rememberAdminAccess(user?.uid)
    if (user != null) {
        LeaderboardSync(user)
        ReferralSync(user)
        LaunchedEffect(user.uid) { AppConfig.start(); UserStore.ensure(user) }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Brand,
            onPrimary = Color.White,
            background = Page_,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
        ),
        typography = AppTypography,
    ) {
        if (!splash) UpdatePopup()
        when {
            splash -> SplashScreen(1100)
            user == null -> LoginScreen()
            config.maintenance && !adminAccess -> MaintenanceScreen()
            accountStatus == "blocked" || accountStatus == "deleted" || accountStatus == "inactive" -> AccountBlockedScreen(accountStatus)
            else -> {
                Main()
                BonusClaimHost(user?.uid)
            }
        }
    }
}

@Composable
private fun rememberAdminAccess(uid: String?): Boolean {
    var admin by remember(uid) { mutableStateOf(FirebaseAuth.getInstance().currentUser?.email == ADMIN_EMAIL) }
    LaunchedEffect(uid) {
        if (uid == null) return@LaunchedEffect
        FirebaseDatabase.getInstance().getReference("admins/$uid").get()
            .addOnSuccessListener { admin = it.value == true }
    }
    return admin
}

@Composable
private fun MaintenanceScreen() {
    Box(Modifier.fillMaxSize().background(Page_).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("🛠️", fontSize = 52.sp)
            Text("Sedang Maintenance", color = Ink, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
            Text("PoinTask sedang diperbarui. Silakan kembali beberapa saat lagi.", color = PointaskMuted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Button(onClick = { FirebaseAuth.getInstance().signOut() }) { Text("Keluar") }
        }
    }
}

@Composable
private fun rememberAccountStatus(uid: String?): String {
    var status by remember(uid) { mutableStateOf("active") }
    DisposableEffect(uid) {
        if (uid == null) return@DisposableEffect onDispose { }
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/adminStatus")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                status = snapshot.getValue(String::class.java).orEmpty().ifBlank { "active" }
            }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    return status
}

@Composable
private fun AccountBlockedScreen(status: String) {
    Box(Modifier.fillMaxSize().background(Page_).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("🔒", fontSize = 52.sp)
            Text("Akun tidak aktif", color = Ink, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
            Text(
                if (status == "blocked") "Akun Anda diblokir oleh administrator. Hubungi support untuk informasi lebih lanjut."
                else "Akun Anda sedang dinonaktifkan atau telah dihapus. Hubungi administrator PoinTask.",
                color = PointaskMuted, fontSize = 12.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Button(onClick = { FirebaseAuth.getInstance().signOut() }) { Text("Keluar") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Main() {
    var tab by rememberSaveable { mutableStateOf(Menu.HOME) }
    var sub by rememberSaveable { mutableStateOf<Sub?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var adminOpen by rememberSaveable { mutableStateOf(false) }
    val pullState = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()
    BackHandler(sub != null || tab != Menu.HOME) { if (sub != null) sub = null else tab = Menu.HOME }
    if (adminOpen) {
        AdminPanel(back = { adminOpen = false })
        return
    }

    Scaffold(
        containerColor = Page_,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                Box(Modifier.widthIn(max = 600.dp)) { BottomMenu(tab) { tab = it; sub = null } }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), Alignment.TopCenter) {
            key(tab, sub) {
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
                            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
                        )
                    },
                ) {
                    key(refreshKey) {
                        Column(Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState())) {
                            Screen(tab, sub, open = { sub = it }, go = { tab = it; sub = null }, back = { sub = null }, openAdmin = { adminOpen = true })
                        }
                    }
                }
            }
        }
    }
}
