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
    val lastPrize: Long = 0,
    val lastIndex: Int = 0,
    val lastAt: Long = 0,
    val history: List<SpinHistoryEntry> = emptyList(),
    val loaded: Boolean = false,
)

sealed interface SpinResult {
    data class Success(val outcome: SpinOutcome) : SpinResult
    data object AlreadySpun : SpinResult
    data class Error(val message: String) : SpinResult
}

object SpinStore {
    private val validPrizes = setOf(0L, 10L, 20L, 30L, 40L, 50L)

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
                if (index !in 0..7 || prize !in validPrizes || points < 0 || date.isNullOrBlank()) {
                    onResult(SpinResult.Error("Hasil spin tidak valid. Coba lagi."))
                } else {
                    onResult(SpinResult.Success(SpinOutcome(index, prize, points, date, at)))
                }
            }
            .addOnFailureListener { error ->
                val code = (error as? FirebaseFunctionsException)?.code
                when (code) {
                    FirebaseFunctionsException.Code.ALREADY_EXISTS ->
                        onResult(SpinResult.AlreadySpun)
                    FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                        onResult(SpinResult.Error("Sesi login berakhir. Silakan login ulang."))
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                        onResult(SpinResult.Error("Data poin belum siap. Coba lagi."))
                    FirebaseFunctionsException.Code.UNAVAILABLE ->
                        onResult(SpinResult.Error("Layanan spin sedang sibuk. Coba lagi."))
                    else -> onResult(SpinResult.Error("Spin gagal diproses. Coba lagi."))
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
                        val date = child.key ?: return@mapNotNull null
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
