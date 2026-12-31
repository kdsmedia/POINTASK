package com.altomedia.pointask

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class AirdropCategory(
    val id: String,
    val name: String,
    val cost: Long,
    val prize: Long,
)

data class AirdropEntry(
    val categoryId: String,
    val period: String,
    val uid: String,
    val name: String,
    val email: String,
    val cost: Long,
    val joinedAt: Long,
)

data class AirdropWinner(
    val categoryId: String,
    val period: String,
    val uid: String,
    val name: String,
    val email: String,
    val prize: Long,
    val drawnAt: Long,
    val paid: Boolean = false,
)

data class AirdropState(
    val entries: List<AirdropEntry> = emptyList(),
    val winners: List<AirdropWinner> = emptyList(),
    val drawn: Set<String> = emptySet(),
)

object AirdropRules {
    val CATEGORIES = listOf(
        AirdropCategory("airdrop-1", "Airdrop 1", 2_000L, 5_000L),
        AirdropCategory("airdrop-2", "Airdrop 2", 5_000L, 12_000L),
        AirdropCategory("airdrop-3", "Airdrop 3", 10_000L, 25_000L),
    )

    private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
    private val dayFormat = DateTimeFormatter.ofPattern("dd MMM", Locale("id", "ID"))
    private val fullFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("id", "ID"))
    private val dateTimeFormat = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale("id", "ID"))

    fun now(): ZonedDateTime = ZonedDateTime.now(WIB)

    fun periodStart(now: ZonedDateTime): LocalDate =
        now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun drawAt(period: String): ZonedDateTime =
        LocalDate.parse(period).plusDays(6).atTime(23, 59).atZone(WIB)

    fun currentPeriod(now: ZonedDateTime = now()): String {
        val start = periodStart(now)
        return if (!now.isBefore(drawAt(start.toString()))) {
            start.plusWeeks(1).toString()
        } else {
            start.toString()
        }
    }

    fun lastCompletedPeriod(now: ZonedDateTime = now()): String {
        val start = periodStart(now)
        return if (!now.isBefore(drawAt(start.toString()))) {
            start.toString()
        } else {
            start.minusWeeks(1).toString()
        }
    }

    fun periodLabel(period: String): String {
        val start = runCatching { LocalDate.parse(period) }.getOrNull() ?: return period
        val end = start.plusDays(6)
        return "${start.format(dayFormat)} – ${end.format(fullFormat)}"
    }

    fun drawLabel(period: String): String {
        val start = runCatching { LocalDate.parse(period) }.getOrNull() ?: return period
        return "Minggu, ${start.plusDays(6).format(fullFormat)} • 23.59 WIB"
    }

    fun countdown(now: ZonedDateTime = now()): String {
        val target = drawAt(currentPeriod(now))
        val duration = Duration.between(now, target).coerceAtLeast(Duration.ZERO)
        val days = duration.toDays()
        val hours = duration.toHours() % 24
        val minutes = duration.toMinutes() % 60
        val seconds = duration.seconds % 60
        return if (days > 0) {
            "${days}h ${hours}j ${minutes}m"
        } else {
            "${hours}j ${minutes}m ${seconds}s"
        }
    }

    fun formatDateTime(millis: Long): String =
        java.time.Instant.ofEpochMilli(millis).atZone(WIB).format(dateTimeFormat)

    fun category(id: String): AirdropCategory? = CATEGORIES.firstOrNull { it.id == id }
}

/** Data peserta dan undian disimpan lokal; saldo utama tetap memakai akun PoinTask. */
object AirdropStore {
    private const val KEY = "state_v1"

    fun load(context: Context, uid: String?): AirdropState {
        val raw = prefs(context, uid).getString(KEY, null) ?: return AirdropState()
        return runCatching { decode(raw) }.getOrDefault(AirdropState())
    }

    fun isJoined(state: AirdropState, uid: String?, categoryId: String, period: String): Boolean =
        uid != null && state.entries.any {
            it.uid == uid && it.categoryId == categoryId && it.period == period
        }

    fun entriesFor(state: AirdropState, categoryId: String, period: String): List<AirdropEntry> =
        state.entries.filter { it.categoryId == categoryId && it.period == period }

    fun winnerFor(state: AirdropState, categoryId: String, period: String): AirdropWinner? =
        state.winners.firstOrNull { it.categoryId == categoryId && it.period == period }

