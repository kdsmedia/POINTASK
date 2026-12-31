package com.altomedia.pointask

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import java.util.Locale
import kotlin.random.Random

private val botFirstNames = listOf(
    "Rizky", "Dinda", "Fajar", "Nabila", "Aditya", "Siti", "Reza", "Citra",
    "Andi", "Bunga", "Dimas", "Ayu", "Hendra", "Intan", "Joko", "Kirana",
    "Lukman", "Maya", "Naufal", "Olivia", "Putra", "Rina", "Sandi", "Tiara",
    "Umar", "Vina", "Wahyu", "Yulia", "Zaki", "Amelia", "Bagas", "Dewi",
)

private val botLastNames = listOf(
    "Firmansyah", "Maharani", "Ramadhan", "Putri", "Pratama", "Amelia",
    "Saputra", "Lestari", "Hidayat", "Permata", "Kurniawan", "Anggraini",
    "Santoso", "Wulandari", "Setiawan", "Puspita", "Nugraha", "Safitri",
    "Maulana", "Rahmawati", "Suryana", "Oktaviani", "Pradana", "Salsabila",
)

private val botPersonalities = listOf(
    "Ramah dan mudah bergaul", "Santai namun tetap fokus", "Humoris dan ringan",
    "Pendiam tetapi teliti", "Aktif dan cepat tanggap", "Informatif dan terstruktur",
    "Suka membantu", "Profesional dan sopan", "Kreatif dan ekspresif",
    "Suka berdiskusi",
)

private val botLanguageStyles = listOf(
    "Bahasa Indonesia sehari-hari yang sopan", "Kalimat singkat dan jelas",
    "Santai dengan sapaan hangat", "Formal namun tidak kaku",
    "Ramah dengan sedikit humor", "To the point dan mudah dipahami",
)

private val botTopics = listOf(
    "penggunaan aplikasi", "tips menyelesaikan tugas", "fitur bonus",
    "profil dan akun", "panduan check-in", "informasi umum PoinTask",
)

private val botResponseStyles = listOf(
    "ringkas dengan langkah praktis", "penjelasan bertahap", "jawaban singkat dan langsung",
    "contoh sederhana", "ringkasan poin-poin",
)

private data class BotIdentity(val name: String, val username: String, val email: String)

private fun botSlug(value: String): String =
    value.lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), ".")
        .trim('.')
        .take(32)
        .ifBlank { "bot" }

private fun uniqueBotIdentity(
    usedNames: MutableSet<String>,
    usedUsernames: MutableSet<String>,
    usedEmails: MutableSet<String>,
): BotIdentity {
    repeat(500) {
        val name = "${botFirstNames.random()} ${botLastNames.random()}"
        val base = botSlug(name)
        val username = "$base${Random.nextInt(10, 100)}".take(40)
        val email = "$username@$BOT_EMAIL_DOMAIN"
        val nameKey = name.lowercase(Locale.US)
        if (usedNames.contains(nameKey) || usedUsernames.contains(username) || usedEmails.contains(email)) {
            return@repeat
        }
        usedNames.add(nameKey)
        usedUsernames.add(username)
        usedEmails.add(email)
        return BotIdentity(name, username, email)
    }
    throw IllegalStateException("Tidak dapat membuat identitas unik. Coba lagi.")
}

private fun botAiInstruction(
    name: String,
    personality: String,
    style: String,
    permissions: BotPermissions,
): String {
    val allowed = botActivityKeys.filter { permissions.allowed(it.first) }.map { it.second }
    return listOf(
        "Kamu adalah $name, akun internal USER AJAIB PoinTask.",
        "Kepribadian: $personality. Gaya bahasa: $style.",
        "Aktivitas yang diizinkan backend: ${allowed.ifEmpty { listOf("tidak ada") }.joinToString(", ")}.",
        "Kamu bukan manusia dan tidak boleh menyamar sebagai pengguna manusia.",
        "Jangan membuat klaim hadiah, uang, referral, transaksi, atau aktivitas manusia yang nyata.",
        "Gunakan data internal dan bantu admin menguji alur aplikasi secara jujur.",
        "Jika aktivitas tidak diizinkan, tolak dengan sopan dan jelaskan bahwa backend membatasinya.",
    ).joinToString(" ")
}

internal fun generateBotUsersWithFallback(
    count: Int,
    vipLevel: Int,
    global: BotPermissions,
    onDone: (Result<Map<String, Any?>>) -> Unit,
) {
    callBotFunction("generateBotUsers", mapOf("count" to count, "vipLevel" to vipLevel)) { result ->
        if (result.exceptionOrNull() is BotFunctionMissingException) {
            generateBotUsersDirect(count, vipLevel, global, onDone)
        } else {
            onDone(result)
        }
    }
}

