package com.altomedia.pointask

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val defaultCategories = listOf("video", "survey", "game", "app", "website", "social", "referral", "event", "custom")

@Composable
fun AdminTasksScreen(tasks: List<AdminTask>, categories: List<AdminCategory>) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("semua") }
    var status by remember { mutableStateOf("semua") }
    var limit by remember { mutableIntStateOf(20) }
    var editing by remember { mutableStateOf<AdminTask?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<AdminTask?>(null) }
    var managingCategories by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    val categoryNames = (categories.filter { it.active }.map { it.name } + defaultCategories).distinct()
    val filtered = tasks.filter { task ->
        val matchesQuery = query.isBlank() || task.title.contains(query, true) || task.desc.contains(query, true)
        val matchesCategory = category == "semua" || task.category == category
        val matchesStatus = when (status) {
            "active" -> task.active
            "inactive" -> !task.active
            else -> true
        }
        matchesQuery && matchesCategory && matchesStatus
    }.sortedWith(compareBy({ it.order }, { -it.createdAt }))
    val shown = filtered.take(limit)

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Kelola Task", "Buat, atur, dan pantau seluruh misi PoinTask") }
        item {
            AdminStatGrid(
                listOf(
                    Triple("Total Task", tasks.size.toString(), AdminBlue),
                    Triple("Task Aktif", tasks.count { it.active }.toString(), AdminGreen),
                    Triple("Task Nonaktif", tasks.count { !it.active }.toString(), AdminRed),
                    Triple("Total Hadiah", Rewards.formatPoints(tasks.sumOf { it.points }), AdminGold),
                ),
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AdminPrimaryButton("+ Tambah Task") { creating = true }
                AdminOutlineButton("Kategori") { managingCategories = true }
            }
        }
        item {
            AdminGlassCard {
                AdminField("Cari task", query, { query = it; limit = 20 })
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminChip("Semua", status == "semua") { status = "semua"; limit = 20 }
                    AdminChip("Aktif", status == "active") { status = "active"; limit = 20 }
                    AdminChip("Nonaktif", status == "inactive") { status = "inactive"; limit = 20 }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminChip("Semua Kategori", category == "semua") { category = "semua"; limit = 20 }
                    categoryNames.forEach { name -> AdminChip(name, category == name) { category = name; limit = 20 } }
                }
            }
        }
        if (message.isNotBlank()) item {
            AdminGlassCard { Text(message, color = if (message.startsWith("Gagal")) AdminRed else AdminGreen, fontSize = 10.sp) }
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
        item { Spacer(Modifier.height(8.dp)) }
    }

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
            title = "Hapus task ${task.title}?",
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
private fun AdminTaskCard(
    task: AdminTask,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    AdminGlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(task.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${task.category} · ${Rewards.formatPoints(task.points)} poin", color = AdminCyan, fontSize = 8.5.sp)
                Text(task.desc.ifBlank { "Tanpa deskripsi" }, color = Color.White.copy(alpha = .55f), fontSize = 8.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(if (task.active) "AKTIF" else "NONAKTIF", color = if (task.active) AdminGreen else AdminRed, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            AdminChip("Edit", false, onEdit)
            AdminChip(if (task.active) "Nonaktifkan" else "Aktifkan", false, onToggle)
            AdminChip("Duplikat", false, onDuplicate)
            AdminChip("Hapus", false, onDelete)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (task.durationSeconds > 0) Text("Durasi ${task.durationSeconds}s", color = Color.White.copy(alpha = .5f), fontSize = 8.sp)
            if (task.durationDays > 0) Text("Install ${task.durationDays} hari", color = Color.White.copy(alpha = .5f), fontSize = 8.sp)
            if (task.limit > 0) Text("Limit ${task.limit}", color = Color.White.copy(alpha = .5f), fontSize = 8.sp)
            Text("Order ${task.order}", color = Color.White.copy(alpha = .5f), fontSize = 8.sp)
        }
    }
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
    var thumbnail by remember { mutableStateOf(task.thumbnail) }
    var icon by remember { mutableStateOf(task.icon) }
    var durationSeconds by remember { mutableStateOf(task.durationSeconds.takeIf { it > 0 }?.toString().orEmpty()) }
    var packageName by remember { mutableStateOf(task.packageName) }
    var durationDays by remember { mutableStateOf(task.durationDays.takeIf { it > 0 }?.toString().orEmpty()) }
    var terms by remember { mutableStateOf(task.terms) }
    var verification by remember { mutableStateOf(task.verification) }
    var startAt by remember { mutableStateOf(if (task.startAt > 0) adminDate(task.startAt) else "") }
    var endAt by remember { mutableStateOf(if (task.endAt > 0) adminDate(task.endAt) else "") }
    var limit by remember { mutableStateOf(task.limit.takeIf { it > 0 }?.toString().orEmpty()) }
    var order by remember { mutableStateOf(task.order.toString()) }
    var active by remember { mutableStateOf(task.active) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AdminFormDialog(
        title = if (isNew) "Tambah Task Baru" else "Edit Task",
        onClose = onClose,
        saving = saving,
        error = error,
        onSave = {
            if (title.isBlank() || points.toLongOrNull() == null) {
                error = "Nama task dan hadiah poin wajib diisi."
            } else if (category == "app" && (packageName.isBlank() || (durationDays.toIntOrNull() ?: 0) <= 0)) {
                error = "Task aplikasi wajib memiliki package name dan durasi install."
            } else {
                saving = true
                val item = task.copy(
                    title = title,
                    desc = desc,
                    category = category,
                    points = points.toLongOrNull() ?: 0L,
                    url = url,
                    thumbnail = thumbnail,
                    icon = icon,
                    durationSeconds = durationSeconds.toIntOrNull()?.coerceIn(0, 7200) ?: 0,
                    packageName = packageName,
                    durationDays = durationDays.toIntOrNull()?.coerceIn(1, 365) ?: 0,
                    terms = terms,
                    verification = verification,
                    startAt = parseAdminDate(startAt),
                    endAt = parseAdminDate(endAt),
                    limit = limit.toLongOrNull() ?: 0,
                    order = order.toLongOrNull() ?: 0,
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
        },
    ) {
        AdminField("Nama task", title, { title = it })
        AdminField("Deskripsi", desc, { desc = it }, singleLine = false)
        Text("Kategori", color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            categories.forEach { name -> AdminChip(name, category == name) { category = name } }
        }
        AdminField("Hadiah poin", points, { points = it.filter(Char::isDigit) })
        AdminField("Link tujuan / URL", url, { url = it })
        AdminField("URL thumbnail / gambar", thumbnail, { thumbnail = it })
        AdminField("URL ikon (opsional)", icon, { icon = it })
        AdminField("Durasi pengerjaan (detik)", durationSeconds, { durationSeconds = it.filter(Char::isDigit) })
        if (category == "app") {
            AdminField("Package name aplikasi", packageName, { packageName = it })
            AdminField("Durasi install (hari)", durationDays, { durationDays = it.filter(Char::isDigit) })
        }
        AdminField("Ketentuan pengerjaan", terms, { terms = it }, singleLine = false)
        AdminField("Metode verifikasi", verification, { verification = it })
        AdminField("Jadwal mulai (dd MMM HH:mm, opsional)", startAt, { startAt = it })
        AdminField("Jadwal berakhir (dd MMM HH:mm, opsional)", endAt, { endAt = it })
        AdminField("Batas penyelesaian / kuota", limit, { limit = it.filter(Char::isDigit) })
        AdminField("Urutan tampil", order, { order = it.filter(Char::isDigit) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Status aktif", Modifier.weight(1f), color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
            AdminChip(if (active) "Aktif" else "Nonaktif", active) { active = !active }
        }
    }
}

private fun parseAdminDate(value: String): Long {
    if (value.isBlank()) return 0L
    return runCatching {
        val parsed = SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).apply { isLenient = true }.parse(value) ?: return@runCatching 0L
        val calendar = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.YEAR, Calendar.getInstance().get(Calendar.YEAR))
        }
        calendar.timeInMillis
    }.getOrDefault(0L)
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
            Text("Aktif", Modifier.weight(1f), color = Color.White.copy(alpha = .7f), fontSize = 9.sp)
            AdminChip(if (active) "Ya" else "Tidak", active) { active = !active }
        }
        categories.forEach { category ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AdminGlass).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(category.name, Modifier.weight(1f), color = Color.White, fontSize = 10.sp)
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
