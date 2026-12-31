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
    val chances: Int = 1,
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

    private val zonkSectors = listOf(1, 4, 7)

    /**
     * Mode gratis tanpa Cloud Functions: spin tetap berputar dan berhenti di
     * sektor ZONK. Tidak ada poin yang ditulis, jadi aturan poin tetap aman.
     */
    internal fun localZonkOutcome(
        now: Long = System.currentTimeMillis(),
        index: Int = zonkSectors.random(),
    ): SpinOutcome {
        val sector = if (index in zonkSectors) index else zonkSectors.random()
        return SpinOutcome(
            index = sector,
            prize = 0L,
            points = 0L,
            date = Rewards.wibDate(now),
            at = now,
            chances = 0,
            local = true,
        )
    }

    fun spin(onResult: (SpinResult) -> Unit) {
        if (FirebaseAuth.getInstance().currentUser == null) {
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
                    onResult(SpinResult.Error("Hasil spin tidak valid. Coba lagi."))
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
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                        onResult(SpinResult.Error("Data poin belum siap. Coba lagi."))
                    FirebaseFunctionsException.Code.NOT_FOUND,
                    FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                        onResult(SpinResult.Success(localZonkOutcome()))
                    FirebaseFunctionsException.Code.UNAVAILABLE ->
                        onResult(SpinResult.Error("Layanan spin sedang sibuk. Coba lagi."))
                    else -> onResult(SpinResult.Error("Spin gagal diproses. Coba lagi."))
                }
            }
    }

    fun grantChance(onResult: (GrantResult) -> Unit) {
        if (FirebaseAuth.getInstance().currentUser == null) {
            onResult(GrantResult.Error("Silakan login terlebih dahulu."))
            return
        }
        FirebaseFunctions.getInstance()
            .getHttpsCallable("grantSpinChance")
            .call()
            .addOnSuccessListener { task ->
                val data = task.getData() as? Map<*, *>
                val chances = (data?.get("chances") as? Number)?.toInt() ?: -1
                if (chances < 0) {
                    onResult(GrantResult.Error("Kesempatan tambahan gagal diproses."))
                } else {
                    onResult(GrantResult.Success(chances))
                }
            }
            .addOnFailureListener { error ->
                val code = (error as? FirebaseFunctionsException)?.code
                when (code) {
                    FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                        onResult(GrantResult.Error("Sesi login berakhir. Silakan login ulang."))
                    FirebaseFunctionsException.Code.NOT_FOUND,
                    FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                        onResult(GrantResult.Error("Layanan bonus video belum aktif. Hubungi admin."))
                    FirebaseFunctionsException.Code.UNAVAILABLE ->
                        onResult(GrantResult.Error("Layanan sedang sibuk. Coba lagi."))
                    else -> onResult(GrantResult.Error("Kesempatan tambahan gagal diproses."))
                }
            }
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
                        day = snapshot.child("day").getValue(String::class.java).orEmpty(),
                        count = (snapshot.child("count").value as? Number)?.toInt() ?: 0,
                        chances = (snapshot.child("chances").value as? Number)?.toInt() ?: 1,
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