internal fun generateBotUsersDirect(
    count: Int,
    vipLevel: Int,
    global: BotPermissions,
    onDone: (Result<Map<String, Any?>>) -> Unit,
) {
    if (count !in 1..100) {
        onDone(Result.failure(IllegalArgumentException("Jumlah akun harus 1 sampai 100.")))
        return
    }
    if (vipLevel !in 1..5) {
        onDone(Result.failure(IllegalArgumentException("Level VIP harus 1 sampai 5.")))
        return
    }

    val db = FirebaseDatabase.getInstance()
    db.getReference("botUsers").get().addOnCompleteListener { task ->
        if (!task.isSuccessful) {
            onDone(Result.failure(task.exception ?: IllegalStateException("Gagal membaca daftar USER AJAIB.")))
            return@addOnCompleteListener
        }

        val usedNames = mutableSetOf<String>()
        val usedUsernames = mutableSetOf<String>()
        val usedEmails = mutableSetOf<String>()
        task.result?.children?.forEach { child ->
            child.child("name").getValue(String::class.java)?.lowercase(Locale.US)?.let(usedNames::add)
            child.child("username").getValue(String::class.java)?.let(usedUsernames::add)
            child.child("email").getValue(String::class.java)?.let(usedEmails::add)
        }

        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any>()
        val ids = mutableListOf<String>()
        try {
            repeat(count) { index ->
                val identity = uniqueBotIdentity(usedNames, usedUsernames, usedEmails)
                val botId = db.getReference("botUsers").push().key
                    ?: error("Gagal membuat ID USER AJAIB.")
                val personality = botPersonalities.random()
                val style = botLanguageStyles.random()
                val characterName = "${botFirstNames.random()} ${botLastNames.random()}"
                ids += botId
                updates["botUsers/$botId"] = mapOf<String, Any>(
                    "id" to botId,
                    "name" to identity.name,
                    "username" to identity.username,
                    "email" to identity.email,
                    "avatar" to "bot",
                    "bio" to "Akun internal USER AJAIB untuk pengujian fitur PoinTask.",
                    "vipLevel" to vipLevel,
                    "characterName" to characterName,
                    "aiPersonality" to personality,
                    "aiInstruction" to botAiInstruction(identity.name, personality, style, global),
                    "languageStyle" to style,
                    "activityLevel" to listOf("rendah", "sedang", "tinggi").random(),
                    "topics" to botTopics.random(),
                    "responseStyle" to botResponseStyles.random(),
                    "accountStatus" to "active",
                    "activityStatus" to "idle",
                    "isBot" to true,
                    "createdAt" to now + index,
                    "updatedAt" to now + index,
                    "lastActiveAt" to 0L,
                    "activityCount" to 0L,
                    "totalRequests" to 0L,
                    "totalTokens" to 0L,
                )
                updates["botActivityPermissions/$botId"] = mapOf<String, Any>(
                    "botUserId" to botId,
                    "checkin" to global.checkin,
                    "task" to global.task,
                    "watch" to global.watch,
                    "bonus" to global.bonus,
                    "exchangePoints" to global.exchangePoints,
                    "editProfile" to global.editProfile,
                    "referral" to global.referral,
                    "updatedAt" to now,
                )
                updates["users/$botId"] = botUserRecord(botId, identity.name, identity.email, vipLevel)
            }
            db.getReference("adminLogs").push().key?.let { logId ->
                updates["adminLogs/$logId"] = mapOf<String, Any>(
                    "action" to "USER AJAIB — Generate",
                    "detail" to "$count akun dibuat (VIP $vipLevel).",
                    "target" to "",
                    "admin" to FirebaseAuth.getInstance().currentUser?.email.orEmpty(),
                    "at" to now,
                )
            }
        } catch (error: Exception) {
            onDone(Result.failure(error))
            return@addOnCompleteListener
        }

        db.getReference().updateChildren(updates).addOnCompleteListener { writeTask ->
            if (!writeTask.isSuccessful) {
                onDone(Result.failure(writeTask.exception ?: IllegalStateException("Gagal menyimpan USER AJAIB.")))
                return@addOnCompleteListener
            }
            onDone(
                Result.success(
                    mapOf(
                        "created" to count,
                        "failed" to 0,
                        "ids" to ids,
                        "localMode" to true,
                    )
                )
            )
        }
    }
}

internal fun syncBotUsersToUserProfiles() {
    FirebaseDatabase.getInstance().getReference("botUsers").get().addOnSuccessListener { snapshot ->
        val bots = snapshot.children.mapNotNull { child ->
            child.toBotUser().takeIf { it.id.isNotBlank() }
        }
        ensureBotUserProfiles(bots)
    }
}

internal fun ensureBotUserProfiles(bots: List<BotUser>) {
    if (bots.isEmpty()) return
    val db = FirebaseDatabase.getInstance()
    db.getReference("users").get().addOnSuccessListener { snapshot ->
        val updates = mutableMapOf<String, Any>()
        bots.forEach { bot ->
            if (bot.id.isNotBlank() && !snapshot.hasChild(bot.id)) {
                updates["users/${bot.id}"] = botUserRecord(bot.id, bot.name, bot.email, bot.vipLevel)
            }
        }
        if (updates.isNotEmpty()) db.getReference().updateChildren(updates)
    }
}

private fun botUserRecord(botId: String, name: String, email: String, vipLevel: Int): Map<String, Any> =
    mapOf(
        "profile" to mapOf(
            "name" to name,
            "email" to email,
            "whatsapp" to "",
            "photo" to "",
            "updatedAt" to ServerValue.TIMESTAMP,
        ),
        "rewards" to mapOf(
            "points" to 0L,
            "watchDay" to "",
            "watchCount" to 0L,
            "lastCheckin" to "",
            "checkinCount" to 0L,
            "streakDay" to 0L,
            "lastCheckinPoints" to 0L,
        ),
        "adminStatus" to "active",
        "vip" to "vip${vipLevel.coerceIn(1, 5)}",
        "isBot" to true,
        "botId" to botId,
        "createdAt" to ServerValue.TIMESTAMP,
    )
