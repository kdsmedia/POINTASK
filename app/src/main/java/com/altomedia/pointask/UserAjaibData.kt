package com.altomedia.pointask

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.setValue
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal const val BOT_EMAIL_DOMAIN = "bot.internal"
internal const val DEFAULT_GEMINI_MODEL = "gemini-4-hydrogen"

internal val botActivityKeys = listOf(
    "checkin" to "CHECK-IN",
    "task" to "TASK / TUGAS",
    "watch" to "TASK NONTON (VIDEO/IKLAN)",
    "bonus" to "HALAMAN BONUS",
    "exchangePoints" to "TUKAR POIN",
    "editProfile" to "EDIT PROFIL",
    "referral" to "REFERRAL",
)

data class BotPermissions(
    val checkin: Boolean = true,
    val task: Boolean = true,
    val watch: Boolean = true,
    val bonus: Boolean = true,
    val exchangePoints: Boolean = true,
    val editProfile: Boolean = true,
    val referral: Boolean = true,
) {
    fun allowed(key: String): Boolean = when (key) {
        "checkin" -> checkin
        "task" -> task
        "watch" -> watch
        "bonus" -> bonus
        "exchangePoints" -> exchangePoints
        "editProfile" -> editProfile
        "referral" -> referral
        else -> false
    }

    fun with(key: String, value: Boolean): BotPermissions = when (key) {
        "checkin" -> copy(checkin = value)
        "task" -> copy(task = value)
        "watch" -> copy(watch = value)
        "bonus" -> copy(bonus = value)
        "exchangePoints" -> copy(exchangePoints = value)
        "editProfile" -> copy(editProfile = value)
        "referral" -> copy(referral = value)
        else -> this
    }

    fun all(value: Boolean): BotPermissions = BotPermissions(value, value, value, value, value, value, value)

    fun toMap(botId: String): Map<String, Any?> = mapOf(
        "botUserId" to botId,
        "checkin" to checkin,
        "task" to task,
        "watch" to watch,
        "bonus" to bonus,
        "exchangePoints" to exchangePoints,
        "editProfile" to editProfile,
        "referral" to referral,
        "updatedAt" to System.currentTimeMillis(),
    )
}

data class BotUser(
    val id: String = "",
    val name: String = "",
    val username: String = "",
    val email: String = "",
    val avatar: String = "",
    val bio: String = "",
    val vipLevel: Int = 1,
    val characterName: String = "",
    val aiPersonality: String = "",
    val aiInstruction: String = "",
    val languageStyle: String = "",
    val activityLevel: String = "",
    val topics: String = "",
    val responseStyle: String = "",
    val accountStatus: String = "active",
    val activityStatus: String = "idle",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val lastActiveAt: Long = 0,
    val activityCount: Long = 0,
    val totalRequests: Long = 0,
    val totalTokens: Long = 0,
) {
    val active: Boolean get() = accountStatus == "active"
    val paused: Boolean get() = activityStatus == "paused"
}

data class BotActivityLog(
    val id: String = "",
    val botUserId: String = "",
    val botName: String = "",
    val activityType: String = "",
    val activityStatus: String = "",
    val result: String = "",
    val tokenUsage: Long = 0,
    val errorMessage: String = "",
    val createdAt: Long = 0,
)

data class GeminiStatus(
    val configured: Boolean = false,
    val masked: String = "",
    val model: String = DEFAULT_GEMINI_MODEL,
    val status: String = "no-key",
    val totalRequests: Long = 0,
    val totalTokens: Long = 0,
    val lastTestAt: Long = 0,
    val lastError: String = "",
    val localMode: Boolean = false,
)

data class BotSettings(
    val requestsPerMinute: Int = 10,
    val requestsPerDay: Int = 200,
    val activityDelaySeconds: Int = 60,
    val maxActiveBots: Int = 5,
    val maxTokensPerRequest: Int = 512,
    val autoRun: Boolean = true,
    val stopped: Boolean = false,
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "requestsPerMinute" to requestsPerMinute,
        "requestsPerDay" to requestsPerDay,
        "activityDelaySeconds" to activityDelaySeconds,
        "maxActiveBots" to maxActiveBots,
        "maxTokensPerRequest" to maxTokensPerRequest,
        "autoRun" to autoRun,
        "stopped" to stopped,
        "updatedAt" to System.currentTimeMillis(),
    )
}

