package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

private val defaultCategories = listOf("video", "survey", "game", "app", "website", "social", "referral", "event", "custom")

@Composable
fun AdminTasksScreen(tasks: List<AdminTask>, categories: List<AdminCategory>, onStats: () -> Unit = {}) {
    var category by remember { mutableStateOf("semua") }
    var status by remember { mutableStateOf("semua") }
    var limit by remember { mutableIntStateOf(20) }
    var editing by remember { mutableStateOf<AdminTask?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<AdminTask?>(null) }
    var managingCategories by remember { mutableStateOf(false) }
    var categoryPicker by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var offerEnabled by remember { mutableStateOf(false) }
    var offerLoaded by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("offerSettings/enabled")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                offerEnabled = snapshot.value == true
                offerLoaded = true
            }

            override fun onCancelled(error: DatabaseError) {
                offerLoaded = true
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    val categoryNames = (categories.filter { it.active }.map { it.name } + defaultCategories).distinct()
    val filtered = tasks.filter { task ->
        val matchesCategory = category == "semua" || task.category == category
        val matchesStatus = when (status) {
            "active" -> task.active
            "inactive" -> !task.active
            else -> true
        }
        matchesCategory && matchesStatus
    }.sortedWith(compareBy({ it.order }, { -it.createdAt }))
    val shown = filtered.take(limit)

    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFFF3F4FD)).padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp),
    ) {
        item { AdminTasksHero() }
        item { AdminTasksStats(tasks) }
        item {
            OfferTaskToggleCard(
                enabled = offerEnabled,
                loaded = offerLoaded,
                onToggle = { next ->
                    FirebaseDatabase.getInstance().getReference("offerSettings").setValue(
                        mapOf(
                            "enabled" to next,
                            "updatedAt" to System.currentTimeMillis(),
                        ),
                    ).addOnSuccessListener {
                        message = if (next) "Task offer diaktifkan. Offer otomatis tampil di halaman Tugas." else "Task offer dinonaktifkan."
                    }.addOnFailureListener {
                        message = "Gagal: ${it.message ?: "tidak dapat mengubah task offer"}"
                    }
                },
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                AdminTaskAddButton(Modifier.weight(1f)) { creating = true }
                AdminTaskCategoryButton(if (category == "semua") "Semua Kategori" else category.uppercase()) { categoryPicker = true }
            }
        }
        if (message.isNotBlank()) item {
            Text(
                message,
                color = if (message.startsWith("Gagal")) AdminRed else AdminGreen,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White)
                    .border(1.dp, AdminStroke, RoundedCornerShape(10.dp)).padding(8.dp),
            )
        }
        if (shown.isEmpty()) item { AdminEmpty("Belum ada task. Tambahkan task pertama.") }
        items(shown) { task ->
            AdminTaskCard(
                task = task,
                onEdit = { editing = task },
                onToggle = {
                    AdminStore.toggleTask(task) { result ->
                        message = when (result) {
                            is AdminResult.Success -> result.message
                            is AdminResult.Error -> "Gagal: ${result.message}"
                        }
                    }
                },
                onDuplicate = {
                    AdminStore.duplicateTask(task) { result ->
                        message = when (result) {
                            is AdminResult.Success -> result.message
                            is AdminResult.Error -> "Gagal: ${result.message}"
                        }
                    }
                },
                onDelete = { deleting = task },
            )
        }
        if (filtered.size > shown.size) item { AdminPrimaryButton("Muat lagi") { limit += 20 } }
        item { AdminTasksSummary(onStats) }
    }

    if (categoryPicker) AdminTaskCategoryPicker(
        categories = categoryNames,
        selected = category,
        status = status,
        onSelectCategory = { category = it; limit = 20 },
        onSelectStatus = { status = it; limit = 20 },
        onManage = { categoryPicker = false; managingCategories = true },
        onClose = { categoryPicker = false },
    )
    if (creating || editing != null) {
        AdminTaskFormDialog(
            task = editing ?: AdminTask(),
            isNew = editing == null,
            categories = categoryNames,
            onClose = { creating = false; editing = null },
        ) { result ->
            message = result
            creating = false
            editing = null
        }
    }
    deleting?.let { task ->
        AdminConfirmDialog(
            title = "Hapus task ${if (task.category == "video") "TONTON VIDEO" else task.title}?",
            message = "Task akan dihapus permanen dan tidak bisa dikerjakan pengguna.",
            confirmText = "Hapus",
            danger = true,
            onConfirm = {
                AdminStore.deleteTask(task) { result ->
                    message = when (result) {
                        is AdminResult.Success -> result.message
                        is AdminResult.Error -> "Gagal: ${result.message}"
                    }
                }
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
    if (managingCategories) {
        AdminCategoryDialog(categories, onClose = { managingCategories = false }) { message = it }
    }
}

@Composable
private fun OfferTaskToggleCard(
    enabled: Boolean,
    loaded: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    AdminGlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.task_survey), null, Modifier.size(38.dp))
            Column(Modifier.weight(1f).padding(start = 7.dp)) {
                Text("TASK OFFER / SURVEY OTOMATIS", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Text("Offer diambil langsung dari feed. Tidak perlu menambah task offer manual.", color = PointaskMuted, fontSize = 9.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("STATUS: ", color = PointaskMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(
                if (enabled) "AKTIF" else "NONAKTIF",
                color = if (enabled) AdminGreen else AdminRed,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            "Saat aktif, hingga 10 offer terbaru otomatis tampil di halaman Tugas kategori Survey. Saat nonaktif, offer tidak ditampilkan.",
            color = PointaskMuted, fontSize = 8.5.sp,
        )
        AdminPrimaryButton(
            if (enabled) "NONAKTIFKAN TASK OFFER" else "AKTIFKAN TASK OFFER",
            enabled = loaded,
        ) { onToggle(!enabled) }
    }
}

@Composable
private fun AdminTasksHero() {
    Box(
        Modifier.fillMaxWidth().height(64.dp)
            .shadow(7.dp, RoundedCornerShape(16.dp), spotColor = Color(0xFF00124D).copy(alpha = .45f))
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF071D86), Color(0xFF0B2CB8), Color(0xFF4B10B8), Color(0xFF8C28D6)),
                ),
            )
            .border(1.dp, Color(0xFF63C7FF).copy(alpha = .45f), RoundedCornerShape(16.dp)),
    ) {
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(18.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.Transparent))),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp)
                .background(Color(0xFF62D8FF).copy(alpha = .55f)),
        )
        Image(
            painterResource(R.drawable.task_survey), null,
            Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(52.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 66.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Kelola Task", color = AdminOnDark, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text("Atur tugas, hadiah dan kategori task.", color = AdminOnDark.copy(alpha = .92f), fontSize = 8.5.sp)
        }
    }
}

