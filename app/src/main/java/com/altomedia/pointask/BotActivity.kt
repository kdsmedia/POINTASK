package com.altomedia.pointask

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun runBotActivityWithFallback(
    bot: BotUser,
    activity: String,
    permissions: BotPermissions,
    settings: BotSettings,
    gemini: GeminiStatus,
    onDone: (Result<Map<String, Any?>>) -> Unit,
) {
    callBotFunction("runBotActivity", mapOf("botId" to bot.id, "activity" to activity)) { result ->
        if (result.exceptionOrNull() is BotFunctionMissingException) {
            runBotActivityDirect(bot, activity, permissions, settings, gemini, onDone)
        } else {
            onDone(result)
        }
    }
}

internal fun runBotActivityDirect(
    bot: BotUser,
    activity: String,
    permissions: BotPermissions,
    settings: BotSettings,
    gemini: GeminiStatus,
    onDone: (Result<Map<String, Any?>>) -> Unit,
) {
    val now = System.currentTimeMillis()
    if (bot.accountStatus != "active") {
        logBotActivity(bot, activity, "denied", "", permissions, 0, "Akun nonaktif.", now)
        onDone(Result.failure(IllegalStateException("Akun bot sedang nonaktif.")))
        return
    }
    if (bot.activityStatus == "paused") {
        logBotActivity(bot, activity, "denied", "", permissions, 0, "Aktivitas dijeda.", now)
        onDone(Result.failure(IllegalStateException("Aktivitas bot sedang dijeda.")))
        return
    }
    if (!permissions.allowed(activity)) {
        logBotActivity(bot, activity, "denied", "", permissions, 0, "Izin aktivitas ditolak.", now)
        onDone(Result.failure(IllegalStateException("Aktivitas ini tidak diizinkan oleh pengaturan global/per akun.")))
        return
    }
    if (settings.stopped) {
        onDone(Result.failure(IllegalStateException("Seluruh aktivitas AI sedang dihentikan admin.")))
        return
    }

    val db = FirebaseDatabase.getInstance()
    db.getReference("geminiSettings/current/apiKey").get().addOnCompleteListener { keyTask ->
        if (!keyTask.isSuccessful) {
            onDone(Result.failure(keyTask.exception ?: IllegalStateException("Gagal membaca API Key.")))
            return@addOnCompleteListener
        }
        val apiKey = keyTask.result?.getValue(String::class.java).orEmpty().trim()
        if (apiKey.isBlank()) {
            onDone(Result.failure(IllegalStateException("API Key Gemini belum tersimpan untuk mode gratis.")))
            return@addOnCompleteListener
        }

        val today = wibDate(now)
        val minute = utcMinute(now)
        incrementWithinLimit(
            db.getReference("botRateLimits/$minute"),
            settings.requestsPerMinute,
            "Batas request Gemini per menit tercapai.",
        ) { minuteResult ->
            val minuteError = minuteResult.exceptionOrNull()
            if (minuteError != null) {
                onDone(Result.failure(minuteError))
                return@incrementWithinLimit
            }
            val perMinute = minuteResult.getOrNull() ?: 0L
            incrementWithinLimit(
                db.getReference("botUsageGlobal/$today/requestCount"),
                settings.requestsPerDay,
                "Batas request Gemini per hari tercapai.",
            ) { dayResult ->
                val dayError = dayResult.exceptionOrNull()
                if (dayError != null) {
                    onDone(Result.failure(dayError))
                    return@incrementWithinLimit
                }
                val perDay = dayResult.getOrNull() ?: 0L
                val botRef = db.getReference("botUsers/${bot.id}")
                db.getReference("botUsage/${bot.id}/$today/requestCount")
                    .setValue(ServerValue.increment(1))
                botRef.updateChildren(
                    mapOf(
                        "activityStatus" to "active",
                        "updatedAt" to now,
                    )
                )

                directGeminiCall(
                    apiKey = apiKey,
                    model = gemini.model.ifBlank { DEFAULT_GEMINI_MODEL },
                    prompt = botActivityPrompt(activity, bot),
                    maxOutputTokens = settings.maxTokensPerRequest,
                    systemInstruction = bot.aiInstruction,
                ) { result ->
                    result.onSuccess { data ->
                        val doneAt = System.currentTimeMillis()
                        db.getReference("botUsage/${bot.id}/$today/tokenUsage")
                            .setValue(ServerValue.increment(data.tokens))
                        db.getReference("botUsageGlobal/$today/tokenUsage")
                            .setValue(ServerValue.increment(data.tokens))
                        db.getReference("botConfig/gemini/totalRequests")
                            .setValue(ServerValue.increment(1))
                        db.getReference("botConfig/gemini/totalTokens")
                            .setValue(ServerValue.increment(data.tokens))
                        botRef.updateChildren(
                            mapOf(
                                "activityStatus" to "idle",
                                "lastActiveAt" to doneAt,
                                "updatedAt" to doneAt,
                                "activityCount" to ServerValue.increment(1),
                                "totalRequests" to ServerValue.increment(1),
                                "totalTokens" to ServerValue.increment(data.tokens),
                            )
                        )
                        logBotActivity(bot, activity, "success", data.text, permissions, data.tokens, "", doneAt)
                        onDone(
                            Result.success(
                                mapOf(
                                    "ok" to true,
                                    "activity" to activity,
                                    "message" to data.text,
                                    "tokens" to data.tokens,
                                    "perMinute" to perMinute,
                                    "perDay" to perDay,
                                    "localMode" to true,
                                )
                            )
                        )
                    }.onFailure { error ->
                        val failedAt = System.currentTimeMillis()
                        botRef.updateChildren(
                            mapOf(
                                "activityStatus" to "error",
                                "updatedAt" to failedAt,
                            )
                        )
                        logBotActivity(bot, activity, "error", "", permissions, 0, error.message.orEmpty(), failedAt)
                        onDone(Result.failure(error))
                    }
                }
            }
        }
    }
}

