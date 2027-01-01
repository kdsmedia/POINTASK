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
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class RewardState(
    val points: Long = 0,
    val watchDay: String = "",
    val watchCount: Int = 0,
    val videoDay: String = "",
    val videoCount: Int = 0,
    val lastCheckin: String = "",
    val checkinCount: Int = 0,
    val streakDay: Int = 0,
    val referralClaimed: Boolean = false,
    val referralCode: String = "",
    val referralOwner: String = "",
    val loaded: Boolean = false,
) {
    val watchCountToday: Int get() = if (watchDay == Rewards.today()) watchCount else 0
    val videoCountToday: Int get() = if (videoDay == Rewards.today()) videoCount else 0
    val checkedInToday: Boolean get() = lastCheckin == Rewards.today()
}

object Rewards {
    const val DAILY_WATCH_LIMIT = 20
    const val WATCH_POINTS = 50L
    const val DAILY_VIDEO_LIMIT = 50
    const val VIDEO_TASK_POINTS = 100L
    const val BONUS_MIN_POINTS = 20L
    const val BONUS_MAX_POINTS = 50L
    const val BONUS_COOLDOWN_MS = 5L * 60L * 1000L
    const val CHECKIN_MAX_DAY = 7
    val CHECKIN_BONUS: LongArray
        get() {
            val base = AppConfig.current.checkinBonus.coerceAtLeast(1)
            return longArrayOf(base, base * 2, base * 3, base * 4, base * 5, base * 6, base * 10)
        }

    private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
    @Volatile private var serverTimeOffsetMs = 0L
    @Volatile private var clockStarted = false
    @Volatile private var clockSynced = false

    sealed interface ClaimResult {
        data class Success(
            val points: Long,
            val count: Int,
            val day: Int = 0,
            val awarded: Long = 0,
            val warning: String? = null,
        ) : ClaimResult
        data object AlreadyCheckedIn : ClaimResult
        data object WatchLimitReached : ClaimResult
        data class Error(val message: String) : ClaimResult
    }

    sealed interface BonusClaimResult {
        data class Success(val points: Long, val awarded: Long) : BonusClaimResult
        data object Cooldown : BonusClaimResult
        data class Error(val message: String) : BonusClaimResult
    }

