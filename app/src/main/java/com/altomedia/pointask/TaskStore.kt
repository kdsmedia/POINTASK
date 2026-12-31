package com.altomedia.pointask

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction

internal const val VIDEO_TASK_COOLDOWN_MS = 24L * 60 * 60 * 1000

sealed interface TaskClaimResult {
    data class Success(val points: Long, val awarded: Long) : TaskClaimResult
    data object AlreadyClaimed : TaskClaimResult
    data class Error(val message: String) : TaskClaimResult
}

object TaskStore {
    fun claim(uid: String, task: Task, onResult: (TaskClaimResult) -> Unit) {
        if (task.id.isBlank() || task.points <= 0L) {
            onResult(TaskClaimResult.Error("Hadiah task belum diatur admin."))
            return
        }
        val base = task.points
        FirebaseDatabase.getInstance().getReference("users/$uid/vip").get()
            .addOnSuccessListener { snapshot ->
                val vip = snapshot.getValue(String::class.java).orEmpty()
                val multiplier = if (vip.isNotBlank() && vip != "vip0") {
                    AppConfig.current.vipMultiplier.toDoubleOrNull()?.coerceIn(1.0, 10.0) ?: 1.0
                } else 1.0
                val awarded = (base * multiplier).toLong().coerceAtLeast(base)
                claimAward(uid, task, awarded, onResult)
            }
            .addOnFailureListener { claimAward(uid, task, base, onResult) }
    }

    private fun claimAward(uid: String, task: Task, awarded: Long, onResult: (TaskClaimResult) -> Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards")
        var outcome: TaskClaimResult? = null
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                val existing = current.child("taskClaims").child(task.id)
                if (existing.value != null) {
                    val lastAt = (existing.child("at").value as? Number)?.toLong() ?: 0L
                    val canRepeat = task.category == "video" &&
                        (lastAt <= 0L || System.currentTimeMillis() - lastAt >= VIDEO_TASK_COOLDOWN_MS)
                    if (!canRepeat) {
                        outcome = TaskClaimResult.AlreadyClaimed
                        return Transaction.abort()
                    }
                }
                val next = ((current.child("points").value as? Number)?.toLong() ?: 0L) + awarded
                current.child("points").value = next
                current.child("lastTaskId").value = task.id
                current.child("lastTaskPoints").value = awarded
                if (task.category == "app") {
                    current.child("appInstalls").child(task.id).child("status").value = "claimed"
                }
                current.child("taskClaims").child(task.id).value = mapOf(
                    "taskId" to task.id,
                    "points" to awarded,
                    "at" to ServerValue.TIMESTAMP,
                )
                outcome = TaskClaimResult.Success(next, awarded)
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error == null && committed && outcome is TaskClaimResult.Success) {
                    FirebaseDatabase.getInstance()
                        .getReference("users/$uid/transactions/task-${task.id}")
                        .setValue(mapOf(
                            "type" to "task",
                            "points" to awarded,
                            "title" to task.title.take(120),
                            "at" to ServerValue.TIMESTAMP,
                        ))
                    incrementTaskStats(uid)
                    UserNotificationStore.push(
                        uid,
                        "Task selesai",
                        "+${Rewards.formatPoints(awarded)} poin dari task ${task.title}.",
                    )
                }
                when {
                    error != null -> onResult(TaskClaimResult.Error("Gagal menyimpan poin: ${error.message}"))
                    outcome is TaskClaimResult.Success && !committed ->
                        onResult(TaskClaimResult.Error("Task tidak dapat diklaim."))
                    else -> onResult(outcome ?: TaskClaimResult.Error("Task tidak dapat diklaim."))
                }
            }
        })
    }

    private fun incrementTaskStats(uid: String) {
        FirebaseDatabase.getInstance().getReference("users/$uid/stats")
            .runTransaction(object : Transaction.Handler {
                override fun doTransaction(current: MutableData): Transaction.Result {
                    val done = (current.child("tasksDone").value as? Number)?.toLong() ?: 0L
                    current.child("tasksDone").value = done + 1
                    return Transaction.success(current)
                }

                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) = Unit
            })
    }
}