private fun botActivityPrompt(activity: String, bot: BotUser): String {
    val common = "Kamu adalah ${bot.characterName.ifBlank { bot.name }}, bot internal PoinTask. " +
        "Kepribadian: ${bot.aiPersonality.ifBlank { "ramah" }}. " +
        "Gaya bahasa: ${bot.languageStyle.ifBlank { "sopan" }}."
    val prompt = when (activity) {
        "checkin" -> "Buat catatan singkat untuk simulasi check-in internal. Sebutkan bahwa ini hanya pengujian internal dan tidak menghasilkan hadiah nyata."
        "task" -> "Buat rencana singkat untuk menguji alur halaman tugas internal. Jangan mengklaim menyelesaikan tugas berhadiah atau mendapatkan poin nyata."
        "watch" -> "Buat catatan simulasi task nonton video dan iklan seperti pengguna nyata. Tegaskan ini pengujian internal dan tidak menghasilkan hadiah nyata."
        "bonus" -> "Jelaskan hasil pengujian tampilan halaman bonus internal. Jangan mengklaim bonus nyata."
        "exchangePoints" -> "Buat catatan simulasi alur tukar poin internal. Tegaskan tidak ada penukaran uang atau aset nyata."
        "editProfile" -> "Buat saran pembaruan profil internal yang aman dan tidak menyinggung data pengguna manusia."
        "referral" -> "Buat catatan simulasi alur referral internal. Tegaskan tidak ada referral atau bonus nyata."
        else -> "Buat catatan aktivitas internal yang singkat."
    }
    return "$common\n\n$prompt\nJawab dalam Bahasa Indonesia, maksimal 3 kalimat."
}

private fun logBotActivity(
    bot: BotUser,
    activity: String,
    status: String,
    result: String,
    permissions: BotPermissions,
    tokenUsage: Long,
    errorMessage: String,
    createdAt: Long,
) {
    FirebaseDatabase.getInstance().getReference("botActivityLogs").push().setValue(
        mapOf<String, Any>(
            "botUserId" to bot.id,
            "botName" to bot.name,
            "activityType" to activity,
            "activityStatus" to status,
            "result" to result.take(500),
            "permissionSnapshot" to mapOf(
                "checkin" to permissions.checkin,
                "task" to permissions.task,
                "watch" to permissions.watch,
                "bonus" to permissions.bonus,
                "exchangePoints" to permissions.exchangePoints,
                "editProfile" to permissions.editProfile,
                "referral" to permissions.referral,
            ),
            "tokenUsage" to tokenUsage,
            "errorMessage" to errorMessage.take(500),
            "createdAt" to createdAt,
        )
    )
}

private fun incrementWithinLimit(
    ref: DatabaseReference,
    limit: Int,
    limitMessage: String,
    onDone: (Result<Long>) -> Unit,
) {
    ref.runTransaction(object : Transaction.Handler {
        override fun doTransaction(currentData: MutableData): Transaction.Result {
            val current = (currentData.value as? Number)?.toLong() ?: 0L
            if (current >= limit) return Transaction.abort()
            currentData.value = current + 1
            return Transaction.success(currentData)
        }

        override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
            when {
                error != null -> onDone(Result.failure(IllegalStateException(error.message, error.toException())))
                !committed -> onDone(Result.failure(IllegalStateException(limitMessage)))
                else -> onDone(Result.success((snapshot?.value as? Number)?.toLong() ?: 0L))
            }
        }
    })
}

private fun wibDate(now: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }.format(Date(now))

private fun utcMinute(now: Long): String =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(now))
