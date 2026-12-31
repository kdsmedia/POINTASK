package com.altomedia.pointask

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Task as GmsTask
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object BotAutoScheduler {
    private const val WORK = "pointask-bot-auto"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<BotAutoWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

class BotAutoWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (FirebaseAuth.getInstance().currentUser == null) return Result.success()
        val db = FirebaseDatabase.getInstance()
        val settingsSnap = runCatching { db.getReference("botSettings").get().awaitBotTask() }.getOrNull()
            ?: return Result.retry()
        val settings = BotSettings(
            requestsPerMinute = ((settingsSnap.child("requestsPerMinute").value as? Number)?.toInt() ?: 10).coerceIn(1, 60),
            requestsPerDay = ((settingsSnap.child("requestsPerDay").value as? Number)?.toInt() ?: 200).coerceIn(1, 5000),
            activityDelaySeconds = ((settingsSnap.child("activityDelaySeconds").value as? Number)?.toInt() ?: 60).coerceIn(5, 3600),
            maxActiveBots = ((settingsSnap.child("maxActiveBots").value as? Number)?.toInt() ?: 5).coerceIn(1, 100),
            maxTokensPerRequest = ((settingsSnap.child("maxTokensPerRequest").value as? Number)?.toInt() ?: 512).coerceIn(64, 4096),
            autoRun = settingsSnap.child("autoRun").value != false,
            stopped = settingsSnap.child("stopped").value == true,
        )
        if (!settings.autoRun || settings.stopped) return Result.success()

        val botsSnap = runCatching { db.getReference("botUsers").get().awaitBotTask() }.getOrNull()
            ?: return Result.retry()
        val globalSnap = runCatching { db.getReference("botGlobalPermissions").get().awaitBotTask() }.getOrNull()
            ?: return Result.retry()
        val permissionSnap = runCatching { db.getReference("botActivityPermissions").get().awaitBotTask() }.getOrNull()
            ?: return Result.retry()
        val geminiSnap = runCatching { db.getReference("geminiSettings/current").get().awaitBotTask() }.getOrNull()
            ?: return Result.retry()

        val global = if (globalSnap.exists()) globalSnap.toBotPermissions() else BotPermissions()
        val permissions = permissionSnap.children.mapNotNull { child ->
            val id = child.key ?: return@mapNotNull null
            id to child.toBotPermissions()
        }.toMap()
        val gemini = GeminiStatus(
            configured = geminiSnap.child("configured").value == true,
            model = geminiSnap.child("model").getValue(String::class.java).orEmpty().ifBlank { DEFAULT_GEMINI_MODEL },
        )
        val bots = botsSnap.children.mapNotNull { child ->
            child.toBotUser().takeIf { it.id.isNotBlank() }
        }

        val candidates = bots.filter { bot ->
            val effective = effectivePermissions(global, permissions[bot.id])
            bot.active && bot.activityStatus != "paused" && bot.activityStatus != "active" &&
                botActivityKeys.any { (key, _) -> effective.allowed(key) }
        }.shuffled().take(settings.maxActiveBots)

        for (bot in candidates) {
            val effective = effectivePermissions(global, permissions[bot.id])
            val activity = botActivityKeys
                .filter { (key, _) -> effective.allowed(key) }
                .randomOrNull()
                ?.first
                ?: continue
            val failed = try {
                suspendCancellableCoroutine<Map<String, Any?>> { continuation ->
                    runBotActivityDirect(bot, activity, effective, settings, gemini) { result ->
                        result.fold(
                            onSuccess = { continuation.resume(it) },
                            onFailure = { continuation.resumeWithException(it) },
                        )
                    }
                }
                false
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                true
            }
            if (failed) break
        }
        return Result.success()
    }
}

private suspend fun <T> GmsTask<T>.awaitBotTask(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) continuation.resume(task.result)
        else continuation.resumeWithException(task.exception ?: IllegalStateException("Firebase task gagal"))
    }
}