data class BotAdminData(
    val bots: List<BotUser> = emptyList(),
    val permissions: Map<String, BotPermissions> = emptyMap(),
    val globalPermissions: BotPermissions = BotPermissions(),
    val gemini: GeminiStatus = GeminiStatus(),
    val settings: BotSettings = BotSettings(),
    val logs: List<BotActivityLog> = emptyList(),
    val loaded: Boolean = false,
    val error: String = "",
)

internal fun DataSnapshot.toBotPermissions(): BotPermissions = BotPermissions(
    checkin = child("checkin").value == true,
    task = child("task").value == true,
    watch = if (child("watch").exists()) child("watch").value == true else true,
    bonus = child("bonus").value == true,
    exchangePoints = child("exchangePoints").value == true,
    editProfile = child("editProfile").value == true,
    referral = child("referral").value == true,
)

internal fun DataSnapshot.toBotUser(): BotUser = BotUser(
    id = key.orEmpty(),
    name = child("name").getValue(String::class.java).orEmpty(),
    username = child("username").getValue(String::class.java).orEmpty(),
    email = child("email").getValue(String::class.java).orEmpty(),
    avatar = child("avatar").getValue(String::class.java).orEmpty(),
    bio = child("bio").getValue(String::class.java).orEmpty(),
    vipLevel = ((child("vipLevel").value as? Number)?.toInt() ?: 1).coerceIn(1, 5),
    characterName = child("characterName").getValue(String::class.java).orEmpty(),
    aiPersonality = child("aiPersonality").getValue(String::class.java).orEmpty(),
    aiInstruction = child("aiInstruction").getValue(String::class.java).orEmpty(),
    languageStyle = child("languageStyle").getValue(String::class.java).orEmpty(),
    activityLevel = child("activityLevel").getValue(String::class.java).orEmpty(),
    topics = child("topics").getValue(String::class.java).orEmpty(),
    responseStyle = child("responseStyle").getValue(String::class.java).orEmpty(),
    accountStatus = child("accountStatus").getValue(String::class.java).orEmpty().ifBlank { "active" },
    activityStatus = child("activityStatus").getValue(String::class.java).orEmpty().ifBlank { "idle" },
    createdAt = (child("createdAt").value as? Number)?.toLong() ?: 0L,
    updatedAt = (child("updatedAt").value as? Number)?.toLong() ?: 0L,
    lastActiveAt = (child("lastActiveAt").value as? Number)?.toLong() ?: 0L,
    activityCount = (child("activityCount").value as? Number)?.toLong() ?: 0L,
    totalRequests = (child("totalRequests").value as? Number)?.toLong() ?: 0L,
    totalTokens = (child("totalTokens").value as? Number)?.toLong() ?: 0L,
)

internal fun DataSnapshot.toBotActivityLog(): BotActivityLog = BotActivityLog(
    id = key.orEmpty(),
    botUserId = child("botUserId").getValue(String::class.java).orEmpty(),
    botName = child("botName").getValue(String::class.java).orEmpty(),
    activityType = child("activityType").getValue(String::class.java).orEmpty(),
    activityStatus = child("activityStatus").getValue(String::class.java).orEmpty(),
    result = child("result").getValue(String::class.java).orEmpty(),
    tokenUsage = (child("tokenUsage").value as? Number)?.toLong() ?: 0L,
    errorMessage = child("errorMessage").getValue(String::class.java).orEmpty(),
    createdAt = (child("createdAt").value as? Number)?.toLong() ?: 0L,
)

