package com.altomedia.pointask

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
    if (user != null) {
        LeaderboardSync(user)
        ReferralSync(user)
        LaunchedEffect(user.uid) { UserStore.ensure(user) }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Brand, background = Page_, surface = Color.White)) {
        if (!splash) UpdatePopup()
        when {
            splash -> SplashScreen(1100)
            user == null -> LoginScreen()
            else -> Main()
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
