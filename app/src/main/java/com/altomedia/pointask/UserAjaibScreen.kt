package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BotShape = RoundedCornerShape(18.dp)
private val BotSmallShape = RoundedCornerShape(12.dp)

private fun botTime(value: Long): String =
    if (value <= 0) "-" else SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date(value))

private fun botStatusColor(status: String): Color = when (status) {
    "active", "success", "connected" -> AdminGreen
    "paused", "rate-limit", "quota" -> AdminGold
    "error", "denied", "invalid-key", "connection-failed" -> AdminRed
    "idle" -> AdminBlue
    else -> PointaskMuted
}

private fun botStatusLabel(status: String): String = when (status) {
    "active" -> "AKTIF"
    "inactive" -> "NONAKTIF"
    "idle" -> "IDLE"
    "paused" -> "DIJEDA"
    "error" -> "ERROR"
    "success" -> "BERHASIL"
    "denied" -> "DITOLAK"
    "no-key" -> "BELUM ADA API KEY"
    "connected" -> "KONEKSI BERHASIL"
    "invalid-key" -> "API KEY TIDAK VALID"
    "rate-limit" -> "RATE LIMIT"
    "quota" -> "KUOTA HABIS"
    "model-unavailable" -> "MODEL TIDAK TERSEDIA"
    "connection-failed" -> "KONEKSI GAGAL"
    else -> status.uppercase()
}

private fun saveGeminiKeyWithFallback(
    apiKey: String,
    model: String,
    onDone: (Result<Map<String, Any?>>) -> Unit,
) {
    callBotFunction("saveGeminiKey", mapOf("apiKey" to apiKey, "model" to model)) { result ->
        if (result.exceptionOrNull() is BotFunctionMissingException) {
            saveGeminiKeyDirect(apiKey, model, onDone)
        } else {
            onDone(result)
        }
    }
}

private fun testGeminiWithFallback(onDone: (Result<Map<String, Any?>>) -> Unit) {
    callBotFunction("testGeminiConnection", emptyMap()) { result ->
        if (result.exceptionOrNull() is BotFunctionMissingException) {
            testGeminiConnectionDirect(onDone)
        } else {
            onDone(result)
        }
    }
}

private fun showGeminiTestResult(
    payload: Map<String, Any?>,
    onText: (String) -> Unit,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val status = payload["status"] as? String ?: "connection-failed"
    onText(botStatusLabel(status))
    if (status == "connected") {
        onMessage("Koneksi Gemini berhasil.")
    } else {
        onError(payload["message"] as? String ?: "Koneksi gagal.")
    }
}

private fun botVipLabel(level: Int): String = "VIP $level"

private fun botPermissionSummary(permissions: BotPermissions): String =
    botActivityKeys.filter { permissions.allowed(it.first) }.joinToString(", ") { it.second }.ifBlank { "Tidak ada" }

