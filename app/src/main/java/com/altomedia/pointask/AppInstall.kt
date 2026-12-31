package com.altomedia.pointask

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val DAY_MS = 24L * 60L * 60L * 1000L
private const val INSTALL_GRACE_MS = 10L * 60L * 1000L

sealed interface AppInstallCheck {
    data object None : AppInstallCheck
    data class Pending(val remainingMs: Long) : AppInstallCheck
    data object Eligible : AppInstallCheck
    data object Failed : AppInstallCheck
    data object Claimed : AppInstallCheck
    data class Error(val message: String) : AppInstallCheck
}

object AppInstallStore {
    private const val WORK = "pointask-app-install-check"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AppInstallCheckWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun start(context: Context, uid: String, task: Task, onResult: (AppInstallCheck) -> Unit) {
        val packageName = task.packageName.trim()
        if (packageName.isBlank() || task.durationDays <= 0) {
            onResult(AppInstallCheck.Error("Syarat install belum diatur admin."))
            return
        }
        val now = System.currentTimeMillis()
        val record = mapOf(
            "taskId" to task.id,
            "packageName" to packageName,
            "startedAt" to now,
            "durationDays" to task.durationDays,
            "status" to "pending",
            "at" to ServerValue.TIMESTAMP,
        )
        FirebaseDatabase.getInstance().getReference("users/$uid/rewards/appInstalls/${task.id}")
            .setValue(record)
            .addOnSuccessListener {
                onResult(AppInstallCheck.Pending(task.durationDays * DAY_MS))
                openDownload(context, task.url.ifBlank { playStoreUrl(packageName) })
            }
            .addOnFailureListener { onResult(AppInstallCheck.Error("Gagal menyimpan syarat install: ${it.message}")) }
    }

    fun refresh(context: Context, uid: String, task: Task, onResult: (AppInstallCheck) -> Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards/appInstalls/${task.id}")
        ref.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                onResult(AppInstallCheck.None)
                return@addOnSuccessListener
            }
            val status = snapshot.child("status").getValue(String::class.java).orEmpty()
            val packageName = snapshot.child("packageName").getValue(String::class.java).orEmpty()
            val startedAt = (snapshot.child("startedAt").value as? Number)?.toLong() ?: 0L
            val days = (snapshot.child("durationDays").value as? Number)?.toInt() ?: 0
            val due = startedAt + days * DAY_MS
            val now = System.currentTimeMillis()
            when (status) {
                "claimed" -> onResult(AppInstallCheck.Claimed)
                "failed" -> onResult(AppInstallCheck.Failed)
                "eligible" -> onResult(AppInstallCheck.Eligible)
                "pending" -> {
                    val installed = isInstalledAfter(context, packageName, startedAt)
                    when {
                        !installed && now - startedAt > INSTALL_GRACE_MS -> {
                            ref.child("status").setValue("failed")
                            onResult(AppInstallCheck.Failed)
                        }
                        now >= due -> {
                            ref.child("status").setValue("eligible")
                            onResult(AppInstallCheck.Eligible)
                        }
                        else -> onResult(AppInstallCheck.Pending((due - now).coerceAtLeast(0L)))
                    }
                }
                else -> onResult(AppInstallCheck.None)
            }
        }.addOnFailureListener { onResult(AppInstallCheck.Error("Gagal memeriksa install: ${it.message}")) }
    }

    fun openApp(context: Context, packageName: String, fallbackUrl: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            runCatching { context.startActivity(launch) }
        } else {
            openDownload(context, fallbackUrl.ifBlank { playStoreUrl(packageName) })
        }
    }

    private fun playStoreUrl(packageName: String): String =
        "https://play.google.com/store/apps/details?id=$packageName"

    fun openDownload(context: Context, url: String) {
        if (url.isBlank()) return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    internal fun isInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess
    }

    internal fun isInstalledAfter(context: Context, packageName: String, since: Long): Boolean {
        if (packageName.isBlank()) return false
        val info = runCatching { context.packageManager.getPackageInfo(packageName, 0) }.getOrNull() ?: return false
        return info.firstInstallTime >= since
    }
}

class AppInstallCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val snapshot = runCatching {
            FirebaseDatabase.getInstance()
                .getReference("users/$uid/rewards/appInstalls")
                .get()
                .awaitResult()
        }.getOrNull() ?: return Result.retry()
        for (child in snapshot.children) {
            if (child.child("status").getValue(String::class.java) != "pending") continue
            val packageName = child.child("packageName").getValue(String::class.java).orEmpty()
            val startedAt = (child.child("startedAt").value as? Number)?.toLong() ?: continue
            val days = (child.child("durationDays").value as? Number)?.toInt() ?: continue
            val due = startedAt + days * DAY_MS
            val installed = AppInstallStore.isInstalledAfter(applicationContext, packageName, startedAt)
            val now = System.currentTimeMillis()
            val status = when {
                !installed && now - startedAt > INSTALL_GRACE_MS -> "failed"
                installed && now >= due -> "eligible"
                else -> null
            } ?: continue
            child.ref.child("status").setValue(status)
        }
        return Result.success()
    }
}

private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (task.isSuccessful) continuation.resume(task.result)
            else continuation.resumeWithException(task.exception ?: IllegalStateException("Firebase task gagal"))
        }
    }
