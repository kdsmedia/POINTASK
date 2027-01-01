package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.*

private val Round = RoundedCornerShape(22.dp)

@Composable
private fun Bold(text: String, size: Int = 15, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
private fun Pill(text: String, color: Color, content: Color = Color.White, onClick: () -> Unit) =
    Box(
        Modifier.shadow(8.dp, CircleShape, spotColor = color.copy(alpha = .7f), ambientColor = color.copy(alpha = .35f))
            .clip(CircleShape).background(color).border(1.dp, Color.White.copy(alpha = .3f), CircleShape)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
    ) { Text(text, color = content, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1) }

@Composable
private fun latestTasks(): List<Task> {
    var tasks by remember { mutableStateOf(listOf(defaultVideoTask)) }
    DisposableEffect(Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("tasks")
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val now = System.currentTimeMillis()
                val latest = ArrayDeque<Task>(2)
                for (child in s.children) {
                    val task = child.toTask()
                    val scheduled = (task.startAt <= 0L || now >= task.startAt) &&
                        (task.endAt <= 0L || now <= task.endAt)
                    if (child.child("active").value == true && scheduled) {
                        if (latest.size == 2) latest.removeFirst()
                        latest.addLast(task)
                    }
                }
                tasks = (listOf(defaultVideoTask) + latest).distinctBy { it.id }.take(2)
            }
            override fun onCancelled(e: DatabaseError) { tasks = listOf(defaultVideoTask) }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    return tasks
}

@Composable
fun HomeScreen(go: (Menu) -> Unit, open: (Sub) -> Unit) {
    val user = rememberUser()
    val vipLevel = rememberVipLevel(user?.uid)
    val tasks = latestTasks()
    val rewardState = rememberRewardState(user?.uid)
    val notifications = rememberUserNotifications(user?.uid)
    var notificationsOpen by remember { mutableStateOf(false) }
    val config = AppConfig.current

    Column(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.home_logo), "PoinTask", Modifier.weight(1f).padding(end = 24.dp))
            Box(Modifier.size(36.dp).clickable { notificationsOpen = true }, Alignment.Center) {
                Image(painterResource(R.drawable.prof_bell), "Notifikasi", Modifier.size(26.dp))
                if (notifications.any { !it.read }) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(10.dp)
                        .clip(CircleShape).background(Color(0xFFE53935)).border(1.dp, Color.White, CircleShape),
                )
            }
            Box(Modifier.size(36.dp).clickable { open(Sub.RANKING) }, Alignment.Center) {
                Text("🏆", fontSize = 20.sp)
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .14f), Round).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            VipPhotoFrame(user?.photoUrl, vipLevel, 72.dp)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(user?.displayName ?: "Pengguna", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Selamat datang di PoinTask!", color = Color.White, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Bold("Saldo Poin", 11, Color.White)
                Bold(Rewards.formatPoints(rewardState.points), 26, Color.White)
                Pill("Lihat Detail ›", Gold, Ink) { go(Menu.POIN) }
            }
        }
    }
    Column(Modifier.padding(8.dp), Arrangement.spacedBy(8.dp)) {
        WithdrawalTicker()
        if (config.announcement.isNotBlank()) {
            WhiteCard {
                Bold("📢 Pengumuman", 14)
                Text(config.announcement, color = Ink, fontSize = 11.sp)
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
                        "game", "app" -> R.drawable.task_game
                        "share", "referral", "social" -> R.drawable.task_share
                        else -> R.drawable.task_event
                    }), null, Modifier.size(44.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Bold(task.displayTitle(), 13)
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
                Bold("Bonus ${Rewards.checkinPoints(1)}–${Rewards.checkinPoints(7)} poin", 12, Gold)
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
                    Text("Ajak teman, Anda dan teman masing-masing dapat ${PointRules.REFERRAL_BONUS} poin.", color = Color.White, fontSize = 11.sp)
                    Pill("Ajak Sekarang ›", Violet) { open(Sub.REFERRAL) }
                }
                Image(painterResource(R.drawable.art_gifts2), null, Modifier.weight(1f).height(56.dp), contentScale = ContentScale.Fit)
            }
        }
    }
    if (notificationsOpen) UserNotificationsDialog(
        uid = user?.uid,
        notifications = notifications,
        onClose = { notificationsOpen = false },
    )
}