@Composable
fun rememberBotAdminData(): BotAdminData {
    var bots by remember { mutableStateOf<List<BotUser>>(emptyList()) }
    var permissions by remember { mutableStateOf<Map<String, BotPermissions>>(emptyMap()) }
    var globalPermissions by remember { mutableStateOf(BotPermissions()) }
    var gemini by remember { mutableStateOf(GeminiStatus()) }
    var settings by remember { mutableStateOf(BotSettings()) }
    var logs by remember { mutableStateOf<List<BotActivityLog>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val db = FirebaseDatabase.getInstance()
        val refs = mutableListOf<Pair<Query, ValueEventListener>>()

        fun listen(query: Query, onChange: (DataSnapshot) -> Unit) {
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) = onChange(snapshot)
                override fun onCancelled(snapshot: DatabaseError) {
                    error = "Gagal memuat USER AJAIB: ${snapshot.message}"
                }
            }
            query.addValueEventListener(listener)
            refs += query to listener
        }

        listen(db.getReference("botUsers")) { snapshot ->
            bots = snapshot.children.mapNotNull { child ->
                child.toBotUser().takeIf { it.id.isNotBlank() }
            }.sortedByDescending { it.createdAt }
            loaded = true
        }
        listen(db.getReference("botActivityPermissions")) { snapshot ->
            permissions = snapshot.children.mapNotNull { child ->
                val id = child.key ?: return@mapNotNull null
                id to child.toBotPermissions()
            }.toMap()
        }
        listen(db.getReference("botGlobalPermissions")) { snapshot ->
            if (snapshot.exists()) globalPermissions = snapshot.toBotPermissions()
        }
        listen(db.getReference("botConfig/gemini")) { snapshot ->
            gemini = GeminiStatus(
                configured = snapshot.child("configured").value == true,
                masked = snapshot.child("masked").getValue(String::class.java).orEmpty(),
                model = snapshot.child("model").getValue(String::class.java).orEmpty().ifBlank { DEFAULT_GEMINI_MODEL },
                status = snapshot.child("status").getValue(String::class.java).orEmpty().ifBlank { "no-key" },
                totalRequests = (snapshot.child("totalRequests").value as? Number)?.toLong() ?: 0L,
                totalTokens = (snapshot.child("totalTokens").value as? Number)?.toLong() ?: 0L,
                lastTestAt = (snapshot.child("lastTestAt").value as? Number)?.toLong() ?: 0L,
                lastError = snapshot.child("lastError").getValue(String::class.java).orEmpty(),
                localMode = snapshot.child("localMode").value == true,
            )
        }
        listen(db.getReference("botSettings")) { snapshot ->
            settings = BotSettings(
                requestsPerMinute = ((snapshot.child("requestsPerMinute").value as? Number)?.toInt() ?: 10).coerceIn(1, 60),
                requestsPerDay = ((snapshot.child("requestsPerDay").value as? Number)?.toInt() ?: 200).coerceIn(1, 5000),
                activityDelaySeconds = ((snapshot.child("activityDelaySeconds").value as? Number)?.toInt() ?: 60).coerceIn(5, 3600),
                maxActiveBots = ((snapshot.child("maxActiveBots").value as? Number)?.toInt() ?: 5).coerceIn(1, 100),
                maxTokensPerRequest = ((snapshot.child("maxTokensPerRequest").value as? Number)?.toInt() ?: 512).coerceIn(64, 4096),
                autoRun = snapshot.child("autoRun").value != false,
                stopped = snapshot.child("stopped").value == true,
            )
        }
        listen(db.getReference("botActivityLogs").limitToLast(300)) { snapshot ->
            logs = snapshot.children.mapNotNull { child ->
                child.toBotActivityLog().takeIf { it.id.isNotBlank() }
            }.sortedByDescending { it.createdAt }
        }

        onDispose { refs.forEach { (query, listener) -> query.removeEventListener(listener) } }
    }

    return BotAdminData(
        bots = bots,
        permissions = permissions,
        globalPermissions = globalPermissions,
        gemini = gemini,
        settings = settings,
        logs = logs,
        loaded = loaded,
        error = error,
    )
}

