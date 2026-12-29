package com.altomedia.pointask

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.database.*

private val Round = RoundedCornerShape(22.dp)

@Composable
private fun Bold(text: String, size: Int = 15, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
private fun Pill(text: String, color: Color, content: Color = Color.White, onClick: () -> Unit) =
    Box(
        Modifier.clip(CircleShape).background(color).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) { Text(text, color = content, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1) }

@Composable
private fun latestTasks(): List<Task> {
    var tasks by remember { mutableStateOf(emptyList<Task>()) }
    DisposableEffect(Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("tasks")
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                tasks = s.children.filter { it.child("active").value == true }.map {
                    fun text(k: String) = it.child(k).value?.toString().orEmpty()
                    Task(text("title"), text("desc"), text("category"), (it.child("points").value as? Long) ?: 0, text("url"))
                }.takeLast(2)
            }
            override fun onCancelled(e: DatabaseError) { tasks = emptyList() }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    return tasks
}

@Composable
fun HomeScreen(go: (Menu) -> Unit, open: (Sub) -> Unit) {
    val user = rememberUser()
    val tasks = latestTasks()
    var notice by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.home_logo), "PoinTask", Modifier.weight(1f).padding(end = 24.dp))
            Box(Modifier.size(36.dp).clickable { notice = true }, Alignment.Center) { Text("🔔", fontSize = 20.sp) }
            Box(Modifier.size(36.dp).clickable { go(Menu.PROFIL) }, Alignment.Center) {
                Text("⚙", fontSize = 22.sp, color = Color.White)
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .14f), Round).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(user?.photoUrl, "Foto profil", Modifier.size(54.dp).clip(CircleShape).background(Gold).padding(2.dp).clip(CircleShape))
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(user?.displayName ?: "Pengguna", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Selamat datang di PoinTask!", color = Color.White, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Bold("Saldo Poin", 11, Color.White)
                Bold("0", 26, Color.White)
                Pill("Lihat Detail ›", Gold, Ink) { go(Menu.POIN) }
            }
        }
    }
    Column(Modifier.padding(8.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp)) {
            listOf<Triple<Int, String, () -> Unit>>(
                Triple(R.drawable.home_tile_task, "Tugas") { go(Menu.TASK) },
                Triple(R.drawable.home_tile_bonus, "Bonus") { go(Menu.BONUS) },
                Triple(R.drawable.home_tile_checkin, "Check-in") { open(Sub.CHECKIN) },
                Triple(R.drawable.home_tile_referral, "Referral") { open(Sub.REFERRAL) },
                Triple(R.drawable.home_tile_wallet, "Dompet") { go(Menu.POIN) },
            ).forEach { (art, label, action) ->
                Image(painterResource(art), label, Modifier.weight(1f).height(56.dp).clickable(onClick = action), contentScale = ContentScale.Fit)
            }
        }
        WhiteCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Bold("⚡ Tugas Terbaru", 16) }
                Pill("Lihat Semua ›", Brand) { go(Menu.TASK) }
            }
            if (tasks.isEmpty()) Text("Belum ada tugas.", color = Ink, fontSize = 12.sp)
            tasks.forEach { task ->
                Row(Modifier.fillMaxWidth().background(Page_, RoundedCornerShape(14.dp)).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(when (task.category) {
                        "video" -> R.drawable.task_video
                        "survey" -> R.drawable.task_survey
                        "game" -> R.drawable.task_game
                        "share" -> R.drawable.task_share
                        else -> R.drawable.task_event
                    }), null, Modifier.size(44.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Bold(task.title, 13)
                        Text(task.desc, color = Ink, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Bold("🪙 +${task.points} Poin", 11, Brand)
                        Pill("Kerjakan ▶", Brand) { go(Menu.TASK) }
                    }
                }
            }
        }
        AdBanner()
        Row(Modifier.fillMaxWidth().background(Hero, Round).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.home_gift), null, Modifier.weight(.8f).height(62.dp), contentScale = ContentScale.Fit)
            Column(Modifier.weight(1.4f), horizontalAlignment = Alignment.CenterHorizontally) {
                Bold("Check-in Harian!", 16, Color.White)
                Bold("${PointRules.DAILY_CHECKIN} Poin setiap hari", 12, Gold)
                Pill("Check-in Sekarang ›", Gold, Ink) { open(Sub.CHECKIN) }
            }
            Image(painterResource(R.drawable.home_calendar), null, Modifier.weight(.4f).height(62.dp), contentScale = ContentScale.Fit)
        }
        WhiteCard {
            Box(Modifier.fillMaxWidth()) { Bold("🏆 Event & Promo", 14) }
            Row(Modifier.fillMaxWidth().background(Hero, RoundedCornerShape(14.dp)).padding(7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.art_crown), null, Modifier.weight(.6f).height(56.dp), contentScale = ContentScale.Fit)
                Column(Modifier.weight(1.6f).padding(horizontal = 6.dp)) {
                    Bold("Bonus Referral", 15, Gold)
                    Text("Ajak teman, ${PointRules.REFERRAL_BONUS} poin per teman.", color = Color.White, fontSize = 11.sp)
                    Pill("Ajak Sekarang ›", Violet) { open(Sub.REFERRAL) }
                }
                Image(painterResource(R.drawable.art_gifts2), null, Modifier.weight(1f).height(56.dp), contentScale = ContentScale.Fit)
            }
        }
    }
    if (notice) PointaskDialog(
        title = "Notifikasi",
        confirmText = "Mengerti",
        onConfirm = { notice = false },
        onDismiss = { notice = false },
        cancelText = null,
    ) { Text("Belum ada notifikasi.") }
}