    fun addEntry(
        context: Context,
        uid: String,
        name: String,
        email: String,
        category: AirdropCategory,
        period: String,
        at: Long = System.currentTimeMillis(),
    ): Boolean {
        val state = load(context, uid)
        if (isJoined(state, uid, category.id, period)) return true
        val entry = AirdropEntry(
            categoryId = category.id,
            period = period,
            uid = uid,
            name = name,
            email = email,
            cost = category.cost,
            joinedAt = at,
        )
        return save(context, uid, state.copy(entries = state.entries + entry))
    }

    fun ensureDraws(context: Context, uid: String?, now: ZonedDateTime = AirdropRules.now()): List<AirdropWinner> {
        if (uid == null) return emptyList()
        var state = load(context, uid)
        val periods = (state.entries.map { it.period } + AirdropRules.currentPeriod(now)).distinct()
        val created = mutableListOf<AirdropWinner>()
        var changed = false
        periods.forEach periodLoop@ { period ->
            if (now.isBefore(AirdropRules.drawAt(period))) return@periodLoop
            AirdropRules.CATEGORIES.forEach categoryLoop@ { category ->
                val key = "${category.id}|$period"
                if (key in state.drawn) return@categoryLoop
                val candidates = entriesFor(state, category.id, period)
                if (candidates.isNotEmpty()) {
                    val picked = candidates.random()
                    val winner = AirdropWinner(
                        categoryId = category.id,
                        period = period,
                        uid = picked.uid,
                        name = picked.name,
                        email = picked.email,
                        prize = category.prize,
                        drawnAt = System.currentTimeMillis(),
                    )
                    state = state.copy(winners = state.winners + winner)
                    created += winner
                }
                state = state.copy(drawn = state.drawn + key)
                changed = true
            }
        }
        if (changed) save(context, uid, state)
        return created
    }

    fun markWinnerPaid(context: Context, uid: String, winner: AirdropWinner): AirdropState {
        val state = load(context, uid)
        val updated = state.winners.map {
            if (it.categoryId == winner.categoryId && it.period == winner.period && it.uid == winner.uid) {
                it.copy(paid = true)
            } else {
                it
            }
        }
        save(context, uid, state.copy(winners = updated))
        return state.copy(winners = updated)
    }

    sealed interface JoinResult {
        data class Success(val points: Long) : JoinResult
        data class AlreadyJoined(val points: Long) : JoinResult
        data class Insufficient(val points: Long) : JoinResult
        data class Error(val message: String) : JoinResult
    }