internal class BotFunctionMissingException(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

internal fun callBotFunction(
    name: String,
    data: Map<String, Any?>,
    onResult: (Result<Map<String, Any?>>) -> Unit,
) {
    FirebaseFunctions.getInstance().getHttpsCallable(name).call(data)
        .addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                val failure = task.exception
                val message = if (failure is FirebaseFunctionsException && failure.code == FirebaseFunctionsException.Code.NOT_FOUND) {
                    "Cloud Function '$name' belum aktif. Deploy functions ke Firebase lalu coba lagi."
                } else {
                    failure?.message ?: "Permintaan gagal."
                }
                onResult(
                    Result.failure(
                        if (failure is FirebaseFunctionsException && failure.code == FirebaseFunctionsException.Code.NOT_FOUND) {
                            BotFunctionMissingException(message, failure)
                        } else {
                            IllegalStateException(message, failure)
                        }
                    )
                )
                return@addOnCompleteListener
            }
            @Suppress("UNCHECKED_CAST")
            val payload = task.result?.getData() as? Map<String, Any?> ?: emptyMap()
            onResult(Result.success(payload))
        }
}

internal fun maskGeminiKey(value: String): String {
    val key = value.trim()
    return if (key.length >= 4) "••••••••${key.takeLast(4)}" else "••••••••"
}

internal data class DirectGeminiResult(val text: String, val tokens: Long)

internal fun directGeminiCall(
    apiKey: String,
    model: String,
    prompt: String,
    maxOutputTokens: Int,
    systemInstruction: String? = null,
    onResult: (Result<DirectGeminiResult>) -> Unit,
) {
    val main = Handler(Looper.getMainLooper())
    Thread {
        val outcome = runCatching {
            val body = JSONObject()
                .put("model", model)
                .put("input", prompt)
                .put(
                    "generation_config",
                    JSONObject()
                        .put("temperature", 0.4)
                        .put("max_output_tokens", maxOutputTokens),
                )
            if (!systemInstruction.isNullOrBlank()) body.put("system_instruction", systemInstruction)
            val connection = (URL("https://generativelanguage.googleapis.com/v1beta/interactions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 90_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            connection.disconnect()
            if (code !in 200..299) {
                val message = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().ifBlank { "Gemini HTTP $code" }
                error(message)
            }
            val root = JSONObject(raw)
            val status = root.optString("status")
            if (status.isNotBlank() && status != "completed") {
                val reason = root.optString("incomplete_reason")
                error("Gemini status $status${if (reason.isNotBlank()) " ($reason)" else ""}.")
            }
            val steps = root.optJSONArray("steps")
            val text = buildString {
                if (steps != null) {
                    for (i in 0 until steps.length()) {
                        val step = steps.optJSONObject(i) ?: continue
                        if (step.optString("type") != "model_output") continue
                        val content = step.optJSONArray("content") ?: continue
                        for (j in 0 until content.length()) {
                            val part = content.optJSONObject(j) ?: continue
                            val chunk = part.optString("text")
                            if (chunk.isNotBlank()) append(chunk)
                        }
                    }
                }
            }.trim()
            if (text.isBlank()) error("Gemini tidak mengembalikan teks.")
            DirectGeminiResult(text, root.optJSONObject("usage")?.optLong("total_tokens") ?: 0L)
        }
        main.post { onResult(outcome) }
    }.start()
}

internal fun saveGeminiKeyDirect(
    apiKey: String,
    model: String,
    onResult: (Result<Map<String, Any?>>) -> Unit,
) {
    val db = FirebaseDatabase.getInstance()
    val ref = db.getReference("geminiSettings/current")
    val now = System.currentTimeMillis()
    val cleanModel = model.trim()
    if (!Regex("^[A-Za-z0-9._-]{2,80}$").matches(cleanModel)) {
        onResult(Result.failure(IllegalStateException("Nama model Gemini tidak valid.")))
        return
    }
    val cleanKey = apiKey.trim()
    if (cleanKey.isNotEmpty() && cleanKey.length < 20) {
        onResult(Result.failure(IllegalStateException("API Key Gemini terlalu pendek.")))
        return
    }

    fun write(key: String) {
        val masked = maskGeminiKey(key)
        val updates = mapOf<String, Any>(
            "apiKey" to key,
            "masked" to masked,
            "model" to cleanModel,
            "configured" to true,
            "localMode" to true,
            "updatedAt" to now,
        )
        ref.updateChildren(updates).addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                onResult(Result.failure(task.exception ?: IllegalStateException("Gagal menyimpan API Key.")))
                return@addOnCompleteListener
            }
            val status = mapOf<String, Any>(
                "configured" to true,
                "masked" to masked,
                "model" to cleanModel,
                "status" to "connected",
                "lastTestAt" to now,
                "lastError" to "",
                "localMode" to true,
                "updatedAt" to now,
            )
            db.getReference("botConfig/gemini").updateChildren(status).addOnCompleteListener { statusTask ->
                if (!statusTask.isSuccessful) {
                    onResult(Result.failure(statusTask.exception ?: IllegalStateException("Status Gemini gagal disimpan.")))
                    return@addOnCompleteListener
                }
                onResult(
                    Result.success(
                        mapOf(
                            "configured" to true,
                            "masked" to masked,
                            "model" to cleanModel,
                            "localMode" to true,
                        )
                    )
                )
            }
        }
    }

    if (cleanKey.isNotEmpty()) {
        write(cleanKey)
        return
    }
    ref.get().addOnCompleteListener { task ->
        if (!task.isSuccessful) {
            onResult(Result.failure(task.exception ?: IllegalStateException("Gagal membaca API Key.")))
            return@addOnCompleteListener
        }
        val existing = task.result?.child("apiKey")?.getValue(String::class.java).orEmpty().trim()
        if (existing.isBlank()) {
            onResult(Result.failure(IllegalStateException("API Key Gemini belum tersimpan.")))
            return@addOnCompleteListener
        }
        write(existing)
    }
}