    /** Sinkron ke waktu server agar reset harian tidak bergantung jam perangkat. */
    fun startClock() {
        if (clockStarted) return
        clockStarted = true
        val registered = runCatching {
            FirebaseDatabase.getInstance().getReference(".info/serverTimeOffset")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        serverTimeOffsetMs = (snapshot.value as? Number)?.toLong() ?: 0L
                        clockSynced = true
                    }

                    override fun onCancelled(error: DatabaseError) { clockStarted = false }
                })
        }.isSuccess
        if (!registered) clockStarted = false
    }

    fun isClockSynced(): Boolean = clockSynced

    fun wibDate(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(WIB).toLocalDate().toString()

    fun today(): String = wibDate(System.currentTimeMillis() + serverTimeOffsetMs)

    fun checkinPoints(day: Int): Long = CHECKIN_BONUS[(day - 1).coerceIn(0, CHECKIN_MAX_DAY - 1)]

    fun isYesterday(lastCheckin: String, today: String): Boolean =
        runCatching { LocalDate.parse(lastCheckin).plusDays(1).toString() == today }.getOrDefault(false)

    fun nextStreakDay(lastCheckin: String, streakDay: Int, today: String): Int {
        if (lastCheckin == today) return 0
        val yesterday = runCatching { LocalDate.parse(today).minusDays(1).toString() }.getOrNull() ?: return 1
        return when {
            lastCheckin == yesterday && streakDay in 1 until CHECKIN_MAX_DAY -> streakDay + 1
            lastCheckin == yesterday && streakDay == CHECKIN_MAX_DAY -> 1
            else -> 1
        }
    }

    fun claimedStreakDays(lastCheckin: String, streakDay: Int, today: String): Int {
        if (lastCheckin == today) return if (streakDay in 1..CHECKIN_MAX_DAY) streakDay else 1
        val yesterday = runCatching { LocalDate.parse(today).minusDays(1).toString() }.getOrNull() ?: return 0
        if (lastCheckin != yesterday) return 0
        return if (streakDay == CHECKIN_MAX_DAY) 0 else streakDay.coerceIn(0, CHECKIN_MAX_DAY - 1)
    }

    fun claimableStreakDay(lastCheckin: String, streakDay: Int, today: String): Int =
        if (lastCheckin == today) 0 else nextStreakDay(lastCheckin, streakDay, today)

    fun streakBroken(lastCheckin: String, today: String): Boolean {
        if (lastCheckin.isBlank() || lastCheckin == today) return false
        return !isYesterday(lastCheckin, today)
    }

    fun formatPoints(value: Long): String =
        NumberFormat.getIntegerInstance(Locale("id", "ID")).format(value)

    fun claimCheckIn(onResult: (ClaimResult) -> Unit) {
        var claimedDate = ""
        var claimedDay = 0
        claim({ result ->
            if (result is ClaimResult.Success) recordCheckIn(claimedDate, claimedDay, result, onResult)
            else onResult(result)
        }) { current ->
            val date = today()
            claimedDate = date
            val last = current.text("lastCheckin")
            val future = last.isNotBlank() && runCatching {
                LocalDate.parse(last).isAfter(LocalDate.parse(date))
            }.getOrDefault(false)
            when {
                last == date -> ClaimResult.AlreadyCheckedIn
                future -> ClaimResult.Error("Tanggal perangkat tidak valid.")
                else -> {
                    val day = nextStreakDay(last, current.long("streakDay").toInt(), date)
                    val awarded = checkinPoints(day)
                    val points = current.long("points") + awarded
                    val count = current.long("checkinCount").toInt() + 1
                    current.child("points").value = points
                    current.child("lastCheckin").value = date
                    current.child("checkinCount").value = count
                    current.child("streakDay").value = day.toLong()
                    current.child("lastCheckinPoints").value = awarded
                    if (current.text("watchDay").isBlank()) {
                        current.child("watchDay").value = date
                        current.child("watchCount").value = 0L
                    } else if (current.child("watchCount").value == null) {
                        current.child("watchCount").value = 0L
                    }
                    claimedDay = day
                    ClaimResult.Success(points, count, day, awarded)
                }
            }
        }
    }

    private fun recordCheckIn(
        date: String,
        day: Int,
        result: ClaimResult.Success,
        onResult: (ClaimResult) -> Unit,
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null || date.isBlank()) {
            onResult(result.copy(warning = "Riwayat detail belum tersimpan."))
            return
        }
        val updates = mapOf<String, Any>(
            "users/$uid/checkins/$date" to mapOf<String, Any>(
                "points" to result.awarded,
                "day" to day,
                "at" to ServerValue.TIMESTAMP,
            ),
            "users/$uid/transactions/checkin-$date" to mapOf<String, Any>(
                "type" to "checkin",
                "points" to result.awarded,
                "day" to day,
                "at" to ServerValue.TIMESTAMP,
            ),
        )
        FirebaseDatabase.getInstance().reference.updateChildren(updates)
            .addOnSuccessListener {
                UserNotificationStore.push(
                    uid,
                    "Check-in berhasil",
                    "+${Rewards.formatPoints(result.awarded)} poin dari check-in hari ke-$day.",
                )
                onResult(result)
            }
            .addOnFailureListener {
                onResult(result.copy(warning = "Poin sudah masuk. Riwayat detail belum tersimpan."))
            }
    }

    fun claimWatch(onResult: (ClaimResult) -> Unit) {
        var watchCount = 0
        claim({ result ->
            if (result is ClaimResult.Success) recordWatch(result, watchCount, onResult)
            else onResult(result)
        }) { current ->
            val today = today()
            var count = current.long("watchCount").toInt()
            if (current.text("watchDay") != today) count = 0
            if (count >= DAILY_WATCH_LIMIT) {
                ClaimResult.WatchLimitReached
            } else {
                val points = current.long("points") + WATCH_POINTS
                count += 1
                watchCount = count
                current.child("points").value = points
                current.child("watchDay").value = today
                current.child("watchCount").value = count.toLong()
                if (current.child("lastCheckin").value == null) current.child("lastCheckin").value = ""
                if (current.child("checkinCount").value == null) current.child("checkinCount").value = 0L
                ClaimResult.Success(points, count)
            }
        }
    }

    private fun recordWatch(
        result: ClaimResult.Success,
        count: Int,
        onResult: (ClaimResult) -> Unit,
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(result)
            return
        }
        val today = today()
        val record = mapOf(
            "type" to "watch",
            "points" to WATCH_POINTS,
            "day" to today,
            "count" to count,
            "at" to ServerValue.TIMESTAMP,
        )
        FirebaseDatabase.getInstance().reference
            .child("users/$uid/transactions/watch-$today-$count")
            .setValue(record)
            .addOnSuccessListener {
                UserNotificationStore.push(
                    uid,
                    "Iklan selesai ditonton",
                    "+${Rewards.formatPoints(WATCH_POINTS)} poin masuk ke saldo Anda.",
                )
                onResult(result)
            }
            .addOnFailureListener {
                onResult(result.copy(warning = "Poin sudah masuk. Riwayat belum tersimpan."))
            }
    }

    fun claimVideoAd(onResult: (ClaimResult) -> Unit) {
        var videoCount = 0
        claim({ result ->
            if (result is ClaimResult.Success) recordVideo(result, videoCount, onResult)
            else onResult(result)
        }) { current ->
            val today = today()
            var count = current.long("videoCount").toInt()
            if (current.text("videoDay") != today) count = 0
            if (count >= DAILY_VIDEO_LIMIT) {
                ClaimResult.WatchLimitReached
            } else {
                val points = current.long("points") + VIDEO_TASK_POINTS
                count += 1
                videoCount = count
                current.child("points").value = points
                current.child("videoDay").value = today
                current.child("videoCount").value = count.toLong()
                if (current.child("watchDay").value == null) current.child("watchDay").value = ""
                if (current.child("watchCount").value == null) current.child("watchCount").value = 0L
                if (current.child("lastCheckin").value == null) current.child("lastCheckin").value = ""
                if (current.child("checkinCount").value == null) current.child("checkinCount").value = 0L
                ClaimResult.Success(points, count, awarded = VIDEO_TASK_POINTS)
            }
        }
    }

    private fun recordVideo(
        result: ClaimResult.Success,
        count: Int,
        onResult: (ClaimResult) -> Unit,
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(result)
            return
        }
        val today = today()
        val record = mapOf(
            "type" to "watch",
            "points" to VIDEO_TASK_POINTS,
            "day" to today,
            "count" to count,
            "at" to ServerValue.TIMESTAMP,
        )
        FirebaseDatabase.getInstance().reference
            .child("users/$uid/transactions/watch-video-$today-$count")
            .setValue(record)
            .addOnSuccessListener {
                UserNotificationStore.push(
                    uid,
                    "Video selesai ditonton",
                    "+${Rewards.formatPoints(VIDEO_TASK_POINTS)} poin masuk ke saldo Anda.",
                )
                onResult(result)
            }
            .addOnFailureListener {
                onResult(result.copy(warning = "Poin sudah masuk. Riwayat belum tersimpan."))
            }
    }

    fun claimBonus(reward: Long, onResult: (BonusClaimResult) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(BonusClaimResult.Error("Silakan login terlebih dahulu."))
            return
        }
        if (reward !in BONUS_MIN_POINTS..BONUS_MAX_POINTS) {
            onResult(BonusClaimResult.Error("Hadiah bonus tidak valid."))
            return
        }
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards")
        var outcome: BonusClaimResult? = null
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                val now = System.currentTimeMillis() + serverTimeOffsetMs
                val lastAt = (current.child("bonus").child("lastAt").value as? Number)?.toLong() ?: 0L
                if (lastAt > 0L && now - lastAt < BONUS_COOLDOWN_MS) {
                    outcome = BonusClaimResult.Cooldown
                    return Transaction.abort()
                }
                val points = (current.child("points").value as? Number)?.toLong() ?: 0L
                val next = points + reward
                current.child("points").value = next
                current.child("bonus").child("lastAt").value = ServerValue.TIMESTAMP
                current.child("bonus").child("lastReward").value = reward
                current.child("bonus").child("count").value =
                    ((current.child("bonus").child("count").value as? Number)?.toLong() ?: 0L) + 1
                if (current.child("watchDay").value == null) current.child("watchDay").value = ""
                if (current.child("watchCount").value == null) current.child("watchCount").value = 0L
                if (current.child("lastCheckin").value == null) current.child("lastCheckin").value = ""
                if (current.child("checkinCount").value == null) current.child("checkinCount").value = 0L
                outcome = BonusClaimResult.Success(next, reward)
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error == null && committed && outcome is BonusClaimResult.Success) {
                    val success = outcome as BonusClaimResult.Success
                    FirebaseDatabase.getInstance()
                        .getReference("users/$uid/transactions/bonus-${System.currentTimeMillis()}")
                        .setValue(mapOf(
                            "type" to "bonus",
                            "points" to reward,
                            "at" to ServerValue.TIMESTAMP,
                        ))
                        .addOnSuccessListener {
                            UserNotificationStore.push(
                                uid,
                                "Klaim bonus",
                                "+${Rewards.formatPoints(reward)} poin bonus masuk ke saldo Anda.",
                            )
                        }
                    onResult(success)
                } else {
                    onResult(
                        when {
                            error != null -> BonusClaimResult.Error("Gagal menyimpan poin: ${error.message}")
                            !committed && outcome is BonusClaimResult.Success ->
                                BonusClaimResult.Error("Bonus tidak tersimpan. Coba lagi.")
                            else -> outcome ?: BonusClaimResult.Error("Bonus tidak dapat diklaim.")
                        },
                    )
                }
            }
        })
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
                    !committed -> onResult(
                        when (val value = outcome) {
                            is ClaimResult.Success -> ClaimResult.Error("Klaim tidak tersimpan. Coba lagi.")
                            null -> ClaimResult.Error("Klaim tidak dapat diproses.")
                            else -> value
                        }
                    )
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
                        videoDay = rewards.child("videoDay").getValue(String::class.java).orEmpty(),
                        videoCount = (rewards.child("videoCount").value as? Number)?.toInt() ?: 0,
                        lastCheckin = rewards.child("lastCheckin").getValue(String::class.java).orEmpty(),
                        checkinCount = (rewards.child("checkinCount").value as? Number)?.toInt() ?: 0,
                        streakDay = (rewards.child("streakDay").value as? Number)?.toInt() ?: 0,
                        referralClaimed = rewards.child("referralClaimed").getValue(Boolean::class.java) ?: false,
                        referralCode = rewards.child("referralCode").getValue(String::class.java).orEmpty(),
                        referralOwner = rewards.child("referralOwner").getValue(String::class.java).orEmpty(),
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
