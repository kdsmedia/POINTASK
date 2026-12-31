package com.altomedia.pointask

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlin.random.Random

data class SpinOutcome(
    val index: Int,
    val prize: Long,
    val points: Long,
    val date: String,
    val at: Long,
    val chances: Int,
    val local: Boolean = false,
)

data class SpinHistoryEntry(
    val date: String,
    val index: Int,
    val prize: Long,
    val at: Long,
)

data class SpinState(
    val day: String = "",
    val count: Int = 0,
    val chances: Int = 5,
    val rewardedCount: Int = 0,
    val lastRewardAt: Long = 0,
    val lastPrize: Long = 0,
    val lastIndex: Int = 0,
    val lastAt: Long = 0,
    val history: List<SpinHistoryEntry> = emptyList(),
    val loaded: Boolean = false,
)

sealed interface SpinResult {
    data class Success(val outcome: SpinOutcome) : SpinResult
    data object NoChance : SpinResult
    data object AlreadySpun : SpinResult
    data class Error(val message: String) : SpinResult
}

sealed interface GrantResult {
    data class Success(val chances: Int) : GrantResult
    data class Error(val message: String) : GrantResult
}

object SpinStore {
    const val DAILY_CHANCES = 5
    private const val MAX_REWARDED_CHANCES = 50

    /** Urutan hadiah mengikuti sektor roda searah jarum jam dari posisi jarum. */
    internal val sectorPrizes = longArrayOf(10L, 0L, 20L, 30L, 0L, 40L, 50L, 0L)
    private val validPrizes = sectorPrizes.toSet()

    /**
     * Server lama memakai urutan hadiah yang berbeda. Petakan hasil ke sektor
     * roda yang benar agar app tetap kompatibel selama function belum redeploy.
     */
    internal fun wheelIndexFor(index: Int, prize: Long): Int? {
        if (index !in sectorPrizes.indices || prize !in validPrizes) return null
        if (sectorPrizes[index] == prize) return index
        val candidates = sectorPrizes.indices.filter { sectorPrizes[it] == prize }
        return candidates.getOrNull(Math.floorMod(index, candidates.size))
    }

    internal fun dailyChances(day: String, today: String, stored: Int, count: Int): Int {
        if (day != today) return DAILY_CHANCES
        if (count <= 1 && stored <= 1) return DAILY_CHANCES
        return stored.coerceIn(0, DAILY_CHANCES)
    }

    internal fun nextChance(current: Int): Int =
        (current + 1).coerceIn(0, DAILY_CHANCES)

    private val zonkSectors = listOf(1, 4, 7)

    /**
     * Mode gratis tanpa Cloud Functions: spin tetap berputar dan berhenti di
     * sektor ZONK. Tidak ada poin yang ditulis, jadi aturan poin tetap aman.
     */
    internal fun localZonkOutcome(
        now: Long = System.currentTimeMillis(),
        index: Int = zonkSectors.random(),
        chances: Int = 0,
    ): SpinOutcome {
        val sector = if (index in zonkSectors) index else zonkSectors.random()
        return SpinOutcome(
            index = sector,
            prize = 0L,
            points = 0L,
            date = Rewards.wibDate(now),
            at = now,
            chances = chances,
            local = true,
        )
    }