@Composable
private fun AdminTasksStats(tasks: List<AdminTask>) {
    val stats = listOf(
        AdminSmallStat(tasks.size.toString(), "Total Task", R.drawable.task_survey, Color(0xFF0A5BFF), Color(0xFF062DAA)),
        AdminSmallStat(tasks.count { it.active }.toString(), "Task Aktif", R.drawable.admin_ic_play, Color(0xFF15B94A), Color(0xFF087A35)),
        AdminSmallStat(tasks.count { !it.active }.toString(), "Task Nonaktif", R.drawable.admin_ic_alert, Color(0xFFFFB21C), Color(0xFFE77800)),
        AdminSmallStat(Rewards.formatPoints(tasks.sumOf { it.points }), "Total Hadiah", R.drawable.nav_bonus, Color(0xFF8B1FFF), Color(0xFF5B10C9)),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        stats.forEach { stat -> AdminSmallStatCard(stat, Modifier.weight(1f)) }
    }
}

@Composable
private fun AdminTaskAddButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(36.dp).shadow(6.dp, RoundedCornerShape(13.dp), spotColor = AdminBlue.copy(alpha = .38f))
            .clip(RoundedCornerShape(13.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0B7BFF), Color(0xFF034FE8))))
            .border(1.dp, AdminOnDark.copy(alpha = .30f), RoundedCornerShape(13.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(R.drawable.admin_ic_plus), null, Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Tambah Task Baru", color = AdminOnDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun AdminTaskCategoryButton(label: String, onClick: () -> Unit) {
    Row(
        Modifier.height(36.dp).shadow(4.dp, RoundedCornerShape(13.dp), spotColor = Color(0xFF6B5A9A).copy(alpha = .20f))
            .clip(RoundedCornerShape(13.dp)).background(Color.White)
            .border(1.dp, AdminStroke.copy(alpha = .80f), RoundedCornerShape(13.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Image(painterResource(R.drawable.admin_ic_category), null, Modifier.size(15.dp))
        Text(label, color = Ink, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Image(painterResource(R.drawable.admin_ic_chevron), null, Modifier.size(12.dp))
    }
}

@Composable
private fun AdminTaskCard(
    task: AdminTask,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth()
            .shadow(9.dp, RoundedCornerShape(14.dp), spotColor = Color(0xFF6B5A9A).copy(alpha = .28f), ambientColor = Color(0xFF2B5BC7).copy(alpha = .12f))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFC9D2F5), Color(0xFF8B97D0))))
            .border(1.2.dp, AdminStroke, RoundedCornerShape(14.dp))
            .padding(bottom = 3.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFDFCFF), Color(0xFFF0F2FF))))
                .border(1.dp, Color.White.copy(alpha = .95f), RoundedCornerShape(14.dp))
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Box(
            Modifier.size(58.dp)
                .shadow(4.dp, RoundedCornerShape(12.dp), spotColor = Color(0xFF2B5BC7).copy(alpha = .30f))
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1C92FF), Color(0xFF0A4FE3)))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(taskImage(task.category)), null,
                Modifier.size(46.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (task.category == "video") "TONTON VIDEO" else task.title.ifBlank { "Task tanpa nama" },
                color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(task.desc.ifBlank { "Tanpa deskripsi" }, color = PointaskMuted, fontSize = 8.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AdminTaskTag(task.category.replaceFirstChar { it.uppercase() }, R.drawable.admin_ic_play, Color(0xFFE7F0FF), Color(0xFF2B5BC7))
                AdminTaskTag(taskDurationLabel(task), R.drawable.admin_ic_clock, Color(0xFFE7F0FF), Color(0xFF2B5BC7))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.width(52.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.art_coins), null, Modifier.size(22.dp))
                Text("+${Rewards.formatPoints(task.points)}", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
            Text("Poin", color = PointaskMuted, fontSize = 7.sp)
            Box(
                Modifier.clip(RoundedCornerShape(7.dp))
                    .background(if (task.active) Color(0xFFDDFBE8) else Color(0xFFFFE1E1))
                    .clickable(onClick = onToggle).padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Image(
                        painterResource(if (task.active) R.drawable.admin_ic_check else R.drawable.admin_ic_cross),
                        null, Modifier.size(10.dp),
                    )
                    Text(
                        if (task.active) "Aktif" else "Nonaktif",
                        color = if (task.active) Color(0xFF0B9B4B) else Color(0xFFD63737),
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(62.dp).background(Color(0xFFE8EAF5)))
        Column(Modifier.width(74.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AdminTaskAction("Edit", R.drawable.admin_ic_edit, Color(0xFF0B7BFF), Color.White, onEdit)
            AdminTaskAction("Duplikat", R.drawable.admin_ic_copy, Color(0xFFB58BFF), Color(0xFF4B1BA8), onDuplicate)
            AdminTaskAction("Hapus", R.drawable.admin_ic_trash, Color(0xFFFFD7DB), Color(0xFFD63737), onDelete)
        }
        }
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(18.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .40f), Color.Transparent))),
        )
    }
}

