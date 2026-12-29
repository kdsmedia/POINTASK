package com.altomedia.pointask

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PoinTaskApp() }
    }
}

@Composable
fun PoinTaskApp() {
    val colors = if (isSystemInDarkTheme())
        darkColorScheme(primary = Color(0xFFB3AAFF), background = Color(0xFF15122B))
    else lightColorScheme(primary = Color(0xFF4B3FD6), background = Color(0xFFF2F3FB))
    var current by rememberSaveable { mutableStateOf(Menu.HOME) }

    val user = rememberUser()

    MaterialTheme(colorScheme = colors) {
        if (user == null) {
            Surface(Modifier.fillMaxSize()) {
                Column(
                    Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("PoinTask", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Complete Tasks. Earn Points.")
                    ProfileScreen()
                }
            }
        } else Scaffold(bottomBar = {
            NavigationBar {
                Menu.entries.forEach { menu ->
                    NavigationBarItem(
                        selected = menu == current,
                        onClick = { current = menu },
                        icon = { Icon3D(menu, Modifier.size(if (menu == current) 38.dp else 32.dp)) },
                        label = { Text(menu.label, maxLines = 1) },
                    )
                }
            }
        }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad), Alignment.TopCenter) {
                LazyColumn(
                    Modifier.widthIn(max = 600.dp).fillMaxSize(),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item { Text(current.label, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
                    item { Screen(current) }
                }
            }
        }
    }
}

@Composable
private fun Screen(menu: Menu) = Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    when (menu) {
        Menu.HOME -> {
            Info("Saldo poin", "0 poin\n" + usd(0))
            Info("Selamat datang di PoinTask", "Complete Tasks. Earn Points.")
        }
        Menu.BONUS -> {
            Info("Check-in harian", "${PointRules.DAILY_CHECKIN} poin per hari, reset 00.00 WIB.")
            Info("Referral", "${PointRules.REFERRAL_BONUS} poin per teman, maksimal ${PointRules.MAX_REFERRALS} teman.")
            Info("Belum aktif", "Check-in dan referral belum tersedia di versi ini.")
        }
        Menu.TASK -> Info("Belum ada tugas", "Tugas dari admin akan tampil di sini.")
        Menu.POIN -> {
            Info("Saldo tersedia", "0 poin\n" + usd(0))
            Info("Konversi", "10.000 poin = 1 USD")
            Info("Minimum penukaran", "10.000 poin")
        }
        Menu.PROFIL -> ProfileScreen()
    }
}

private fun usd(points: Long) = String.format(Locale("id", "ID"), "US$ %.2f", PointRules.toUsd(points))

@Composable
private fun Info(title: String, body: String) = ElevatedCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}