    /** Potong biaya partisipasi dari saldo utama secara atomik. */
    fun debit(
        uid: String,
        category: AirdropCategory,
        period: String,
        onResult: (JoinResult) -> Unit,
    ) {
        val id = "join-$period-${category.id}"
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards")
        var outcome: JoinResult? = null
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                if (current.child("airdrop").child("claims").child(id).value != null) {
                    outcome = JoinResult.AlreadyJoined(current.long("points"))
                    return Transaction.abort()
                }
                val points = current.long("points")
                if (points < category.cost) {
                    outcome = JoinResult.Insufficient(points)
                    return Transaction.abort()
                }
                val next = points - category.cost
                current.child("points").value = next
                current.child("airdrop").child("lastDelta").value = -category.cost
                current.child("airdrop").child("lastId").value = id
                current.child("airdrop").child("claims").child(id).value = mapOf(
                    "type" to "join",
                    "category" to category.id,
                    "delta" to -category.cost,
                    "period" to period,
                    "at" to ServerValue.TIMESTAMP,
                )
                current.child("airdrop").child("updatedAt").value = ServerValue.TIMESTAMP
                outcome = JoinResult.Success(next)
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error == null && committed) {
                    recordTransaction(uid, "airdrop-join-$period-${category.id}", -category.cost, period)
                }
                onResult(
                    when {
                        error != null -> JoinResult.Error("Gagal memotong poin: ${error.message}")
                        !committed && outcome is JoinResult.Success -> JoinResult.Error("Poin tidak tersimpan. Coba lagi.")
                        else -> outcome ?: JoinResult.Error("Pendaftaran tidak dapat diproses.")
                    },
                )
            }
        })
    }

    sealed interface CreditResult {
        data class Success(val points: Long) : CreditResult
        data class AlreadyPaid(val points: Long) : CreditResult
        data class Error(val message: String) : CreditResult
    }

    /** Tambahkan hadiah pemenang ke saldo utama secara atomik. */
    fun creditWinner(uid: String, winner: AirdropWinner, onResult: (CreditResult) -> Unit) {
        val category = AirdropRules.category(winner.categoryId) ?: return
        val id = "win-${winner.period}-${winner.categoryId}"
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards")
        var outcome: CreditResult? = null
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                if (current.child("airdrop").child("claims").child(id).value != null) {
                    outcome = CreditResult.AlreadyPaid(current.long("points"))
                    return Transaction.abort()
                }
                val next = current.long("points") + category.prize
                current.child("points").value = next
                current.child("airdrop").child("lastDelta").value = category.prize
                current.child("airdrop").child("lastId").value = id
                current.child("airdrop").child("claims").child(id).value = mapOf(
                    "type" to "win",
                    "category" to category.id,
                    "delta" to category.prize,
                    "period" to winner.period,
                    "at" to ServerValue.TIMESTAMP,
                )
                current.child("airdrop").child("updatedAt").value = ServerValue.TIMESTAMP
                outcome = CreditResult.Success(next)
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error == null && committed) {
                    recordTransaction(uid, "airdrop-win-${winner.period}-${category.id}", category.prize, winner.period)
                }
                onResult(
                    when {
                        error != null -> CreditResult.Error("Hadiah gagal dikirim: ${error.message}")
                        !committed && outcome is CreditResult.Success -> CreditResult.Error("Hadiah tidak tersimpan. Coba lagi.")
                        else -> outcome ?: CreditResult.Error("Hadiah tidak dapat diproses.")
                    },
                )
            }
        })
    }

    private fun recordTransaction(uid: String, id: String, points: Long, period: String) {
        FirebaseDatabase.getInstance()
            .getReference("users/$uid/transactions/$id")
            .setValue(mapOf(
                "type" to "airdrop",
                "points" to points,
                "day" to period,
                "at" to ServerValue.TIMESTAMP,
            ))
        UserNotificationStore.push(
            uid,
            if (points >= 0) "Hadiah Weekly Airdrop" else "Ikut Weekly Airdrop",
            if (points >= 0) "+${Rewards.formatPoints(points)} poin masuk ke saldo Anda."
            else "${Rewards.formatPoints(-points)} poin dipakai untuk mengikuti airdrop.",
        )
    }

    private fun prefs(context: Context, uid: String?): SharedPreferences =
        context.getSharedPreferences("airdrop_${uid ?: "guest"}", Context.MODE_PRIVATE)

    private fun save(context: Context, uid: String?, state: AirdropState): Boolean =
        prefs(context, uid).edit().putString(KEY, encode(state)).commit()

    private fun encode(state: AirdropState): String = JSONObject().apply {
        put("entries", JSONArray().apply {
            state.entries.forEach { entry ->
                put(JSONObject().apply {
                    put("category", entry.categoryId)
                    put("period", entry.period)
                    put("uid", entry.uid)
                    put("name", entry.name)
                    put("email", entry.email)
                    put("cost", entry.cost)
                    put("joinedAt", entry.joinedAt)
                })
            }
        })
        put("winners", JSONArray().apply {
            state.winners.forEach { winner ->
                put(JSONObject().apply {
                    put("category", winner.categoryId)
                    put("period", winner.period)
                    put("uid", winner.uid)
                    put("name", winner.name)
                    put("email", winner.email)
                    put("prize", winner.prize)
                    put("drawnAt", winner.drawnAt)
                    put("paid", winner.paid)
                })
            }
        })
        put("drawn", JSONArray().apply { state.drawn.forEach { put(it) } })
    }.toString()

    private fun decode(raw: String): AirdropState {
        val root = JSONObject(raw)
        val entries = root.optJSONArray("entries")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val category = item.optString("category")
                val period = item.optString("period")
                val uid = item.optString("uid")
                if (AirdropRules.category(category) == null || period.isBlank() || uid.isBlank()) return@mapNotNull null
                AirdropEntry(
                    categoryId = category,
                    period = period,
                    uid = uid,
                    name = item.optString("name"),
                    email = item.optString("email"),
                    cost = item.optLong("cost"),
                    joinedAt = item.optLong("joinedAt"),
                )
            }
        }.orEmpty()
        val winners = root.optJSONArray("winners")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val category = item.optString("category")
                if (AirdropRules.category(category) == null) return@mapNotNull null
                AirdropWinner(
                    categoryId = category,
                    period = item.optString("period"),
                    uid = item.optString("uid"),
                    name = item.optString("name"),
                    email = item.optString("email"),
                    prize = item.optLong("prize"),
                    drawnAt = item.optLong("drawnAt"),
                    paid = item.optBoolean("paid"),
                )
            }
        }.orEmpty()
        val drawn = root.optJSONArray("drawn")?.let { array ->
            (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.toSet()
        }.orEmpty()
        return AirdropState(entries = entries, winners = winners, drawn = drawn)
    }

    private fun MutableData.long(key: String) = (child(key).value as? Number)?.toLong() ?: 0L
}
