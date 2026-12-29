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
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class RewardState(
    val points: Long = 0,
    val watchDay: String = "",
    val watchCount: Int = 0,
    val lastCheckin: String = "",
    val checkinCount: Int = 0,
    val loaded: Boolean = false,
) {
    val watchCountToday: Int get() = if (watchDay == Rewards.today()) watchCount else 0
    val checkedInToday: Boolean get() = lastCheckin == Rewards.today()
}

object Rewards {
    const val DAILY_WATCH_LIMIT = 20
    const val WATCH_POINTS = 50L

    sealed interface ClaimResult {
        data class Success(val points: Long, val watchCount: Int) : ClaimResult
        data object AlreadyCheckedIn : ClaimResult
        data object WatchLimitReached : ClaimResult
        data class Error(val message: String) : ClaimResult
    }

    fun today(): String = LocalDate.now(ZoneId.of("Asia/Jakarta")).toString()

    fun formatPoints(value: Long): String =
        NumberFormat.getIntegerInstance(Locale("id", "ID")).format(value)

    fun claimCheckIn(onResult: (ClaimResult) -> Unit) {
        claim(onResult) { current ->
            val today = today()
            if (current.text("lastCheckin") == today) {
                ClaimResult.AlreadyCheckedIn
            } else {
                val points = current.long("points") + PointRules.DAILY_CHECKIN
                val count = current.long("checkinCount") + 1
                current.child("points").value = points
                current.child("lastCheckin").value = today
                current.child("checkinCount").value = count
                if (current.text("watchDay").isBlank()) {
                    current.child("watchDay").value = today
                    current.child("watchCount").value = 0L
                }
                ClaimResult.Success(points, current.long("watchCount").toInt())
            }
        }
    }

    fun claimWatch(onResult: (ClaimResult) -> Unit) {
        claim(onResult) { current ->
            val today = today()
            var count = current.long("watchCount").toInt()
            if (current.text("watchDay") != today) count = 0
            if (count >= DAILY_WATCH_LIMIT) {
                ClaimResult.WatchLimitReached
            } else {
                val points = current.long("points") + WATCH_POINTS
                count += 1
                current.child("points").value = points
                current.child("watchDay").value = today
                current.child("watchCount").value = count.toLong()
                if (current.child("lastCheckin").value == null) current.child("lastCheckin").value = ""
                if (current.child("checkinCount").value == null) current.child("checkinCount").value = 0L
                ClaimResult.Success(points, count)
            }
        }
    }

    private fun claim(onResult: (ClaimResult) -> Unit, action: (MutableData) -> ClaimResult?) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(ClaimResult.Error("Silakan login terlebih dahulu."))
            return
        }
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards")
        var outcome: ClaimResult? = null
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                outcome = action(current)
                return if (outcome is ClaimResult.Success) Transaction.success(current) else Transaction.abort()
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                when {
                    error != null -> onResult(ClaimResult.Error("Gagal menyimpan poin: ${error.message}"))
                    else -> onResult(outcome ?: ClaimResult.Error("Klaim tidak dapat diproses."))
                }
            }
        })
    }

    private fun MutableData.long(key: String) = (child(key).value as? Number)?.toLong() ?: 0L
    private fun MutableData.text(key: String) = child(key).getValue(String::class.java).orEmpty()
}

@Composable
fun rememberRewardState(uid: String?): RewardState {
    var state by remember(uid) { mutableStateOf(RewardState()) }
    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("users/$uid")
            val listener = object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val rewards = snap.child("rewards")
                    val points = if (rewards.child("points").exists()) {
                        (rewards.child("points").value as? Number)?.toLong() ?: 0L
                    } else {
                        (snap.child("points").value as? Number)?.toLong() ?: 0L
                    }
                    state = RewardState(
                        points = points,
                        watchDay = rewards.child("watchDay").getValue(String::class.java).orEmpty(),
                        watchCount = (rewards.child("watchCount").value as? Number)?.toInt() ?: 0,
                        lastCheckin = rewards.child("lastCheckin").getValue(String::class.java).orEmpty(),
                        checkinCount = (rewards.child("checkinCount").value as? Number)?.toInt() ?: 0,
                        loaded = true,
                    )
                }

                override fun onCancelled(error: DatabaseError) { state = state.copy(loaded = true) }
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }
    return state
}
