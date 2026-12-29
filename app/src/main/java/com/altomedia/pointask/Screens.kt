package com.altomedia.pointask

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

enum class Sub(val title: String) { CHECKIN("Check-in Harian"), REFERRAL("Referral"), REDEEM("Penukaran") }

@Composable
fun Screen(tab: Menu, sub: Sub?, open: (Sub) -> Unit, go: (Menu) -> Unit, back: () -> Unit) {
    if (sub != null) Header(sub.title, back)
    else when (tab) {
        Menu.HOME -> Unit
        Menu.BONUS -> Header("Bonus")
        Menu.TASK -> Header("Daftar Tugas")
        Menu.POIN -> Header("Dompet")
        Menu.PROFIL -> Header("Profil")
    }
    if (sub == null && tab == Menu.HOME) Welcome(menu = { go(Menu.PROFIL) })
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp)) {
        when {
            sub == Sub.CHECKIN -> WhiteCard {
                Art(R.drawable.art_calendar, 150.dp)
                Headline("Check-in Harian", "+ ${PointRules.DAILY_CHECKIN} poin setiap hari")
                Text("Segera hadir", color = Brand, fontWeight = FontWeight.Bold)
            }
            sub == Sub.REFERRAL -> WhiteCard {
                Art(R.drawable.art_gifts, 200.dp)
                Headline("Undang Teman\nDapatkan ${PointRules.REFERRAL_BONUS} Poin",
                    "untuk setiap teman yang bergabung, maksimal ${PointRules.MAX_REFERRALS} teman.")
                Text("Link referral segera hadir", color = Brand, fontWeight = FontWeight.Bold)
            }
            sub == Sub.REDEEM -> WhiteCard {
                Art(R.drawable.art_prize, 210.dp)
                Headline("Tukar Poin Anda", "Minimum 10.000 poin (setara 1 USD).")
                Text("Penukaran segera hadir", color = Brand, fontWeight = FontWeight.Bold)
            }
            tab == Menu.HOME -> {
                Balance()
                WhiteCard {
                    Row(Modifier.fillMaxWidth()) {
                        Tile(G.TUGAS, "Tugas") { go(Menu.TASK) }
                        Tile(G.CHECKIN, "Check-in") { open(Sub.CHECKIN) }
                        Tile(G.REFERRAL, "Referral") { open(Sub.REFERRAL) }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Tile(G.DOMPET, "Dompet") { go(Menu.POIN) }
                        Tile(G.TUKAR, "Penukaran") { open(Sub.REDEEM) }
                        Tile(G.LAIN, "Lainnya") { go(Menu.PROFIL) }
                    }
                }
                Text("Tugas Populer", color = Ink, fontWeight = FontWeight.Bold)
                NoTask()
            }
            tab == Menu.BONUS -> {
                Entry(G.CHECKIN, "Check-in Harian", "${PointRules.DAILY_CHECKIN} poin per hari") { open(Sub.CHECKIN) }
                Entry(G.REFERRAL, "Referral", "${PointRules.REFERRAL_BONUS} poin per teman") { open(Sub.REFERRAL) }
            }
            tab == Menu.TASK -> NoTask()
            tab == Menu.POIN -> {
                Balance()
                WhiteCard { Headline("Riwayat Saldo", "Belum ada transaksi.") }
                Entry(G.TUKAR, "Penukaran", "Tukar poin dengan hadiah") { open(Sub.REDEEM) }
            }
            else -> WhiteCard { ProfileScreen() }
        }
    }
}

@Composable
private fun Welcome(menu: () -> Unit) {
    val user = rememberUser()
    var notice by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(Hero, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
        .statusBarsPadding().padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton(menu) { Text("☰", color = Color.White, fontSize = 26.sp) }
            TextButton({ notice = true }) { Text("🔔", fontSize = 22.sp) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(user?.photoUrl, "Foto profil", Modifier.size(62.dp).clip(CircleShape).background(Color.White))
            Column(Modifier.padding(start = 14.dp)) {
                Text("Selamat Datang,", color = Color.White, fontSize = 13.sp)
                Text(user?.displayName ?: "Pengguna", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (notice) AlertDialog(onDismissRequest = { notice = false }, title = { Text("Notifikasi") },
        text = { Text("Belum ada notifikasi.") }, confirmButton = { TextButton({ notice = false }) { Text("Tutup") } })
}

@Composable
private fun Balance() = Row(
    Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(20.dp)).background(Hero, RoundedCornerShape(20.dp)).padding(22.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text("Saldo Poin", color = Color.White)
        Text("0", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
    }
    Text("📈", fontSize = 44.sp)
}

@Composable
private fun RowScope.Tile(icon: G, label: String, onClick: () -> Unit) = Column(
    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Icon3D(icon, Modifier.size(58.dp))
    Text(label, Modifier.padding(top = 6.dp), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Entry(icon: G, title: String, body: String, onClick: () -> Unit) = WhiteCard {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon3D(icon, Modifier.size(52.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.Bold)
            Text(body, color = Ink, fontSize = 13.sp)
        }
        Button(onClick) { Text("Buka") }
    }
}

@Composable
private fun NoTask() = WhiteCard { Headline("Belum ada tugas", "Tugas dari admin akan tampil di sini.") }
