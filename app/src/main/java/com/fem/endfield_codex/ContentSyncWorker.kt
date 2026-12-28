package com.fem.endfield_codex

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Background periodic sync for online content (news, videos, gallery).
 * Scheduled through WorkManager with a network constraint so it never runs offline,
 * and skipped entirely when the user selects "Manual only" in Settings.
 */
class ContentSyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        return try {
            val prefs = ctx.prefs.data.first()
            val hours = refreshHoursOf(prefs)
            if (hours <= 0) return Result.success()
            if (!NetworkMonitor.isOnline(ctx)) return Result.success()
            val store = ContentStore(ctx)
            store.syncIfDue(hours, trigger = "workmanager")
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}

object SyncScheduler {
    const val WORK_NAME = "endfield_codex_content_sync"
    const val TAG = "content_sync"

    /** Applies the configured interval: 0 = manual only (cancels background work), otherwise unique periodic work. */
    fun apply(context: Context, refreshHours: Int) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (refreshHours <= 0) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequest.Builder(
            ContentSyncWorker::class.java,
            refreshHours.toLong(), TimeUnit.HOURS,
            15, TimeUnit.MINUTES
        )
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
