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
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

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
        val sector = zonkSectors.random()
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
                currentData.child("lastPrize").value = 0L
                currentData.child("lastIndex").value = sector
                currentData.child("lastAt").value = now
                currentData.child("history").child(now.toString()).value = mapOf(
                    "date" to today,
                    "index" to sector,
                    "prize" to 0L,
                    "at" to now,
                )
                if (day != today) {
                    currentData.child("rewardedCount").value = 0
                    currentData.child("lastRewardAt").value = 0L
                }
                return Transaction.success(currentData)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (committed) {
                    FirebaseDatabase.getInstance()
                        .getReference("users/$uid/transactions/spin-$now")
                        .setValue(mapOf(
                            "type" to "spin",
                            "points" to 0L,
                            "day" to today,
                            "at" to now,
                            "index" to sector,
                        ))
                }
                if (noChance) {
                    onResult(SpinResult.NoChance)
                } else {
                    onResult(SpinResult.Success(localZonkOutcome(now, sector, outcomeChances)))
                }
            }
        })
    }

    fun spin(currentChances: Int = DAILY_CHANCES, onResult: (SpinResult) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(SpinResult.Error("Silakan login terlebih dahulu."))
            return
        }
        FirebaseFunctions.getInstance()
            .getHttpsCallable("spinWheel")
            .call()
            .addOnSuccessListener { task ->
                val data = task.getData() as? Map<*, *>
                val index = (data?.get("index") as? Number)?.toInt() ?: -1
                val prize = (data?.get("prize") as? Number)?.toLong() ?: -1L
                val points = (data?.get("points") as? Number)?.toLong() ?: -1L
                val date = data?.get("date") as? String
                val at = (data?.get("at") as? Number)?.toLong() ?: 0L
                val chances = (data?.get("chances") as? Number)?.toInt() ?: 0
                val visualIndex = wheelIndexFor(index, prize)
                if (visualIndex == null || points < 0 || date.isNullOrBlank()) {
                    localSpin(uid, currentChances, onResult)
                } else {
                    onResult(SpinResult.Success(SpinOutcome(visualIndex, prize, points, date, at, chances)))
                }
            }
            .addOnFailureListener { error ->
                val code = (error as? FirebaseFunctionsException)?.code
                when (code) {
                    FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                        onResult(SpinResult.NoChance)
                    FirebaseFunctionsException.Code.ALREADY_EXISTS ->
                        onResult(SpinResult.AlreadySpun)
                    FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                        onResult(SpinResult.Error("Sesi login berakhir. Silakan login ulang."))
                    else -> localSpin(uid, currentChances, onResult)
                }
            }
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
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/spin")
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                val day = currentData.child("day").getValue(String::class.java).orEmpty()
                val count = (currentData.child("count").value as? Number)?.toInt() ?: 0
                val stored = (currentData.child("chances").value as? Number)?.toInt() ?: DAILY_CHANCES
                val currentChances = dailyChances(day, today, stored, count)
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
                onResult(GrantResult.Success(nextChances))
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
