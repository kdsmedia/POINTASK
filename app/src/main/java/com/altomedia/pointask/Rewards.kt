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
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import java.text.NumberFormat
import java.time.Instant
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

    private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
    @Volatile private var serverTimeOffsetMs = 0L
    @Volatile private var clockStarted = false

    sealed interface ClaimResult {
        data class Success(val points: Long, val count: Int, val warning: String? = null) : ClaimResult
        data object AlreadyCheckedIn : ClaimResult
        data object WatchLimitReached : ClaimResult
        data class Error(val message: String) : ClaimResult
    }

    /** Sinkron ke waktu server agar reset harian tidak bergantung jam perangkat. */
    fun startClock() {
        if (clockStarted) return
        clockStarted = true
        runCatching {
            FirebaseDatabase.getInstance().getReference(".info/serverTimeOffset")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        serverTimeOffsetMs = (snapshot.value as? Number)?.toLong() ?: 0L
                    }

                    override fun onCancelled(error: DatabaseError) = Unit
                })
        }
    }

    fun wibDate(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(WIB).toLocalDate().toString()

    fun today(): String = wibDate(System.currentTimeMillis() + serverTimeOffsetMs)

    fun formatPoints(value: Long): String =
        NumberFormat.getIntegerInstance(Locale("id", "ID")).format(value)

    fun claimCheckIn(onResult: (ClaimResult) -> Unit) {
        var claimedDate = ""
        claim({ result ->
            if (result is ClaimResult.Success) recordCheckIn(claimedDate, result, onResult)
            else onResult(result)
        }) { current ->
            val date = today()
            claimedDate = date
            if (current.text("lastCheckin") == date) {
                ClaimResult.AlreadyCheckedIn
            } else {
                val points = current.long("points") + PointRules.DAILY_CHECKIN
                val count = current.long("checkinCount").toInt() + 1
                current.child("points").value = points
                current.child("lastCheckin").value = date
                current.child("checkinCount").value = count
                if (current.text("watchDay").isBlank()) {
                    current.child("watchDay").value = date
                    current.child("watchCount").value = 0L
                } else if (current.child("watchCount").value == null) {
                    current.child("watchCount").value = 0L
                }
                ClaimResult.Success(points, count)
            }
        }
    }

    private fun recordCheckIn(date: String, result: ClaimResult.Success, onResult: (ClaimResult) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null || date.isBlank()) {
            onResult(result.copy(warning = "Riwayat detail belum tersimpan."))
            return
        }
        val updates = mapOf<String, Any>(
            "users/$uid/checkins/$date" to mapOf<String, Any>(
                "points" to PointRules.DAILY_CHECKIN,
                "at" to ServerValue.TIMESTAMP,
            ),
            "users/$uid/transactions/checkin-$date" to mapOf<String, Any>(
                "type" to "checkin",
                "points" to PointRules.DAILY_CHECKIN,
                "day" to date,
                "at" to ServerValue.TIMESTAMP,
            ),
        )
        FirebaseDatabase.getInstance().reference.updateChildren(updates)
            .addOnSuccessListener { onResult(result) }
            .addOnFailureListener {
                onResult(result.copy(warning = "Poin sudah masuk. Riwayat detail belum tersimpan."))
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

@Composable
fun rememberCheckinDates(uid: String?): Set<String> {
    var dates by remember(uid) { mutableStateOf(emptySet<String>()) }
    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("users/$uid/checkins")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    dates = snapshot.children.mapNotNull { it.key }.toSet()
                }

                override fun onCancelled(error: DatabaseError) = Unit
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }
    return dates
}
