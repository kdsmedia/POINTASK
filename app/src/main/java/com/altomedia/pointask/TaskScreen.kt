package com.altomedia.pointask

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.*
import kotlinx.coroutines.delay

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
    val limit: Long = 0,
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
    val category = text("category")
    val desc = text("desc")
    val rawTitle = text("title")
    val title = if (category == "video" &&
        (rawTitle.isBlank() || rawTitle.trim().equals(desc.trim(), ignoreCase = true) ||
            rawTitle.trim().startsWith("Tonton video sampai selesai", ignoreCase = true))
    ) "TONTON VIDEO" else rawTitle
    return Task(
        id = key.orEmpty(),
        title = title,
        desc = desc,
        category = category,
        points = (child("points").value as? Number)?.toLong() ?: 0,
        url = text("url"),
        durationSeconds = duration,
        thumbnail = text("thumbnail"),
        packageName = text("packageName"),
        durationDays = durationDays,
        startAt = (child("startAt").value as? Number)?.toLong() ?: 0L,
        endAt = (child("endAt").value as? Number)?.toLong() ?: 0L,
        limit = (child("limit").value as? Number)?.toLong() ?: 0L,
    )
}

private const val ADMIN = "appsidhanie@gmail.com"
private val Round = RoundedCornerShape(20.dp)
private val filters = listOf(
    "" to "Semua",
    "video" to "Video",
    "survey" to "Survey",
    "game" to "Game",
    "other" to "Lainnya",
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

internal const val DEFAULT_VIDEO_TASK_ID = "video_default"

internal val defaultVideoTask = Task(
    id = DEFAULT_VIDEO_TASK_ID,
    title = "TONTON VIDEO",
    desc = "Tonton video sampai selesai.",
    category = "video",
    points = Rewards.VIDEO_TASK_POINTS,
    url = "",
    limit = Rewards.DAILY_VIDEO_LIMIT.toLong(),
)

internal fun Task.displayTitle(): String =
    if (id == DEFAULT_VIDEO_TASK_ID) "TONTON VIDEO" else title

private val samples = mapOf(
    "video" to seed("Tonton Video 2 Menit", "Tonton video sampai selesai.", "video", 50, 120, "https://youtu.be/CZSM6QuK3ds"),
    "survey" to seed("Isi Survey Kepuasan", "Isi survey untuk meningkatkan layanan kami.", "survey", 100),
    "game" to seed("Main Game Seru", "Main game dan selesaikan levelnya.", "game", 75),
    "share" to seed("Bagikan Aplikasi", "Bagikan PoinTask ke teman Anda.", "share", 150),
    "event" to seed("Ikuti Event Spesial", "Selesaikan misi event.", "event", 500),
)

@Composable
fun TaskScreen(back: () -> Unit) {
    val context = LocalContext.current
    val ref = remember { FirebaseDatabase.getInstance().getReference("tasks") }
    var tasks by remember { mutableStateOf<List<Task>?>(null) }
    var error by remember { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }
    var visibleCount by rememberSaveable { mutableStateOf(PAGE_SIZE) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var videoTask by remember { mutableStateOf<Task?>(null) }
    var rewardedVideoTask by remember { mutableStateOf<Task?>(null) }
    var browserTask by remember { mutableStateOf<Task?>(null) }
    var appTask by remember { mutableStateOf<Task?>(null) }
    var rewardPopup by remember { mutableStateOf<TaskClaimResult.Success?>(null) }
    var claimingTask by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    val user = rememberUser()
    val admin = user?.email == ADMIN
    val rewardState = rememberRewardState(user?.uid)
    val pointHistory = rememberPointHistory(user?.uid)
    val taskHistory = remember(pointHistory.rows) { pointHistory.rows.filter { it.type == "task" } }
    val tasksDone = taskHistory.size
    var videoClaims by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var offerEnabled by remember { mutableStateOf(false) }
    var offerTasks by remember { mutableStateOf<List<Task>>(emptyList()) }
    var offerLoading by remember { mutableStateOf(false) }
    var offerError by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            nowMs = System.currentTimeMillis()
        }
    }

    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) {
            videoClaims = emptyMap()
            onDispose {}
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards/taskClaims")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    videoClaims = snapshot.children.mapNotNull { child ->
                        val at = (child.child("at").value as? Number)?.toLong() ?: 0L
                        if (at > 0L) child.key?.let { it to at } else null
                    }.toMap()
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }

    DisposableEffect(Unit) {
        val offerRef = FirebaseDatabase.getInstance().getReference("offerSettings/enabled")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                offerEnabled = snapshot.value == true
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        offerRef.addValueEventListener(listener)
        onDispose { offerRef.removeEventListener(listener) }
    }

    LaunchedEffect(offerEnabled) {
        if (!offerEnabled) {
            offerTasks = emptyList()
            offerError = ""
            offerLoading = false
            return@LaunchedEffect
        }
        offerLoading = true
        offerError = ""
        runCatching { OfferFeed.fetch() }
            .onSuccess { offers -> offerTasks = OfferFeed.toTasks(offers) }
            .onFailure { offerError = "Offer gagal dimuat: ${it.localizedMessage ?: "koneksi bermasalah"}" }
        offerLoading = false
    }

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

    fun claimRewardedVideo() {
        val uid = user?.uid
        if (uid == null) {
            dialog = "Silakan login terlebih dahulu."
            return
        }
        if (claimingTask) return
        claimingTask = true
        Rewards.claimVideoAd { result ->
            claimingTask = false
            when (result) {
                is Rewards.ClaimResult.Success -> rewardPopup =
                    TaskClaimResult.Success(result.points, result.awarded)
                Rewards.ClaimResult.WatchLimitReached ->
                    dialog = "Batas tonton hari ini sudah tercapai."
                is Rewards.ClaimResult.Error -> dialog = result.message
                else -> dialog = "Klaim tidak dapat diproses."
            }
        }
    }

    fun openTask(task: Task) {
        if (task.id == DEFAULT_VIDEO_TASK_ID) {
            if (user == null) {
                dialog = "Silakan login terlebih dahulu."
            } else if (rewardState.videoCountToday >= Rewards.DAILY_VIDEO_LIMIT) {
                dialog = "Batas tonton hari ini sudah tercapai."
            } else {
                rewardedVideoTask = task
            }
            return
        }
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
                runCatching { context.startActivity(intent) }
                    .onSuccess { claimTask(task) }
                    .onFailure { dialog = "Tugas tidak dapat dibuka." }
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

    val allTasks = remember(tasks, offerTasks) {
        (listOf(defaultVideoTask) + tasks.orEmpty() + offerTasks).distinctBy { it.id }
    }
    val filtered = remember(allTasks, filter, videoClaims, nowMs) {
        allTasks.filter { task ->
            val claimedAt = videoClaims[task.id] ?: 0L
            val coolingDown = task.category == "video" && task.id != DEFAULT_VIDEO_TASK_ID &&
                claimedAt > 0L && nowMs - claimedAt < VIDEO_TASK_COOLDOWN_MS
            val scheduled = (task.startAt <= 0L || nowMs >= task.startAt) &&
                (task.endAt <= 0L || nowMs <= task.endAt)
            if (coolingDown || !scheduled) false else when (filter) {
                "" -> true
                "other" -> task.category !in listOf("video", "survey", "game")
                else -> task.category == filter
            }
        }
    }
    val shown = remember(filtered, visibleCount) { filtered.take(visibleCount) }

    Column(
        Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TaskHeader(back)
        TaskStatsBar(rewardState.points, tasksDone) { historyOpen = true }
    }
    Column(Modifier.padding(9.dp), Arrangement.spacedBy(8.dp)) {
        TaskFilterBar(filter) { filter = it }
        when {
            error.isNotEmpty() -> Text(error, color = Ink)
            tasks == null || offerLoading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            filtered.isEmpty() -> WhiteCard { Headline("Belum ada tugas", "Tugas dari admin akan tampil di sini.") }
        }
        if (offerError.isNotBlank()) Text(offerError, color = PointaskMuted, fontSize = 10.sp)
        if (admin && tasks.isNullOrEmpty()) Button({
            ref.updateChildren(samples).addOnFailureListener { dialog = "Gagal mengisi: ${it.localizedMessage}" }
        }, Modifier.fillMaxWidth()) { Text("Admin: isi 5 contoh tugas") }

        shown.forEach { task ->
            TaskCard(task, nowMs, rewardState.videoCountToday) { openTask(task) }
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
        TaskBottomBanner()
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
    rewardedVideoTask?.let { task ->
        TaskRewardedVideoDialog(
            task = task,
            onClose = { rewardedVideoTask = null },
            onCompleted = {
                rewardedVideoTask = null
                claimRewardedVideo()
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
    if (historyOpen) TaskHistoryDialog(taskHistory) { historyOpen = false }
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
private fun TaskHeader(back: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BackButton(back, Modifier.size(38.dp))
        Image(painterResource(R.drawable.home_logo), null, Modifier.size(38.dp))
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Row {
                Text("Poin", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("Task", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(
                "Selesaikan Tugas, Kumpulkan Poin!",
                color = Color.White.copy(alpha = .92f), fontSize = 8.5.sp, maxLines = 1,
            )
        }
        Text("Task", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Image(painterResource(R.drawable.task_event), null, Modifier.size(38.dp))
    }
}

@Composable
private fun TaskStatsBar(points: Long, done: Int, onHistory: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Round)
            .background(Color.White.copy(alpha = .13f))
            .border(1.dp, Color.White.copy(alpha = .22f), Round)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.art_trophy), null, Modifier.width(58.dp).height(54.dp), contentScale = ContentScale.Fit)
        Column(Modifier.weight(1f).padding(start = 3.dp)) {
            Text("Total Poin", color = Color.White.copy(alpha = .92f), fontSize = 9.sp)
            Text(
                Rewards.formatPoints(points), color = Gold, fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
        }
        Box(Modifier.width(1.dp).height(38.dp).background(Color.White.copy(alpha = .24f)))
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text("Tugas Selesai", color = Color.White.copy(alpha = .92f), fontSize = 9.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Image(
                    painterResource(R.drawable.admin_ic_check), null, Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(Color(0xFF35E07A)),
                )
                Text(
                    done.toString(), color = Color.White, fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1,
                )
            }
        }
        TaskHistoryButton(onHistory)
    }
}

@Composable
private fun TaskHistoryButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.width(112.dp).height(52.dp)
            .shadow(
                8.dp, shape,
                spotColor = Color(0xFF4A16C8).copy(alpha = .38f),
                ambientColor = Color(0xFF8B35F0).copy(alpha = .18f),
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF4F1FF))))
            .border(1.dp, Color.White.copy(alpha = .95f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF9B4DFF), Color(0xFF4A16C8)))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.admin_ic_clock), null, Modifier.size(17.dp),
                colorFilter = ColorFilter.tint(Color.White),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                "Riwayat", color = Color(0xFF24145C), fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
            Text(
                "Tugas", color = Color(0xFF6B5B95), fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
        }
        Box(
            Modifier.size(18.dp).clip(RoundedCornerShape(50)).background(Color(0xFFEDE6FF)),
            contentAlignment = Alignment.Center,
        ) {
            Text("›", color = Color(0xFF4A16C8), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun TaskFilterBar(selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .background(Color.White.copy(alpha = .72f), Round)
            .border(1.dp, Color(0xFFD9D6F5), Round)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        filters.forEach { (key, label) ->
            val on = key == selected
            val bg = if (on) Modifier.background(
                Brush.horizontalGradient(listOf(Color(0xFF8B35F0), Color(0xFF4A16C8))), Round,
            ) else Modifier
            Row(
                Modifier.clip(Round).then(bg).clickable { onSelect(key) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TaskFilterIcon(key, on)
                Text(
                    label, color = if (on) Color.White else Ink, fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TaskFilterIcon(key: String, active: Boolean) {
    when (key) {
        "" -> Image(
            painterResource(R.drawable.admin_ic_star), null, Modifier.size(16.dp),
            colorFilter = ColorFilter.tint(if (active) Gold else Color(0xFFFFB300)),
        )
        "video" -> Image(painterResource(R.drawable.task_video), null, Modifier.size(17.dp))
        "survey" -> Image(painterResource(R.drawable.task_survey), null, Modifier.size(17.dp))
        "game" -> Image(painterResource(R.drawable.task_game), null, Modifier.size(17.dp))
        else -> Image(painterResource(R.drawable.home_gift), null, Modifier.size(17.dp))
    }
}



private fun taskRemainingLabel(ms: Long): String {
    val totalSeconds = ((ms.coerceAtLeast(0L) + 999L) / 1000L)
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        days > 0L -> "$days hari"
        hours > 0L -> "$hours jam $minutes menit"
        minutes > 0L -> "$minutes menit $seconds detik"
        else -> "$seconds detik"
    }
}

private fun taskDurationLabel(seconds: Int): String {
    val value = seconds.coerceAtLeast(1)
    return when {
        value < 60 -> "$value detik"
        value % 60 == 0 -> "${value / 60} menit"
        else -> "${value / 60} menit ${value % 60} detik"
    }
}

@Composable
private fun TaskCard(task: Task, nowMs: Long, videoCountToday: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.fillMaxWidth()
            .shadow(8.dp, shape, spotColor = Color(0xFF4A22D9).copy(alpha = .18f), ambientColor = Color(0xFF2B5BC7).copy(alpha = .10f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF8F8FF))))
            .border(1.5.dp, Color(0xFF9FB6FF), shape),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TaskThumb(task, 58.dp)
            Column(
                Modifier.weight(1f).padding(horizontal = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    task.displayTitle(), color = Ink, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    task.desc.ifBlank { "Selesaikan task ini untuk mendapatkan poin." },
                    color = Ink.copy(alpha = .78f), fontSize = 9.5.sp, lineHeight = 11.5.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (task.endAt > 0L) {
                        TaskMeta(R.drawable.admin_ic_clock, "Waktu terbatas")
                        TaskMeta(
                            R.drawable.admin_ic_chart,
                            "Tersisa ${taskRemainingLabel(task.endAt - nowMs)}",
                        )
                    } else {
                        when {
                            task.id == DEFAULT_VIDEO_TASK_ID -> {
                                TaskMeta(R.drawable.admin_ic_clock, "Durasi video")
                                TaskMeta(
                                    R.drawable.admin_ic_chart,
                                    "Tersisa: ${(Rewards.DAILY_VIDEO_LIMIT - videoCountToday).coerceAtLeast(0)}/50",
                                )
                            }
                            task.category == "app" && task.durationDays > 0 -> TaskMeta(
                                R.drawable.admin_ic_clock,
                                "Install ${task.durationDays} hari",
                            )
                            task.durationSeconds > 0 -> TaskMeta(
                                R.drawable.admin_ic_clock,
                                "Durasi ${taskDurationLabel(task.durationSeconds)}",
                            )
                            else -> {
                                TaskMeta(R.drawable.admin_ic_clock, "Maks. 1x/hari")
                                TaskMeta(
                                    R.drawable.admin_ic_chart,
                                    if (task.limit > 0) "Tersisa: ${Rewards.formatPoints(task.limit)}" else "Tersedia",
                                )
                            }
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TaskPointsPill(task.points)
                TaskActionButton(task, onClick)
            }
        }
    }
}

@Composable
private fun TaskThumb(task: Task, size: androidx.compose.ui.unit.Dp) {
    val icon = when (task.category) {
        "video" -> R.drawable.task_video
        "survey" -> R.drawable.task_survey
        "game", "app" -> R.drawable.task_game
        "share", "referral", "social" -> R.drawable.task_share
        else -> R.drawable.task_event
    }
    val colors = when (task.category) {
        "video" -> listOf(Color(0xFFFF7A8A), Color(0xFFD91F3D))
        "survey" -> listOf(Color(0xFF6FC7FF), Color(0xFF1667D8))
        "game", "app" -> listOf(Color(0xFF67E8FF), Color(0xFF1667D8))
        "share", "referral", "social" -> listOf(Color(0xFF5CC8FF), Color(0xFF0B5BE8))
        else -> listOf(Color(0xFFFFB86B), Color(0xFFD91F8A))
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(size)
            .shadow(5.dp, shape, spotColor = colors.last().copy(alpha = .45f))
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .border(1.5.dp, Color.White.copy(alpha = .78f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), null, Modifier.size(size * .80f), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun TaskMeta(icon: Int, text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(Color(0xFFF2F4FF))
            .border(1.dp, Color(0xFFDDE3FF), RoundedCornerShape(50))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Image(
            painterResource(icon), null, Modifier.size(10.dp),
            colorFilter = ColorFilter.tint(Color(0xFF5A6AA8)),
        )
        Text(text, color = Color(0xFF4A5680), fontSize = 7.2.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun TaskPointsPill(points: Long) {
    Row(
        Modifier.height(42.dp).widthIn(min = 58.dp).clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF0B8), Color(0xFFFFC43D))))
            .border(1.dp, Color.White.copy(alpha = .90f), RoundedCornerShape(14.dp))
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Image(painterResource(R.drawable.art_coins), null, Modifier.size(18.dp))
        Column {
            Text(
                "+${Rewards.formatPoints(points)}", color = Color(0xFF7A4A00), fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
            Text("Poin", color = Color(0xFF7A4A00), fontSize = 7.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TaskActionButton(task: Task, onClick: () -> Unit) {
    val label = when (task.category) {
        "share" -> "Bagikan"
        "event" -> "Ikuti Event"
        else -> "Mulai"
    }
    if (label == "Mulai") {
        val shape = RoundedCornerShape(14.dp)
        Image(
            painterResource(R.drawable.btn_lets_go),
            contentDescription = "Mulai task",
            modifier = Modifier.height(34.dp).aspectRatio(551f / 172f)
                .shadow(7.dp, shape, spotColor = Gold.copy(alpha = .65f), ambientColor = Violet.copy(alpha = .30f))
                .clip(shape).clickable(onClick = onClick),
            contentScale = ContentScale.Fit,
        )
    } else {
        Row(
            Modifier.height(42.dp).widthIn(min = 68.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF9B4DFF), Color(0xFF4A16C8))))
                .border(1.dp, Color.White.copy(alpha = .35f), RoundedCornerShape(14.dp))
                .clickable(onClick = onClick).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                label, color = Color.White, fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
            Text("▶", color = Color.White, fontSize = 9.sp)
        }
    }
}

@Composable
private fun TaskBottomBanner() {
    Row(
        Modifier.fillMaxWidth().clip(Round)
            .background(Brush.horizontalGradient(listOf(Color(0xFF2A0E8F), Color(0xFF5B18D8), Color(0xFF8B35F0))))
            .border(1.dp, Color.White.copy(alpha = .24f), Round)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.art_crown), null, Modifier.weight(.65f).height(52.dp), contentScale = ContentScale.Fit)
        Column(Modifier.weight(1.9f).padding(horizontal = 6.dp)) {
            Text(
                "Selesaikan Semua Task", color = Gold, fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
            Text(
                "dan Raih Bonus Maksimal!", color = Color.White, fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
        }
        Image(painterResource(R.drawable.art_coins), null, Modifier.weight(.7f).height(46.dp), contentScale = ContentScale.Fit)
        Image(painterResource(R.drawable.art_gifts2), null, Modifier.weight(.55f).height(46.dp), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun TaskHistoryDialog(rows: List<PointTransaction>, onClose: () -> Unit) {
    PointaskDialog(
        title = "Riwayat Tugas",
        confirmText = "Tutup",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = null,
    ) {
        if (rows.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Image(painterResource(R.drawable.task_event), null, Modifier.size(48.dp))
                Text("Belum ada riwayat tugas.", color = PointaskMuted, fontSize = 11.sp)
            }
        } else {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rows.take(60).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Page_).border(1.dp, Color(0xFFDDE3FF), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(painterResource(R.drawable.task_event), null, Modifier.size(26.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 7.dp)) {
                            Text(
                                pointHistoryText(row.label.ifBlank { pointTransactionTitle(row.type) }),
                                color = Ink, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                pointTransactionTime(row.at).ifBlank { row.day },
                                color = PointaskMuted, fontSize = 8.5.sp,
                            )
                        }
                        Text(
                            "+${Rewards.formatPoints(row.points)}",
                            color = Color(0xFF1B8F3A), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}




@Composable
private fun TaskRewardDialog(result: TaskClaimResult.Success, onDismiss: () -> Unit) {
    PointaskDialog(
        title = "Klaim Reward",
        confirmText = "Klaim",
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