    private fun localSpin(
        uid: String,
        fallbackChances: Int,
        onResult: (SpinResult) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        val today = Rewards.wibDate(now)
        val sector = Random.nextInt(sectorPrizes.size)
        val prize = sectorPrizes[sector]
        var outcomeChances = (fallbackChances - 1).coerceAtLeast(0)
        var noChance = false
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/spin")
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val day = currentData.child("day").getValue(String::class.java).orEmpty()
                val count = (currentData.child("count").value as? Number)?.toInt() ?: 0
                val stored = (currentData.child("chances").value as? Number)?.toInt() ?: DAILY_CHANCES
                val currentChances = dailyChances(day, today, stored, count)
                if (currentChances <= 0) {
                    noChance = true
                    return Transaction.abort()
                }
                outcomeChances = currentChances - 1
                currentData.child("day").value = today
                currentData.child("count").value = if (day == today) count + 1 else 1
                currentData.child("chances").value = outcomeChances
                currentData.child("lastPrize").value = prize
                currentData.child("lastIndex").value = sector
                currentData.child("lastAt").value = now
                currentData.child("history").child(now.toString()).value = mapOf(
                    "date" to today,
                    "index" to sector,
                    "prize" to prize,
                    "at" to now,
                )
                if (day != today) {
                    currentData.child("rewardedCount").value = 0
                    currentData.child("lastRewardAt").value = 0L
                }
                return Transaction.success(currentData)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                when {
                    noChance -> onResult(SpinResult.NoChance)
                    error != null || !committed -> onResult(SpinResult.Error("Spin tidak dapat diproses. Coba lagi."))
                    prize <= 0L -> {
                        FirebaseDatabase.getInstance()
                            .getReference("users/$uid/transactions/spin-$now")
                            .setValue(mapOf(
                                "type" to "spin",
                                "points" to 0L,
                                "day" to today,
                                "at" to now,
                                "index" to sector,
                            ))
                        onResult(
                            SpinResult.Success(
                                SpinOutcome(sector, 0L, 0L, today, now, outcomeChances, local = true),
                            ),
                        )
                    }
                    else -> claimLocalPrize(uid, now, prize, today, outcomeChances, sector, onResult)
                }
            }
        })
    }

    private fun claimLocalPrize(
        uid: String,
        at: Long,
        prize: Long,
        today: String,
        chances: Int,
        sector: Int,
        onResult: (SpinResult) -> Unit,
    ) {
        var total = 0L
        var alreadyCredited = false
        FirebaseDatabase.getInstance().getReference("users/$uid/rewards")
            .runTransaction(object : Transaction.Handler {
                override fun doTransaction(current: MutableData): Transaction.Result {
                    val points = (current.child("points").value as? Number)?.toLong() ?: 0L
                    if ((current.child("lastSpinAt").value as? Number)?.toLong() == at) {
                        alreadyCredited = true
                        total = points
                        return Transaction.abort()
                    }
                    total = points + prize
                    current.child("points").value = total
                    current.child("lastSpinAt").value = at
                    current.child("lastSpinPrize").value = prize
                    return Transaction.success(current)
                }

                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                    if (error != null || (!committed && !alreadyCredited)) {
                        onResult(SpinResult.Error("Hadiah spin gagal disimpan. Coba lagi."))
                        return
                    }
                    FirebaseDatabase.getInstance()
                        .getReference("users/$uid/transactions/spin-$at")
                        .setValue(mapOf(
                            "type" to "spin",
                            "points" to prize,
                            "day" to today,
                            "at" to at,
                            "index" to sector,
                        ))
                    if (!alreadyCredited) {
                        UserNotificationStore.push(
                            uid,
                            "Hadiah spin",
                            "+${Rewards.formatPoints(prize)} poin dari Spin Bonus.",
                        )
                    }
                    onResult(SpinResult.Success(SpinOutcome(sector, prize, total, today, at, chances, local = true)))
                }
            })
    }

    fun spin(currentChances: Int = DAILY_CHANCES, onResult: (SpinResult) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(SpinResult.Error("Silakan login terlebih dahulu."))
            return
        }
        localSpin(uid, currentChances, onResult)
    }

    fun grantChance(currentChances: Int = DAILY_CHANCES, onResult: (GrantResult) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(GrantResult.Error("Silakan login terlebih dahulu."))
            return
        }
        val now = System.currentTimeMillis()
        val today = Rewards.wibDate(now)
        var nextChances = nextChance(currentChances)
        var maxReached = false
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/spin")
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val day = currentData.child("day").getValue(String::class.java).orEmpty()
                val count = (currentData.child("count").value as? Number)?.toInt() ?: 0
                val stored = (currentData.child("chances").value as? Number)?.toInt() ?: DAILY_CHANCES
                val currentChances = dailyChances(day, today, stored, count)
                if (currentChances >= DAILY_CHANCES) {
                    maxReached = true
                    return Transaction.abort()
                }
                nextChances = nextChance(currentChances)
                val rewardedCount = if (day == today) {
                    (currentData.child("rewardedCount").value as? Number)?.toInt() ?: 0
                } else {
                    0
                }
                currentData.child("day").value = today
                currentData.child("count").value = if (day == today) count else 0
                currentData.child("chances").value = nextChances
                currentData.child("rewardedCount").value =
                    (rewardedCount + 1).coerceAtMost(MAX_REWARDED_CHANCES)
                currentData.child("lastRewardAt").value = now
                return Transaction.success(currentData)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                when {
                    maxReached -> onResult(GrantResult.Error("Kesempatan spin sudah maksimal."))
                    error != null -> onResult(GrantResult.Error("Gagal menambah kesempatan: ${error.message}"))
                    !committed -> onResult(GrantResult.Error("Kesempatan spin tidak tersimpan. Coba lagi."))
                    else -> onResult(GrantResult.Success(nextChances))
                }
            }
        })
    }
}

@Composable
fun rememberSpinState(uid: String?): SpinState {
    var state by remember(uid) { mutableStateOf(SpinState()) }
    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("users/$uid/spin")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val today = Rewards.wibDate(System.currentTimeMillis())
                    val day = snapshot.child("day").getValue(String::class.java).orEmpty()
                    val count = (snapshot.child("count").value as? Number)?.toInt() ?: 0
                    val storedChances = (snapshot.child("chances").value as? Number)?.toInt()
                        ?: SpinStore.DAILY_CHANCES
                    val history = snapshot.child("history").children.mapNotNull { child ->
                        val date = child.child("date").getValue(String::class.java) ?: child.key ?: return@mapNotNull null
                        SpinHistoryEntry(
                            date = date,
                            index = (child.child("index").value as? Number)?.toInt() ?: 0,
                            prize = (child.child("prize").value as? Number)?.toLong() ?: 0L,
                            at = (child.child("at").value as? Number)?.toLong() ?: 0L,
                        )
                    }.sortedByDescending { it.at }
                    state = SpinState(
                        day = day,
                        count = if (day == today) count else 0,
                        chances = SpinStore.dailyChances(day, today, storedChances, count),
                        rewardedCount = (snapshot.child("rewardedCount").value as? Number)?.toInt() ?: 0,
                        lastRewardAt = (snapshot.child("lastRewardAt").value as? Number)?.toLong() ?: 0L,
                        lastPrize = (snapshot.child("lastPrize").value as? Number)?.toLong() ?: 0L,
                        lastIndex = (snapshot.child("lastIndex").value as? Number)?.toInt() ?: 0,
                        lastAt = (snapshot.child("lastAt").value as? Number)?.toLong() ?: 0L,
                        history = history,
                        loaded = true,
                    )
                }

                override fun onCancelled(error: DatabaseError) {
                    state = state.copy(loaded = true)
                }
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }
    return state
}