@Composable
private fun AdminTaskTag(text: String, icon: Int, background: Color, content: Color) {
    Box(Modifier.clip(RoundedCornerShape(7.dp)).background(background).padding(horizontal = 5.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Image(painterResource(icon), null, Modifier.size(11.dp))
            Text(text, color = content, fontSize = 6.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun AdminTaskAction(label: String, icon: Int, background: Color, content: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(21.dp)
            .shadow(4.dp, RoundedCornerShape(7.dp), spotColor = background.copy(alpha = .40f))
            .clip(RoundedCornerShape(7.dp)).background(Brush.verticalGradient(listOf(background.copy(alpha = .82f), background)))
            .border(1.dp, Color.White.copy(alpha = .80f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(icon), null, Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, color = content, fontSize = 6.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun AdminTaskCategoryPicker(
    categories: List<String>,
    selected: String,
    status: String,
    onSelectCategory: (String) -> Unit,
    onSelectStatus: (String) -> Unit,
    onManage: () -> Unit,
    onClose: () -> Unit,
) {
    PointaskDialog(
        title = "Pilih Kategori",
        confirmText = "Terapkan",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = "Tutup",
    ) {
        Text("Kategori", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AdminChip("Semua Kategori", selected == "semua") { onSelectCategory("semua") }
            categories.forEach { name -> AdminChip(name, selected == name) { onSelectCategory(name) } }
        }
        Text("Status", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AdminChip("Semua", status == "semua") { onSelectStatus("semua") }
            AdminChip("Aktif", status == "active") { onSelectStatus("active") }
            AdminChip("Nonaktif", status == "inactive") { onSelectStatus("inactive") }
        }
        AdminChip("Kelola Kategori", false, onManage)
    }
}

@Composable
private fun AdminTasksSummary(onStats: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp)
            .shadow(5.dp, RoundedCornerShape(14.dp), spotColor = Color(0xFF00124D).copy(alpha = .35f))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0B4FE8), Color(0xFF3A10B8), Color(0xFF7A18D0))))
            .border(1.dp, Color(0xFF62B9FF).copy(alpha = .45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.art_trophy), null, Modifier.size(36.dp))
        Column(Modifier.weight(1f).padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("Kelola Task dengan Mudah!", color = AdminOnDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text("Tambah, edit atau nonaktifkan task sesuai kebutuhan Anda.", color = AdminOnDark.copy(alpha = .86f), fontSize = 7.sp, maxLines = 2)
        }
        Row(
            Modifier.shadow(8.dp, RoundedCornerShape(11.dp), spotColor = Color(0xFFE7A500).copy(alpha = .55f))
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFFFC533), Color(0xFFFF9D00))))
                .border(1.dp, Color.White.copy(alpha = .70f), RoundedCornerShape(11.dp))
                .clickable(onClick = onStats).padding(horizontal = 5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Image(painterResource(R.drawable.admin_ic_chart), null, Modifier.size(14.dp))
            Text("Lihat Statistik", color = AdminNavy, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

private fun taskImage(category: String): Int = when (category.lowercase()) {
    "video" -> R.drawable.task_video
    "survey" -> R.drawable.task_survey
    "game" -> R.drawable.task_game
    "referral", "social", "share" -> R.drawable.task_share
    "event" -> R.drawable.task_event
    "app" -> R.drawable.task_game
    else -> R.drawable.nav_task
}

private fun isHttpUrl(value: String): Boolean =
    value.startsWith("https://", ignoreCase = true) || value.startsWith("http://", ignoreCase = true)

private fun taskDurationLabel(task: AdminTask): String = when {
    task.durationSeconds > 0 -> "${(task.durationSeconds / 60).coerceAtLeast(1)} Menit"
    task.durationDays > 0 -> "${task.durationDays} Hari"
    else -> "Tanpa Batas"
}

@Composable
private fun AdminTaskFormDialog(
    task: AdminTask,
    isNew: Boolean,
    categories: List<String>,
    onClose: () -> Unit,
    onDone: (String) -> Unit,
) {
    var title by remember { mutableStateOf(task.title) }
    var desc by remember { mutableStateOf(task.desc) }
    var category by remember { mutableStateOf(task.category.ifBlank { "video" }) }
    var points by remember { mutableStateOf(task.points.takeIf { it > 0 }?.toString().orEmpty()) }
    var url by remember { mutableStateOf(task.url) }
    var durationSeconds by remember { mutableStateOf(task.durationSeconds.takeIf { it > 0 }?.toString().orEmpty()) }
    var durationMinutes by remember {
        mutableStateOf(task.durationSeconds.takeIf { it > 0 }?.let { ((it + 59) / 60).coerceAtLeast(1) } ?: 1)
    }
    var packageName by remember { mutableStateOf(task.packageName) }
    var durationDays by remember { mutableStateOf(task.durationDays.takeIf { it > 0 }?.toString().orEmpty()) }
    var active by remember { mutableStateOf(task.active) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val isVideo = category == "video"
    val videoMinutes = durationMinutes.coerceIn(1, 120)
    val videoTitle = "TONTON VIDEO"

    AdminFormDialog(
        title = if (isNew) "Tambah Task Baru" else "Edit Task",
        onClose = onClose,
        saving = saving,
        error = error,
        onSave = {
            val reward = points.toLongOrNull() ?: 0L
            when {
                isVideo && youtubeVideoId(url) == null -> error = "URL video YouTube tidak valid."
                isVideo && reward <= 0 -> error = "Poin / reward wajib diisi."
                isVideo && desc.isBlank() -> error = "Keterangan wajib diisi."
                !isVideo && title.isBlank() -> error = "Nama task wajib diisi."
                !isVideo && reward <= 0 -> error = "Hadiah poin wajib diisi."
                !isVideo && category == "app" && (packageName.isBlank() || (durationDays.toIntOrNull() ?: 0) <= 0) ->
                    error = "Task aplikasi wajib memiliki package name dan durasi install."
                !isVideo && category == "app" && url.isNotBlank() && !isHttpUrl(url.trim()) ->
                    error = "URL aplikasi harus diawali http:// atau https://."
                else -> {
                    saving = true
                    val item = task.copy(
                        title = if (isVideo) videoTitle else title,
                        desc = desc,
                        category = category,
                        points = reward,
                        url = if (category == "share") task.url else url.trim(),
                        thumbnail = "",
                        icon = "",
                        durationSeconds = when {
                            isVideo -> videoMinutes * 60
                            category == "share" || category == "app" -> task.durationSeconds
                            else -> durationSeconds.toIntOrNull()?.coerceIn(0, 7200) ?: 0
                        },
                        packageName = if (category == "app") packageName else "",
                        durationDays = if (category == "app") durationDays.toIntOrNull()?.coerceIn(1, 365) ?: 0 else 0,
                        terms = if (isVideo) "" else task.terms,
                        verification = if (isVideo) "" else task.verification,
                        startAt = if (isVideo) 0L else task.startAt,
                        endAt = if (isVideo) 0L else task.endAt,
                        limit = if (isVideo) 0 else task.limit,
                        order = task.order,
                        active = active,
                    )
                    AdminStore.saveTask(item) { result ->
                        saving = false
                        when (result) {
                            is AdminResult.Success -> onDone(result.message)
                            is AdminResult.Error -> error = result.message
                        }
                    }
                }
            }
        },
    ) {
        Text("Kategori", color = Ink.copy(alpha = .78f), fontSize = 9.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            categories.forEach { name -> AdminChip(name, category == name) { category = name } }
        }
        if (isVideo) {
            AdminField("URL video / YouTube", url, { url = it })
            Text("Durasi tonton (menit)", color = Ink.copy(alpha = .78f), fontSize = 9.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val options = (listOf(1, 2, 3, 5, 10, 15, 30, 45, 60, 90, 120) + durationMinutes).distinct().sorted()
                options.forEach { minutes ->
                    AdminChip("$minutes Menit", durationMinutes == minutes) { durationMinutes = minutes }
                }
            }
            Text(
                "Video harus ditonton sampai durasi selesai. Reward otomatis muncul setelahnya.",
                color = PointaskMuted, fontSize = 9.sp,
            )
            AdminField("Poin / reward", points, { points = it.filter(Char::isDigit) })
            AdminField("Keterangan", desc, { desc = it }, singleLine = false)
        } else {
            AdminField("Nama task", title, { title = it })
            AdminField("Deskripsi", desc, { desc = it }, singleLine = false)
            AdminField("Hadiah poin", points, { points = it.filter(Char::isDigit) })
            if (category != "share" && category != "app") {
                AdminField("Link tujuan / URL", url, { url = it })
                AdminField("Durasi pengerjaan (detik)", durationSeconds, { durationSeconds = it.filter(Char::isDigit) })
            }
            if (category == "app") {
                AdminField("URL download / halaman aplikasi", url, { url = it })
                AdminField("Package name aplikasi", packageName, { packageName = it })
                AdminField("Durasi install (hari)", durationDays, { durationDays = it.filter(Char::isDigit) })
                Text(
                    "URL dipakai saat tombol Download/Buka Aplikasi ditekan. Jika kosong, aplikasi memakai tautan Play Store dari package name.",
                    color = PointaskMuted, fontSize = 9.sp,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Status aktif", Modifier.weight(1f), color = Ink.copy(alpha = .78f), fontSize = 9.sp)
            AdminChip(if (active) "Aktif" else "Nonaktif", active) { active = !active }
        }
    }
}


@Composable
private fun AdminCategoryDialog(categories: List<AdminCategory>, onClose: () -> Unit, onMessage: (String) -> Unit) {
    var editing by remember { mutableStateOf<AdminCategory?>(null) }
    var name by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    AdminFormDialog(
        title = "Kategori Task",
        onClose = onClose,
        onSave = {
            if (name.isBlank()) error = "Nama kategori wajib diisi."
            else {
                AdminStore.saveCategory(AdminCategory(editing?.id.orEmpty(), name, active, editing?.order ?: 0)) { result ->
                    if (result is AdminResult.Success) {
                        onMessage(result.message)
                        editing = null
                        name = ""
                        error = ""
                    } else error = (result as AdminResult.Error).message
                }
            }
        },
        saveText = if (editing == null) "Tambah" else "Simpan",
        error = error,
    ) {
        AdminField("Nama kategori baru / edit", name, { name = it })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Aktif", Modifier.weight(1f), color = Ink.copy(alpha = .78f), fontSize = 9.sp)
            AdminChip(if (active) "Ya" else "Tidak", active) { active = !active }
        }
        categories.forEach { category ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AdminGlass).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(category.name, Modifier.weight(1f), color = Ink, fontSize = 10.sp)
                Text(if (category.active) "Aktif" else "Nonaktif", color = if (category.active) AdminGreen else AdminRed, fontSize = 8.sp)
                Spacer(Modifier.width(5.dp))
                AdminChip("Edit", false) { editing = category; name = category.name; active = category.active }
                Spacer(Modifier.width(3.dp))
                AdminChip("Hapus", false) {
                    AdminStore.deleteCategory(category) { result ->
                        onMessage(if (result is AdminResult.Success) result.message else (result as AdminResult.Error).message)
                    }
                }
            }
        }
    }
}