@Composable
fun UserAjaibScreen() {
    val data = rememberBotAdminData()
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var keyDialog by remember { mutableStateOf(false) }
    var detailBot by remember { mutableStateOf<BotUser?>(null) }
    var runBot by remember { mutableStateOf<BotUser?>(null) }
    var deleteBot by remember { mutableStateOf<BotUser?>(null) }
    var logsOpen by remember { mutableStateOf(false) }
    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    val global = data.globalPermissions
    val activeBots = data.bots.count { it.active }
    val inactiveBots = data.bots.count { !it.active }
    val running = data.bots.count { it.activityStatus == "active" }
    val idle = data.bots.count { it.activityStatus == "idle" }
    val paused = data.bots.count { it.activityStatus == "paused" }
    val vipCounts = (1..5).map { level -> data.bots.count { it.vipLevel == level } }

    LaunchedEffect(data.loaded, data.bots.size) {
        if (data.loaded) ensureBotUserProfiles(data.bots)
    }

    val latestData = rememberUpdatedState(data)
    LaunchedEffect(
        data.loaded,
        data.settings.autoRun,
        data.settings.stopped,
        data.settings.activityDelaySeconds,
        data.settings.maxActiveBots,
    ) {
        if (!data.loaded || !data.settings.autoRun || data.settings.stopped) return@LaunchedEffect
        while (true) {
            delay(data.settings.activityDelaySeconds * 1000L)
            val snapshot = latestData.value
            if (!snapshot.settings.autoRun || snapshot.settings.stopped || !snapshot.gemini.configured) continue
            val global = snapshot.globalPermissions
            val candidates = snapshot.bots.filter { bot ->
                val permissions = effectivePermissions(global, snapshot.permissions[bot.id])
                bot.active && bot.activityStatus != "paused" && bot.activityStatus != "active" &&
                    botActivityKeys.any { (key, _) -> permissions.allowed(key) }
            }.shuffled().take(snapshot.settings.maxActiveBots)
            candidates.forEach { bot ->
                val permissions = effectivePermissions(global, snapshot.permissions[bot.id])
                val activity = botActivityKeys.filter { (key, _) -> permissions.allowed(key) }.random().first
                runBotActivityWithFallback(bot, activity, permissions, snapshot.settings, snapshot.gemini) { }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        AdminSectionTitle(
            "USER AJAIB",
            "Generator dan manajemen akun bot internal berbasis Google Gemini.",
            R.drawable.dlg_robot,
        )
        if (data.error.isNotBlank()) Text(data.error, color = AdminRed, fontSize = 10.sp)
        if (message.isNotBlank()) {
            Text(
                message,
                color = AdminGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().background(Color(0xFFE9FBF2), BotSmallShape)
                    .border(1.dp, AdminGreen.copy(alpha = .30f), BotSmallShape).padding(8.dp),
            )
        }
        if (error.isNotBlank()) {
            Text(
                error,
                color = AdminRed,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().background(Color(0xFFFFEEF1), BotSmallShape)
                    .border(1.dp, AdminRed.copy(alpha = .30f), BotSmallShape).padding(8.dp),
            )
        }

        AdminGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.dlg_robot), null, Modifier.size(38.dp))
                Column(Modifier.weight(1f).padding(start = 7.dp)) {
                    Text("DASHBOARD USER AJAIB", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (data.loaded) "Statistik langsung dari database." else "Memuat data...",
                        color = PointaskMuted, fontSize = 9.5.sp,
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            AdminStatGrid(
                listOf(
                    Triple("Total Akun", data.bots.size.toString(), AdminBlue),
                    Triple("Akun Aktif", activeBots.toString(), AdminGreen),
                    Triple("Akun Nonaktif", inactiveBots.toString(), AdminRed),
                    Triple("VIP 1", vipCounts[0].toString(), AdminPurple),
                    Triple("VIP 2", vipCounts[1].toString(), AdminPurple),
                    Triple("VIP 3", vipCounts[2].toString(), AdminPurple),
                    Triple("VIP 4", vipCounts[3].toString(), AdminPurple),
                    Triple("VIP 5", vipCounts[4].toString(), AdminPurple),
                    Triple("Beraktivitas", running.toString(), AdminGreen),
                    Triple("Idle", idle.toString(), AdminBlue),
                    Triple("Dijeda", paused.toString(), AdminGold),
                    Triple("Request Gemini", data.gemini.totalRequests.toString(), AdminBlue),
                    Triple("Token Gemini", data.gemini.totalTokens.toString(), AdminCyan),
                    Triple("API Key", if (data.gemini.configured) "TERSIMPAN" else "BELUM", botStatusColor(data.gemini.status)),
                    Triple("Koneksi", botStatusLabel(data.gemini.status), botStatusColor(data.gemini.status)),
                ),
            )
        }

        GeminiSettingsCard(
            data = data,
            onEditKey = { keyDialog = true },
            onMessage = { message = it; error = "" },
            onError = { error = it; message = "" },
        )

        GeneratorCard(
            global = global,
            onMessage = { message = it; error = "" },
            onError = { error = it; message = "" },
        )

        GlobalPermissionsCard(
            global = global,
            onMessage = { message = it; error = "" },
            onError = { error = it; message = "" },
        )

        BotListCard(
            data = data,
            global = global,
            selectMode = selectMode,
            selected = selected,
            onToggleSelectMode = {
                val next = !selectMode
                selectMode = next
                if (!next) selected = emptySet()
            },
            onToggleSelected = { id ->
                selected = if (id in selected) selected - id else selected + id
            },
            onSelectAll = { ids -> selected = ids },
            onClearSelection = { selected = emptySet() },
            onDetail = { detailBot = it },
            onRun = { runBot = it },
            onDelete = { deleteBot = it },
            onLogs = { logsOpen = true },
            onMessage = { message = it; error = "" },
            onError = { error = it; message = "" },
        )

        AdminGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("RIWAYAT AKTIVITAS", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Log aktivitas bot dan penolakan izin backend.", color = PointaskMuted, fontSize = 9.sp)
                }
                AdminOutlineButton("Lihat semua") { logsOpen = true }
            }
            if (data.logs.isEmpty()) {
                Text("Belum ada aktivitas tercatat.", color = PointaskMuted, fontSize = 10.sp)
            } else {
                data.logs.take(8).forEach { log ->
                    Row(
                        Modifier.fillMaxWidth().background(AdminSoft, BotSmallShape)
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${log.botName.ifBlank { "Bot" }} · ${botPermissionLabel(log.activityType)}",
                                color = Ink, fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                log.result.ifBlank { log.errorMessage }.ifBlank { "-" },
                                color = PointaskMuted, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            botStatusLabel(log.activityStatus),
                            color = botStatusColor(log.activityStatus), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        BotSettingsCard(
            settings = data.settings,
            onMessage = { message = it; error = "" },
            onError = { error = it; message = "" },
        )
    }

    if (keyDialog) {
        GeminiKeyDialog(
            configured = data.gemini.configured,
            model = data.gemini.model,
            onClose = { keyDialog = false },
            onMessage = { message = it; error = ""; keyDialog = false },
            onError = { error = it; message = "" },
        )
    }
    detailBot?.let { bot ->
        BotDetailDialog(
            bot = bot,
            global = global,
            permissions = data.permissions[bot.id] ?: global,
            onClose = { detailBot = null },
            onDelete = { detailBot = null; deleteBot = bot },
            onRun = { detailBot = null; runBot = bot },
            onMessage = { message = it; error = "" },
            onError = { error = it; message = "" },
        )
    }
    runBot?.let { bot ->
        RunBotActivityDialog(
            bot = bot,
            permissions = effectivePermissions(global, data.permissions[bot.id]),
            settings = data.settings,
            gemini = data.gemini,
            onClose = { runBot = null },
            onMessage = { message = it; error = "" },
            onError = { error = it; message = "" },
        )
    }
    deleteBot?.let { bot ->
        AdminConfirmDialog(
            title = "Hapus akun bot?",
            message = "Akun ${bot.name} (@${bot.username}) akan dihapus dari database. Riwayat log tetap disimpan untuk audit.",
            confirmText = "Hapus",
            danger = true,
            onDismiss = { deleteBot = null },
            onConfirm = {
                deleteBot = null
                deleteBotAccount(bot.id) { result ->
                    result.onSuccess { message = "Akun ${bot.name} dihapus."; error = "" }
                        .onFailure { error = it.message ?: "Gagal menghapus akun."; message = "" }
                }
            },
        )
    }
    if (logsOpen) {
        BotLogsDialog(logs = data.logs) { logsOpen = false }
    }
}

@Composable
private fun GeminiSettingsCard(
    data: BotAdminData,
    onEditKey: () -> Unit,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var testing by remember { mutableStateOf(false) }
    var testText by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(data.gemini.model) }
    var savingModel by remember { mutableStateOf(false) }
    LaunchedEffect(data.gemini.model) { model = data.gemini.model }

    AdminGlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.admin_ic_lock), null, Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(start = 7.dp)) {
                Text("PENGATURAN GEMINI API", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (data.gemini.localMode) "Mode gratis: API Key disimpan di node admin-only, bukan Secret Manager."
                    else "API Key disimpan di Secret Manager, bukan di database/frontend.",
                    color = PointaskMuted, fontSize = 8.5.sp,
                )
            }
            Text(
                botStatusLabel(data.gemini.status),
                color = botStatusColor(data.gemini.status), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            "API KEY: ${if (data.gemini.configured) data.gemini.masked.ifBlank { "••••••••" } else "BELUM ADA"}",
            color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        )
        if (data.gemini.lastError.isNotBlank()) {
            Text(data.gemini.lastError, color = AdminRed, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        AdminField("Model Gemini", model, { model = it })
        AdminPrimaryButton(if (data.gemini.configured) "EDIT API KEY" else "SIMPAN API KEY", enabled = !testing) {
            onEditKey()
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AdminOutlineButton("TEST KONEKSI", enabled = !testing) {
                testing = true
                testText = "MEMERIKSA KONEKSI..."
                testGeminiWithFallback { result ->
                    testing = false
                    result.onSuccess { payload ->
                        showGeminiTestResult(payload, { testText = it }, onMessage, onError)
                    }.onFailure { onError(it.message ?: "Koneksi Gemini gagal.") }
                }
            }
            AdminOutlineButton("SIMPAN MODEL", enabled = !savingModel && model.isNotBlank()) {
                savingModel = true
                saveGeminiKeyWithFallback("", model.trim()) { result ->
                    savingModel = false
                    result.onSuccess { onMessage("Model Gemini disimpan: ${it["model"] ?: model}") }
                        .onFailure { onError(it.message ?: "Gagal menyimpan model.") }
                }
            }
        }
        if (testing) LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(BotSmallShape), color = AdminBlue)
        if (testText.isNotBlank()) {
            Text(testText, color = if (testText == "KONEKSI BERHASIL") AdminGreen else AdminGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "Model default: $DEFAULT_GEMINI_MODEL. Gunakan model free tier yang masih tersedia. Kuota resmi dicek di Google AI Studio.",
            color = PointaskMuted, fontSize = 8.5.sp,
        )
    }
}

@Composable
private fun GeneratorCard(
    global: BotPermissions,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var count by remember { mutableStateOf("5") }
    var vip by remember { mutableIntStateOf(1) }
    var generating by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) }
    var resultText by remember { mutableStateOf("") }
    val steps = listOf(
        "Menyiapkan generator",
        "Membuat identitas",
        "Memeriksa keunikan nama",
        "Memeriksa keunikan email",
        "Membuat profil AI",
        "Menyimpan data",
        "Menyelesaikan pembuatan akun",
    )
    LaunchedEffect(generating) {
        if (!generating) return@LaunchedEffect
        while (generating) {
            delay(650)
            step = (step + 1).coerceAtMost(steps.lastIndex)
        }
    }

    AdminGlassCard {
        Text("GENERATOR USER AJAIB", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text("Buat akun bot dengan identitas acak, karakter AI, dan izin global yang berlaku.", color = PointaskMuted, fontSize = 9.sp)
        AdminField("Jumlah user", count, { count = it.filter(Char::isDigit) })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(1, 5, 10, 20, 50, 100).forEach { value ->
                AdminChip(value.toString(), count == value.toString()) { count = value.toString() }
            }
        }
        Text("Level VIP untuk seluruh akun dalam proses ini", color = Ink.copy(alpha = .78f), fontSize = 9.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (1..5).forEach { level -> AdminChip(botVipLabel(level), vip == level) { vip = level } }
        }
        if (generating) {
            LinearProgressIndicator(
                progress = { (step + 1f) / steps.size },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(BotSmallShape),
                color = AdminBlue,
            )
            Text("${steps[step]}...", color = AdminBlue, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        }
        if (resultText.isNotBlank()) Text(resultText, color = AdminGreen, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        AdminPrimaryButton(if (generating) "MEMBUAT..." else "HASILKAN", enabled = !generating) {
            val n = count.toIntOrNull()
            if (n == null || n !in 1..100) {
                onError("Jumlah akun harus 1 sampai 100.")
            } else {
                generating = true
                step = 0
                resultText = ""
                generateBotUsersWithFallback(n, vip, global) { result ->
                    generating = false
                    step = steps.lastIndex
                    result.onSuccess { payload ->
                        val created = (payload["created"] as? Number)?.toInt() ?: n
                        val failed = (payload["failed"] as? Number)?.toInt() ?: 0
                        resultText = "Berhasil: $created akun · Gagal: $failed"
                        onMessage("$created akun USER AJAIB berhasil dibuat.")
                    }.onFailure {
                        onError(it.message ?: "Gagal membuat akun.")
                    }
                }
            }
        }
        Text("Maksimal 100 akun per proses. Identitas duplikat akan dicoba ulang otomatis.", color = PointaskMuted, fontSize = 8.5.sp)
    }
}

@Composable
private fun GlobalPermissionsCard(
    global: BotPermissions,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(global) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(global) { draft = global }

    AdminGlassCard {
        Text("PENGATURAN IZIN AKTIVITAS", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text("Global menjadi batas maksimum. Izin per akun tidak dapat melebihi global.", color = PointaskMuted, fontSize = 9.sp)
        botActivityKeys.forEach { (key, label) ->
            BotPermissionCheck(
                label = label,
                description = botActivityDescription(key),
                checked = draft.allowed(key),
                enabled = true,
            ) { draft = draft.with(key, it) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            AdminOutlineButton("AKTIFKAN SEMUA") { draft = draft.all(true) }
            AdminOutlineButton("NONAKTIFKAN SEMUA") { draft = draft.all(false) }
            AdminOutlineButton("RESET") { draft = BotPermissions() }
            AdminOutlineButton("SIMPAN", enabled = !saving) {
                saving = true
                FirebaseDatabase.getInstance().getReference("botGlobalPermissions").setValue(
                    mapOf(
                        "checkin" to draft.checkin,
                        "task" to draft.task,
                        "watch" to draft.watch,
                        "bonus" to draft.bonus,
                        "exchangePoints" to draft.exchangePoints,
                        "editProfile" to draft.editProfile,
                        "referral" to draft.referral,
                        "updatedAt" to System.currentTimeMillis(),
                    ),
                ).addOnSuccessListener { saving = false; onMessage("Pengaturan izin global disimpan.") }
                    .addOnFailureListener { saving = false; onError(it.message ?: "Gagal menyimpan izin global.") }
            }
        }
    }
}

private fun botActivityDescription(key: String): String = when (key) {
    "checkin" -> "Bot boleh menjalankan check-in sesuai aturan aplikasi."
    "task" -> "Bot boleh membuka dan menguji alur tugas internal."
    "watch" -> "Bot boleh melakukan task nonton video dan iklan seperti pengguna nyata."
    "bonus" -> "Bot boleh membuka halaman bonus untuk pengujian tampilan."
    "exchangePoints" -> "Bot boleh menguji alur tukar poin dalam simulasi internal."
    "editProfile" -> "Bot boleh memperbarui profil internalnya."
    "referral" -> "Bot boleh membuka halaman referral untuk pengujian."
    else -> ""
}

@Composable
private fun BotListCard(
    data: BotAdminData,
    global: BotPermissions,
    selectMode: Boolean,
    selected: Set<String>,
    onToggleSelectMode: () -> Unit,
    onToggleSelected: (String) -> Unit,
    onSelectAll: (Set<String>) -> Unit,
    onClearSelection: () -> Unit,
    onDetail: (BotUser) -> Unit,
    onRun: (BotUser) -> Unit,
    onDelete: (BotUser) -> Unit,
    onLogs: () -> Unit,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("semua") }
    var visible by remember { mutableIntStateOf(20) }
    var bulkPermissionsOpen by remember { mutableStateOf(false) }

    val filtered = data.bots.filter { bot ->
        val matchesSearch = search.isBlank() ||
            bot.name.contains(search, true) ||
            bot.username.contains(search, true) ||
            bot.email.contains(search, true) ||
            bot.id.contains(search, true)
        val matchesFilter = when (filter) {
            "semua" -> true
            "aktif" -> bot.active
            "nonaktif" -> !bot.active
            "beraktivitas" -> bot.activityStatus == "active"
            "idle" -> bot.activityStatus == "idle"
            "dijeda" -> bot.activityStatus == "paused"
            else -> filter.startsWith("vip") && bot.vipLevel == filter.removePrefix("vip").toIntOrNull()
        }
        matchesSearch && matchesFilter
    }
    val shown = filtered.take(visible)

    AdminGlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("DAFTAR USER AJAIB", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Text("${filtered.size} akun cocok · ${data.bots.size} total", color = PointaskMuted, fontSize = 9.sp)
            }
            AdminOutlineButton(if (selectMode) "Batal pilih" else "Pilih") { onToggleSelectMode() }
            Spacer(Modifier.width(5.dp))
            AdminOutlineButton("Riwayat") { onLogs() }
        }
        AdminField("Cari nama / username / email / ID", search, { search = it; visible = 20 })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("semua", "vip1", "vip2", "vip3", "vip4", "vip5", "aktif", "nonaktif", "beraktivitas", "idle", "dijeda").forEach { key ->
                AdminChip(
                    when (key) {
                        "semua" -> "Semua"
                        "aktif" -> "Aktif"
                        "nonaktif" -> "Nonaktif"
                        "beraktivitas" -> "Beraktivitas"
                        "idle" -> "Idle"
                        "dijeda" -> "Dijeda"
                        else -> key.uppercase()
                    },
                    filter == key,
                ) { filter = key; visible = 20 }
            }
        }
        if (selectMode) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val allFilteredSelected = filtered.isNotEmpty() && filtered.all { it.id in selected }
                AdminOutlineButton(if (allFilteredSelected) "Batal semua" else "Pilih semua") {
                    if (allFilteredSelected) onClearSelection()
                    else onSelectAll(filtered.map { it.id }.toSet())
                }
                Text(
                    "${selected.size} dipilih",
                    color = PointaskMuted, fontSize = 8.5.sp,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
        if (selectMode && selected.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                AdminOutlineButton("Aktifkan") { bulkBotUpdate(selected, "accountStatus", "active", onMessage, onError) }
                AdminOutlineButton("Nonaktifkan") { bulkBotUpdate(selected, "accountStatus", "inactive", onMessage, onError) }
                AdminOutlineButton("Jeda") { bulkBotUpdate(selected, "activityStatus", "paused", onMessage, onError) }
                AdminOutlineButton("Lanjutkan") { bulkBotUpdate(selected, "activityStatus", "idle", onMessage, onError) }
                AdminOutlineButton("Izin") { bulkPermissionsOpen = true }
                AdminOutlineButton("Hapus") { selected.forEach { id -> deleteBotAccount(id) {} }; onMessage("${selected.size} akun dihapus.") }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("VIP massal:", color = PointaskMuted, fontSize = 8.5.sp, modifier = Modifier.align(Alignment.CenterVertically))
                (1..5).forEach { level ->
                    AdminChip(botVipLabel(level), false) {
                        bulkBotUpdate(selected, "vipLevel", level, onMessage, onError)
                    }
                }
            }
        }
        if (data.bots.isEmpty()) {
            Text("Belum ada akun USER AJAIB. Gunakan generator di atas.", color = PointaskMuted, fontSize = 10.sp)
        } else if (filtered.isEmpty()) {
            Text("Tidak ada akun yang cocok dengan pencarian/filter.", color = PointaskMuted, fontSize = 10.sp)
        }
        shown.forEach { bot ->
            BotCard(
                bot = bot,
                effective = effectivePermissions(global, data.permissions[bot.id]),
                selected = bot.id in selected,
                selectMode = selectMode,
                onToggleSelected = { onToggleSelected(bot.id) },
                onDetail = { onDetail(bot) },
                onRun = { onRun(bot) },
                onDelete = { onDelete(bot) },
            )
        }
        if (filtered.size > shown.size) {
            AdminOutlineButton("Muat ${minOf(20, filtered.size - shown.size)} akun lagi") { visible += 20 }
        }
    }

    if (bulkPermissionsOpen) {
        BulkPermissionsDialog(
            global = global,
            count = selected.size,
            onClose = { bulkPermissionsOpen = false },
            onSave = { perms ->
                val updates: MutableMap<String, Any?> = mutableMapOf()
                selected.forEach { id -> updates["botActivityPermissions/$id"] = perms.toMap(id) }
                FirebaseDatabase.getInstance().reference.updateChildren(updates)
                    .addOnSuccessListener {
                        bulkPermissionsOpen = false
                        onMessage("Izin ${selected.size} akun diperbarui.")
                    }
                    .addOnFailureListener { onError(it.message ?: "Gagal memperbarui izin massal.") }
            },
        )
    }
}

