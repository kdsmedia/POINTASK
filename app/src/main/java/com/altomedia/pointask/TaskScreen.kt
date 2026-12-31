package com.altomedia.pointask

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.database.*

@Immutable
data class Task(
    val id: String = "",
    val title: String,
    val desc: String,
    val category: String,
    val points: Long,
    val url: String,
    val durationSeconds: Int = 0,
    val thumbnail: String = "",
    val packageName: String = "",
    val durationDays: Int = 0,
    val startAt: Long = 0,
    val endAt: Long = 0,
)

private const val PAGE_SIZE = 20

internal fun DataSnapshot.toTask(): Task {
    fun text(key: String) = child(key).value?.toString().orEmpty()
    val duration = (child("durationSeconds").value as? Number)?.toInt()
        ?: (child("duration").value as? Number)?.toInt()
        ?: 0
    val durationDays = (child("durationDays").value as? Number)?.toInt()
        ?: (child("installDays").value as? Number)?.toInt()
        ?: 0
    return Task(
        id = key.orEmpty(),
        title = text("title"),
        desc = text("desc"),
        category = text("category"),
        points = (child("points").value as? Number)?.toLong() ?: 0,
        url = text("url"),
        durationSeconds = duration,
        thumbnail = text("thumbnail"),
        packageName = text("packageName"),
        durationDays = durationDays,
        startAt = (child("startAt").value as? Number)?.toLong() ?: 0L,
        endAt = (child("endAt").value as? Number)?.toLong() ?: 0L,
    )
}

private const val ADMIN = "appsidhanie@gmail.com"
private val Round = RoundedCornerShape(20.dp)
private val TaskActionShape = RoundedCornerShape(14.dp)
private val filters = listOf(
    "" to "⭐ Semua",
    "video" to "▶ Video",
    "survey" to "📋 Survey",
    "game" to "🎮 Game",
    "app" to "📱 Aplikasi",
    "other" to "🎁 Lainnya",
)

private fun seed(
    title: String,
    desc: String,
    category: String,
    points: Int,
    durationSeconds: Int = 0,
    url: String = "",
) =
    mapOf(
        "title" to title,
        "desc" to desc,
        "category" to category,
        "points" to points,
        "url" to url,
        "durationSeconds" to durationSeconds,
        "active" to true,
    )

private val samples = mapOf(
    "video" to seed("Tonton Video YouTube", "Tonton video minimal 2 menit.", "video", 50, 120, "https://www.youtube.com/watch?v=aqz-KE-bpKQ"),
    "survey" to seed("Isi Survey Kepuasan", "Isi survey untuk meningkatkan layanan kami.", "survey", 100),
    "game" to seed("Main Game Seru", "Main game dan selesaikan levelnya.", "game", 75),
    "share" to seed("Bagikan Aplikasi", "Bagikan PoinTask ke teman Anda.", "share", 150),
    "event" to seed("Ikuti Event Spesial", "Selesaikan misi event.", "event", 500),
)

