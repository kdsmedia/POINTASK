package com.altomedia.pointask

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PointTransaction(
    val id: String,
    val type: String,
    val points: Long,
    val at: Long,
    val day: String = "",
    val label: String = "",
    val reason: String = "",
)

data class PointHistoryState(
    val rows: List<PointTransaction> = emptyList(),
    val loaded: Boolean = false,
)

internal fun pointTransactionType(type: String): String = when (type) {
    "checkin" -> "checkin"
    "referral" -> "referral"
    "task" -> "task"
    "spin", "watch", "luckybox", "airdrop", "bonus", "event" -> "event"
    "redeem", "payout" -> "redeem"
    else -> "event"
}

internal fun pointTransactionTitle(type: String): String = when (type) {
    "checkin" -> "Check-in harian"
    "spin" -> "Spin Bonus"
    "watch" -> "Tonton video"
    "luckybox" -> "Lucky Box"
    "bonus" -> "Klaim Bonus"
    "airdrop" -> "Weekly Airdrop"
    "referral" -> "Bonus Referral"
    "task" -> "Bonus Task"
    "redeem", "payout" -> "Penukaran poin"
    "admin" -> "Koreksi saldo"
    else -> "Bonus poin"
}

internal fun pointHistoryText(value: String): String =
    value.replace("Penyesuaian admin", "Koreksi saldo", ignoreCase = true)

internal fun pointTransactionIcon(type: String): String = when (type) {
    "checkin" -> "📅"
    "spin" -> "🎡"
    "watch" -> "🎬"
    "luckybox" -> "🎁"
    "bonus" -> "🤖"
    "airdrop" -> "🪂"
    "referral" -> "👥"
    "task" -> "✅"
    "redeem", "payout" -> "💸"
    "admin" -> "🛠️"
    else -> "⭐"
}

internal fun pointTransactionTime(at: Long): String {
    if (at <= 0L) return ""
    val format = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }
    return format.format(Date(at))
}

private fun parseTransaction(child: DataSnapshot): PointTransaction? {
    val id = child.key ?: return null
    val type = child.child("type").getValue(String::class.java) ?: return null
    val points = (child.child("points").value as? Number)?.toLong() ?: return null
    val at = (child.child("at").value as? Number)?.toLong() ?: 0L
    val dayValue = child.child("day").value
    val day = when (dayValue) {
        is String -> dayValue
        is Number -> dayValue.toString()
        else -> ""
    }
    val label = child.child("title").getValue(String::class.java).orEmpty()
    val reason = child.child("reason").getValue(String::class.java).orEmpty()
    return PointTransaction(id, type, points, at, day, label, reason)
}

@Composable
fun rememberPointHistory(uid: String?): PointHistoryState {
    var state by remember(uid) { mutableStateOf(PointHistoryState()) }
    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("users/$uid/transactions")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val rows = snapshot.children.mapNotNull(::parseTransaction)
                        .sortedWith(compareByDescending<PointTransaction> { it.at }.thenByDescending { it.id })
                    state = PointHistoryState(rows = rows, loaded = true)
                }

                override fun onCancelled(error: DatabaseError) {
                    state = PointHistoryState(loaded = true)
                }
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }
    return state
}