@Composable
private fun BotCard(
    bot: BotUser,
    effective: BotPermissions,
    selected: Boolean,
    selectMode: Boolean,
    onToggleSelected: () -> Unit,
    onDetail: () -> Unit,
    onRun: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(BotShape)
            .background(if (selected) Color(0xFFEAF2FF) else Color.White)
            .border(1.dp, if (selected) AdminBlue.copy(alpha = .45f) else AdminBorder, BotShape)
            .padding(7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (selectMode) {
            Checkbox(checked = selected, onCheckedChange = { onToggleSelected() })
        }
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3D9BFF), Color(0xFF6E22DA)))),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.dlg_robot), null, Modifier.size(38.dp), contentScale = ContentScale.Fit)
        }
        Column(Modifier.weight(1f).padding(horizontal = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(bot.name, color = Ink, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                Text(
                    botVipLabel(bot.vipLevel),
                    color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(AdminPurple).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Text("@${bot.username} · ${bot.email}", color = PointaskMuted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Izin: ${botPermissionSummary(effective)}", color = Ink.copy(alpha = .72f), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                BotStatusPill(botStatusLabel(bot.accountStatus), botStatusColor(bot.accountStatus))
                BotStatusPill(botStatusLabel(bot.activityStatus), botStatusColor(bot.activityStatus))
                Text("${bot.activityCount} aktivitas · ${bot.totalTokens} token", color = PointaskMuted, fontSize = 7.5.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AdminOutlineButton("Detail") { onDetail() }
            AdminOutlineButton("Jalankan") { onRun() }
            TextButton(onClick = onDelete, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                Text("Hapus", color = AdminRed, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BotStatusPill(text: String, color: Color) {
    Text(
        text,
        color = color, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = .12f))
            .border(1.dp, color.copy(alpha = .28f), RoundedCornerShape(50)).padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun BotDetailDialog(
    bot: BotUser,
    global: BotPermissions,
    permissions: BotPermissions,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onRun: () -> Unit,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var name by remember(bot.id) { mutableStateOf(bot.name) }
    var username by remember(bot.id) { mutableStateOf(bot.username) }
    var bio by remember(bot.id) { mutableStateOf(bot.bio) }
    var characterName by remember(bot.id) { mutableStateOf(bot.characterName) }
    var personality by remember(bot.id) { mutableStateOf(bot.aiPersonality) }
    var instruction by remember(bot.id) { mutableStateOf(bot.aiInstruction) }
    var style by remember(bot.id) { mutableStateOf(bot.languageStyle) }
    var activityLevel by remember(bot.id) { mutableStateOf(bot.activityLevel) }
    var topics by remember(bot.id) { mutableStateOf(bot.topics) }
    var responseStyle by remember(bot.id) { mutableStateOf(bot.responseStyle) }
    var vip by remember(bot.id) { mutableIntStateOf(bot.vipLevel) }
    var accountStatus by remember(bot.id) { mutableStateOf(bot.accountStatus) }
    var activityStatus by remember(bot.id) { mutableStateOf(bot.activityStatus) }
    var perms by remember(bot.id) { mutableStateOf(permissions) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AdminFormDialog(
        title = "Detail ${bot.name}",
        onClose = onClose,
        onSave = {
            if (name.isBlank() || username.isBlank()) {
                error = "Nama dan username wajib diisi."
            } else {
                saving = true
                val updates = mapOf(
                    "botUsers/${bot.id}/name" to name.trim(),
                    "botUsers/${bot.id}/username" to username.trim(),
                    "botUsers/${bot.id}/bio" to bio.trim(),
                    "botUsers/${bot.id}/characterName" to characterName.trim(),
                    "botUsers/${bot.id}/aiPersonality" to personality.trim(),
                    "botUsers/${bot.id}/aiInstruction" to instruction.trim(),
                    "botUsers/${bot.id}/languageStyle" to style.trim(),
                    "botUsers/${bot.id}/activityLevel" to activityLevel.trim(),
                    "botUsers/${bot.id}/topics" to topics.trim(),
                    "botUsers/${bot.id}/responseStyle" to responseStyle.trim(),
                    "botUsers/${bot.id}/vipLevel" to vip,
                    "botUsers/${bot.id}/accountStatus" to accountStatus,
                    "botUsers/${bot.id}/activityStatus" to activityStatus,
                    "botUsers/${bot.id}/updatedAt" to System.currentTimeMillis(),
                    "botActivityPermissions/${bot.id}" to perms.toMap(bot.id),
                )
                FirebaseDatabase.getInstance().reference.updateChildren(updates)
                    .addOnSuccessListener { saving = false; onMessage("Detail ${name.trim()} disimpan."); onClose() }
                    .addOnFailureListener { saving = false; error = it.message ?: "Gagal menyimpan detail bot." }
            }
        },
        saveText = "Simpan Perubahan",
        saving = saving,
        error = error,
    ) {
        Text("ID: ${bot.id}", color = PointaskMuted, fontSize = 8.5.sp)
        AdminField("Nama", name, { name = it })
        AdminField("Username", username, { username = it })
        AdminField("Email internal", bot.email, { })
        AdminField("Bio profil", bio, { bio = it }, singleLine = false)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (1..5).forEach { level -> AdminChip(botVipLabel(level), vip == level) { vip = level } }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            AdminChip("Akun Aktif", accountStatus == "active") { accountStatus = "active" }
            AdminChip("Akun Nonaktif", accountStatus == "inactive") { accountStatus = "inactive" }
            AdminChip("Idle", activityStatus == "idle") { activityStatus = "idle" }
            AdminChip("Dijeda", activityStatus == "paused") { activityStatus = "paused" }
        }
        AdminField("Nama karakter AI", characterName, { characterName = it })
        AdminField("Kepribadian", personality, { personality = it })
        AdminField("Gaya bahasa", style, { style = it })
        AdminField("Tingkat keaktifan", activityLevel, { activityLevel = it })
        AdminField("Topik interaksi", topics, { topics = it })
        AdminField("Pola respons", responseStyle, { responseStyle = it })
        AdminField("Instruksi AI", instruction, { instruction = it }, singleLine = false)
        Text("IZIN AKTIVITAS PER AKUN", color = Ink, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
        botActivityKeys.forEach { (key, label) ->
            val globalAllowed = global.allowed(key)
            BotPermissionCheck(
                label = label,
                description = if (globalAllowed) botActivityDescription(key) else "Dibatasi oleh pengaturan global.",
                checked = globalAllowed && perms.allowed(key),
                enabled = globalAllowed,
            ) { perms = perms.with(key, it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AdminOutlineButton("Jalankan Aktivitas") { onRun() }
            AdminOutlineButton("Hapus Akun") { onDelete() }
        }
    }
}

@Composable
private fun RunBotActivityDialog(
    bot: BotUser,
    permissions: BotPermissions,
    settings: BotSettings,
    gemini: GeminiStatus,
    onClose: () -> Unit,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val allowed = botActivityKeys.filter { permissions.allowed(it.first) }

    PointaskDialog(
        title = "Jalankan ${bot.name}",
        confirmText = "Tutup",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = null,
        confirmEnabled = !running,
    ) {
        Text(
            if (gemini.localMode) "Mode gratis: aktivitas dijalankan langsung dari aplikasi admin setelah izin efektif diperiksa."
            else "Backend akan memeriksa izin efektif sebelum memanggil Gemini.",
            color = PointaskMuted, fontSize = 9.sp,
        )
        if (allowed.isEmpty()) {
            Text("Tidak ada aktivitas yang diizinkan. Periksa izin global dan per akun.", color = AdminRed, fontSize = 10.sp)
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                allowed.forEach { (key, label) ->
                    AdminChip(label, false) {
                        running = true
                        result = ""
                        error = ""
                        runBotActivityWithFallback(bot, key, permissions, settings, gemini) { outcome ->
                            running = false
                            outcome.onSuccess {
                                val text = it["message"] as? String ?: "Aktivitas selesai."
                                val tokens = (it["tokens"] as? Number)?.toLong() ?: 0L
                                result = "$text\nToken: $tokens"
                                onMessage("Aktivitas ${botPermissionLabel(key)} selesai.")
                            }.onFailure {
                                error = it.message ?: "Aktivitas gagal."
                                onError(error)
                            }
                        }
                    }
                }
            }
        }
        if (running) LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(BotSmallShape), color = AdminBlue)
        if (result.isNotBlank()) Text(result, color = Ink, fontSize = 10.sp)
        if (error.isNotBlank()) Text(error, color = AdminRed, fontSize = 9.5.sp)
    }
}

@Composable
private fun BotLogsDialog(logs: List<BotActivityLog>, onClose: () -> Unit) {
    PointaskDialog(
        title = "Riwayat Aktivitas USER AJAIB",
        confirmText = "Tutup",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = null,
    ) {
        if (logs.isEmpty()) {
            Text("Belum ada log.", color = PointaskMuted, fontSize = 10.sp)
        } else {
            logs.take(80).forEach { log ->
                Column(
                    Modifier.fillMaxWidth().background(AdminSoft, BotSmallShape).padding(7.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${log.botName.ifBlank { "Bot" }} · ${botPermissionLabel(log.activityType)}",
                            Modifier.weight(1f), color = Ink, fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(botStatusLabel(log.activityStatus), color = botStatusColor(log.activityStatus), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(botTime(log.createdAt), color = PointaskMuted, fontSize = 8.sp)
                    if (log.result.isNotBlank()) Text(log.result, color = Ink, fontSize = 8.5.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (log.errorMessage.isNotBlank()) Text(log.errorMessage, color = AdminRed, fontSize = 8.5.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (log.tokenUsage > 0) Text("Token: ${log.tokenUsage}", color = PointaskMuted, fontSize = 8.sp)
                }
            }
        }
    }
}

@Composable
private fun BotSettingsCard(
    settings: BotSettings,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var perMinute by remember { mutableStateOf(settings.requestsPerMinute.toString()) }
    var perDay by remember { mutableStateOf(settings.requestsPerDay.toString()) }
    var delay by remember { mutableStateOf(settings.activityDelaySeconds.toString()) }
    var maxBots by remember { mutableStateOf(settings.maxActiveBots.toString()) }
    var maxTokens by remember { mutableStateOf(settings.maxTokensPerRequest.toString()) }
    var autoRun by remember { mutableStateOf(settings.autoRun) }
    var stopped by remember { mutableStateOf(settings.stopped) }
    LaunchedEffect(settings) {
        perMinute = settings.requestsPerMinute.toString()
        perDay = settings.requestsPerDay.toString()
        delay = settings.activityDelaySeconds.toString()
        maxBots = settings.maxActiveBots.toString()
        maxTokens = settings.maxTokensPerRequest.toString()
        autoRun = settings.autoRun
        stopped = settings.stopped
    }

    AdminGlassCard {
        Text("BATAS PENGGUNAAN GEMINI GRATIS", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text("Antrean, retry, dan penghentian kuota diproses aplikasi/backend. Kuota resmi tetap dicek di Google AI Studio.", color = PointaskMuted, fontSize = 8.5.sp)
        AdminField("Maksimal request per menit", perMinute, { perMinute = it.filter(Char::isDigit) })
        AdminField("Maksimal request per hari", perDay, { perDay = it.filter(Char::isDigit) })
        AdminField("Jeda aktivitas bot (detik)", delay, { delay = it.filter(Char::isDigit) })
        AdminField("Maksimal bot aktif bersamaan", maxBots, { maxBots = it.filter(Char::isDigit) })
        AdminField("Batas token per permintaan", maxTokens, { maxTokens = it.filter(Char::isDigit) })
        BotPermissionCheck(
            label = "Jalankan USER AJAIB otomatis",
            description = "Bot aktif memilih dan menjalankan aktivitas sendiri setiap jeda di atas.",
            checked = autoRun,
            enabled = true,
        ) { autoRun = it }
        BotPermissionCheck(
            label = "Hentikan seluruh aktivitas AI",
            description = "Jika aktif, backend menolak semua permintaan aktivitas bot.",
            checked = stopped,
            enabled = true,
        ) { stopped = it }
        AdminPrimaryButton("SIMPAN PENGATURAN") {
            val next = BotSettings(
                requestsPerMinute = perMinute.toIntOrNull()?.coerceIn(1, 60) ?: 10,
                requestsPerDay = perDay.toIntOrNull()?.coerceIn(1, 5000) ?: 200,
                activityDelaySeconds = delay.toIntOrNull()?.coerceIn(5, 3600) ?: 60,
                maxActiveBots = maxBots.toIntOrNull()?.coerceIn(1, 100) ?: 5,
                maxTokensPerRequest = maxTokens.toIntOrNull()?.coerceIn(64, 4096) ?: 512,
                autoRun = autoRun,
                stopped = stopped,
            )
            FirebaseDatabase.getInstance().getReference("botSettings").setValue(next.toMap())
                .addOnSuccessListener { onMessage("Batas penggunaan Gemini disimpan.") }
                .addOnFailureListener { onError(it.message ?: "Gagal menyimpan pengaturan.") }
        }
        AdminOutlineButton(if (stopped) "JALANKAN KEMBALI" else "HENTIKAN SEMUA") {
            stopped = !stopped
            FirebaseDatabase.getInstance().getReference("botSettings/stopped").setValue(stopped)
                .addOnSuccessListener { onMessage(if (stopped) "Seluruh aktivitas AI dihentikan." else "Aktivitas AI dijalankan kembali.") }
                .addOnFailureListener { onError(it.message ?: "Gagal mengubah status.") }
        }
    }
}

@Composable
private fun BotPermissionCheck(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(BotSmallShape)
            .background(if (enabled) Color.White else Color(0xFFF1F2F7))
            .border(1.dp, if (checked) AdminBlue.copy(alpha = .35f) else AdminBorder, BotSmallShape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = AdminBlue, uncheckedColor = AdminStroke),
        )
        Column(Modifier.weight(1f)) {
            Text(label, color = if (enabled) Ink else PointaskMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            Text(description, color = PointaskMuted, fontSize = 8.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GeminiKeyDialog(
    configured: Boolean,
    model: String,
    onClose: () -> Unit,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    var key by remember { mutableStateOf("") }
    var modelValue by remember { mutableStateOf(model) }
    var visible by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AdminFormDialog(
        title = if (configured) "Edit API Key Gemini" else "Simpan API Key Gemini",
        onClose = onClose,
        onSave = {
            if (!configured && key.trim().length < 20) {
                error = "Masukkan API Key Gemini yang valid."
            } else {
                saving = true
                saveGeminiKeyWithFallback(key.trim(), modelValue.trim()) { result ->
                    saving = false
                    result.onSuccess { onMessage("API Key Gemini tersimpan dan aktif."); onClose() }
                        .onFailure { error = it.message ?: "Gagal menyimpan API Key." }
                }
            }
        },
        saveText = if (configured) "SIMPAN PERUBAHAN" else "SIMPAN API KEY",
        saving = saving,
        error = error,
    ) {
        Text(
            "API Key hanya bisa dibaca admin. Pada paket gratis, key disimpan di database admin-only; upgrade Blaze untuk Secret Manager.",
            color = PointaskMuted, fontSize = 9.sp,
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(if (configured) "API Key baru (opsional)" else "API Key Gemini", fontSize = 10.sp) },
            placeholder = { Text("Masukkan API Key Gemini", fontSize = 10.sp) },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { visible = !visible }) {
                    Text(if (visible) "Sembunyikan" else "Lihat", color = Brand, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.material3.LocalTextStyle.current.copy(color = Ink, fontSize = 12.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Brand,
                unfocusedBorderColor = AdminBorder,
                focusedLabelColor = Brand,
                unfocusedLabelColor = PointaskMuted,
                cursorColor = Brand,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
            ),
        )
        AdminField("Model Gemini", modelValue, { modelValue = it })
        Text("Ganti API Key tidak menghapus akun bot. API Key lama tetap dipakai jika penyimpanan baru gagal.", color = PointaskMuted, fontSize = 8.5.sp)
    }
}

@Composable
private fun BulkPermissionsDialog(
    global: BotPermissions,
    count: Int,
    onClose: () -> Unit,
    onSave: (BotPermissions) -> Unit,
) {
    var perms by remember { mutableStateOf(global) }
    AdminFormDialog(
        title = "Izin $count akun terpilih",
        onClose = onClose,
        onSave = { onSave(perms) },
        saveText = "Simpan Izin",
    ) {
        Text("Izin per akun tidak dapat melebihi batas global.", color = PointaskMuted, fontSize = 9.sp)
        botActivityKeys.forEach { (key, label) ->
            val allowed = global.allowed(key)
            BotPermissionCheck(
                label = label,
                description = if (allowed) botActivityDescription(key) else "Dibatasi oleh pengaturan global.",
                checked = allowed && perms.allowed(key),
                enabled = allowed,
            ) { perms = perms.with(key, it) }
        }
    }
}

private fun bulkBotUpdate(
    ids: Set<String>,
    field: String,
    value: Any,
    onMessage: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val now = System.currentTimeMillis()
    val updates: MutableMap<String, Any?> = ids.associate { id ->
        "botUsers/$id/$field" to value
    }.toMutableMap()
    ids.forEach { id -> updates["botUsers/$id/updatedAt"] = now }
    FirebaseDatabase.getInstance().reference.updateChildren(updates)
        .addOnSuccessListener { onMessage("${ids.size} akun diperbarui.") }
        .addOnFailureListener { onError(it.message ?: "Gagal memperbarui akun.") }
}

private fun deleteBotAccount(id: String, onResult: (Result<Unit>) -> Unit) {
    val db = FirebaseDatabase.getInstance()
    val updates = mapOf(
        "botUsers/$id" to null,
        "botActivityPermissions/$id" to null,
        "botUsage/$id" to null,
        "users/$id" to null,
    )
    db.reference.updateChildren(updates)
        .addOnSuccessListener { onResult(Result.success(Unit)) }
        .addOnFailureListener { onResult(Result.failure(it)) }
}