@Composable
private fun Bold(text: String, size: Int = 15, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun TaskScreen(back: () -> Unit) {
    val context = LocalContext.current
    val ref = remember { FirebaseDatabase.getInstance().getReference("tasks") }
    var tasks by remember { mutableStateOf<List<Task>?>(null) }
    var error by remember { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }
    var customCategories by remember { mutableStateOf<List<String>>(emptyList()) }
    var visibleCount by rememberSaveable { mutableStateOf(PAGE_SIZE) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var videoTask by remember { mutableStateOf<Task?>(null) }
    var browserTask by remember { mutableStateOf<Task?>(null) }
    var appTask by remember { mutableStateOf<Task?>(null) }
    var rewardPopup by remember { mutableStateOf<TaskClaimResult.Success?>(null) }
    var claimingTask by remember { mutableStateOf(false) }
    val user = rememberUser()
    val admin = user?.email == ADMIN
    DisposableEffect(Unit) {
        val categoryRef = FirebaseDatabase.getInstance().getReference("taskCategories")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                customCategories = snapshot.children.filter { it.child("active").value == true }
                    .mapNotNull { it.child("name").getValue(String::class.java)?.trim() }
                    .filter { it.isNotBlank() }
            }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        categoryRef.addValueEventListener(listener)
        onDispose { categoryRef.removeEventListener(listener) }
    }
    val taskFilters = remember(customCategories) {
        filters + customCategories.filterNot { name -> filters.any { it.second.contains(name, true) } }
            .map { name -> name to "📁 $name" }
    }
    val rewardState = rememberRewardState(user?.uid)

    fun claimTask(completed: Task) {
        val uid = user?.uid
        if (uid == null) {
            dialog = "Silakan login terlebih dahulu."
            return
        }
        if (claimingTask) return
        claimingTask = true
        TaskStore.claim(uid, completed) { result ->
            claimingTask = false
            when (result) {
                is TaskClaimResult.Success -> rewardPopup = result
                TaskClaimResult.AlreadyClaimed -> dialog = "Task ini sudah pernah diklaim."
                is TaskClaimResult.Error -> dialog = result.message
            }
        }
    }

    fun openTask(task: Task) {
        when {
            task.category == "video" -> {
                if (youtubeVideoId(task.url) == null) dialog = "URL video YouTube belum diatur admin."
                else videoTask = task
            }
            task.category == "share" -> {
                val intent = Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "PoinTask: https://play.google.com/store/apps/details?id=${context.packageName}"),
                    "Bagikan",
                )
                runCatching { context.startActivity(intent) }.onFailure { dialog = "Tugas tidak dapat dibuka." }
            }
            task.category == "app" -> appTask = task
            task.url.startsWith("https://") || task.url.startsWith("http://") -> browserTask = task
            else -> dialog = "Tautan tugas ini belum tersedia."
        }
    }

    LaunchedEffect(filter) { visibleCount = PAGE_SIZE }

    DisposableEffect(ref) {
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                error = ""
                val now = System.currentTimeMillis()
                tasks = s.children.filter {
                    it.child("active").value == true &&
                        ((it.child("startAt").value as? Number)?.toLong()?.let { start -> start <= 0 || now >= start } ?: true) &&
                        ((it.child("endAt").value as? Number)?.toLong()?.let { end -> end <= 0 || now <= end } ?: true)
                }.map { it.toTask() }
            }
            override fun onCancelled(e: DatabaseError) { error = "Tugas gagal dimuat: ${e.message}" }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    Column(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(back, Modifier.size(40.dp))
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Bold("PoinTask", 18, Gold)
                Text("Selesaikan Tugas, Kumpulkan Poin!", color = Color.White, fontSize = 10.sp)
            }
            Bold("Task", 22, Color.White)
        }
        Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .14f), Round).padding(6.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Image(painterResource(R.drawable.art_trophy), null, Modifier.weight(1f).height(50.dp), contentScale = ContentScale.Fit)
            listOf("Total Poin" to Rewards.formatPoints(rewardState.points), "Selesai" to "0").forEach { (label, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Bold(label, 11, Color.White); Bold(value, 22, Gold)
                }
            }
            TextButton({ dialog = "Belum ada riwayat tugas." },
                Modifier.height(34.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                Bold("Riwayat\nTugas ›", 11, Color.White)
            }
        }
    }
    Column(Modifier.padding(9.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).background(Color.White, Round).padding(4.dp)) {
            taskFilters.forEach { (key, label) ->
                val on = key == filter
                Box(Modifier.clip(Round).background(if (on) Brand else Color.White).clickable { filter = key }
                    .padding(horizontal = 12.dp, vertical = 7.dp)) { Bold(label, 12, if (on) Color.White else Ink) }
            }
        }
        DailyWatchCard { dialog = it }
        val filtered = remember(tasks, filter) {
            tasks.orEmpty().filter {
                filter == "" || it.category == filter || (filter == "other" && it.category !in listOf("video", "survey", "game", "app"))
            }
        }
        val shown = remember(filtered, visibleCount) { filtered.take(visibleCount) }
        when {
            error.isNotEmpty() -> Text(error, color = Ink)
            tasks == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            filtered.isEmpty() -> WhiteCard { Headline("Belum ada tugas", "Tugas dari admin akan tampil di sini.") }
        }
        if (admin && tasks?.isEmpty() == true) Button({
            ref.updateChildren(samples).addOnFailureListener { dialog = "Gagal mengisi: ${it.localizedMessage}" }
        }, Modifier.fillMaxWidth()) { Text("Admin: isi 5 contoh tugas") }

        shown.forEach { task ->
            val icon = when (task.category) {
                "video" -> R.drawable.task_video
                "survey" -> R.drawable.task_survey
                "game" -> R.drawable.task_game
                "share" -> R.drawable.task_share
                "app" -> R.drawable.task_event
                else -> R.drawable.task_event
            }
            val thumbnail = task.thumbnail.takeIf { it.isNotBlank() }
                ?: if (task.category == "video") taskVideoThumbnail(task) else null
            Row(Modifier.fillMaxWidth().background(Color.White, Round).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (thumbnail != null) {
                    AsyncImage(
                        model = thumbnail,
                        contentDescription = task.title,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Image(painterResource(icon), null, Modifier.size(48.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Bold(task.title, 13)
                    Text(task.desc, color = Ink, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (task.category == "video" && task.durationSeconds > 0) {
                        Text("Durasi ${task.durationSeconds} detik", color = PointaskMuted, fontSize = 9.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Bold("🪙 +${task.points}", 12, Color(0xFF8A5A00))
                    Image(
                        painterResource(R.drawable.btn_lets_go),
                        contentDescription = "Let's Go",
                        modifier = Modifier.height(34.dp).aspectRatio(551f / 172f)
                            .shadow(7.dp, TaskActionShape, spotColor = Gold.copy(alpha = .65f), ambientColor = Violet.copy(alpha = .3f))
                            .clip(TaskActionShape).clickable { openTask(task) },
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
        if (filtered.size > shown.size) {
            TextButton(
                onClick = { visibleCount += PAGE_SIZE },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Tampilkan ${minOf(PAGE_SIZE, filtered.size - shown.size)} tugas lagi",
                    color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        Text("Poin dari iklan reward masuk otomatis setelah iklan selesai ditonton.", color = Ink, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth().background(Hero, Round).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.art_crown), null, Modifier.weight(.7f).height(50.dp), contentScale = ContentScale.Fit)
            Column(Modifier.weight(2f).padding(horizontal = 8.dp)) { Bold("Selesaikan Semua Task\ndan Raih Bonus!", 13, Gold) }
            Image(painterResource(R.drawable.art_gifts2), null, Modifier.weight(1f).height(50.dp), contentScale = ContentScale.Fit)
        }
        AdBanner()
    }
    videoTask?.let { task ->
        TaskVideoDialog(
            task = task,
            onClose = { videoTask = null },
            onCompleted = { completed ->
                videoTask = null
                claimTask(completed)
            },
        )
    }
    browserTask?.let { task ->
        TaskBrowserDialog(
            task = task,
            onClose = { browserTask = null },
            onCompleted = { completed ->
                browserTask = null
                claimTask(completed)
            },
        )
    }
    appTask?.let { task ->
        AppInstallDialog(
            task = task,
            uid = user?.uid,
            onClose = { appTask = null },
            onClaim = { completed ->
                appTask = null
                claimTask(completed)
            },
        )
    }
    rewardPopup?.let { result ->
        TaskRewardDialog(result) { rewardPopup = null }
    }
    dialog?.let { message ->
        PointaskDialog(
            title = "Informasi",
            confirmText = "Mengerti",
            onConfirm = { dialog = null },
            onDismiss = { dialog = null },
            cancelText = null,
        ) { Text(message) }
    }
}

@Composable
private fun TaskRewardDialog(result: TaskClaimResult.Success, onDismiss: () -> Unit) {
    PointaskDialog(
        title = "Hadiah Task",
        confirmText = "Ambil",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        cancelText = null,
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Art(R.drawable.art_coins, 92.dp)
            Text(
                "+${Rewards.formatPoints(result.awarded)} Poin",
                color = Brand,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                "Total poin: ${Rewards.formatPoints(result.points)}",
                color = PointaskMuted,
                fontSize = 11.sp,
            )
            Text("Hadiah sudah masuk ke saldo utama.", color = PointaskMuted, fontSize = 12.sp)
        }
    }
}