internal fun testGeminiConnectionDirect(onResult: (Result<Map<String, Any?>>) -> Unit) {
    val db = FirebaseDatabase.getInstance()
    db.getReference("geminiSettings/current").get().addOnCompleteListener { task ->
        if (!task.isSuccessful) {
            onResult(Result.failure(task.exception ?: IllegalStateException("Gagal membaca API Key.")))
            return@addOnCompleteListener
        }
        val snapshot = task.result
        val key = snapshot.child("apiKey").getValue(String::class.java).orEmpty().trim()
        val model = snapshot.child("model").getValue(String::class.java).orEmpty().ifBlank { DEFAULT_GEMINI_MODEL }
        if (key.isBlank()) {
            onResult(Result.failure(IllegalStateException("API Key Gemini belum disimpan.")))
            return@addOnCompleteListener
        }
        directGeminiCall(key, model, "Balas hanya dengan kata: OK", 256) { result ->
            result.onSuccess { data ->
                val now = System.currentTimeMillis()
                val status = mapOf<String, Any>(
                    "configured" to true,
                    "masked" to maskGeminiKey(key),
                    "model" to model,
                    "status" to "connected",
                    "lastTestAt" to now,
                    "lastError" to "",
                    "localMode" to true,
                    "updatedAt" to now,
                )
                db.getReference("botConfig/gemini").updateChildren(status)
                onResult(
                    Result.success(
                        mapOf(
                            "ok" to true,
                            "status" to "connected",
                            "model" to model,
                            "message" to data.text,
                            "tokens" to data.tokens,
                            "localMode" to true,
                        )
                    )
                )
            }.onFailure { error ->
                val now = System.currentTimeMillis()
                val message = error.message ?: "Koneksi Gemini gagal."
                db.getReference("botConfig/gemini").updateChildren(
                    mapOf<String, Any>(
                        "configured" to true,
                        "masked" to maskGeminiKey(key),
                        "model" to model,
                        "status" to "connection-failed",
                        "lastTestAt" to now,
                        "lastError" to message.take(200),
                        "localMode" to true,
                        "updatedAt" to now,
                    )
                )
                onResult(Result.failure(IllegalStateException(message, error)))
            }
        }
    }
}

internal fun botPermissionLabel(key: String): String =
    botActivityKeys.firstOrNull { it.first == key }?.second ?: key

internal fun effectivePermissions(global: BotPermissions, perBot: BotPermissions?): BotPermissions {
    if (perBot == null) return global
    return BotPermissions(
        checkin = global.checkin && perBot.checkin,
        task = global.task && perBot.task,
        watch = global.watch && perBot.watch,
        bonus = global.bonus && perBot.bonus,
        exchangePoints = global.exchangePoints && perBot.exchangePoints,
        editProfile = global.editProfile && perBot.editProfile,
        referral = global.referral && perBot.referral,
    )
}
