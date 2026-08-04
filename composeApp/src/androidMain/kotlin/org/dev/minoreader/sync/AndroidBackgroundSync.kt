package org.dev.minoreader.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.koin.core.context.GlobalContext

/** Enqueues a one-shot WorkManager job that syncs once connectivity is available (Android). */
class AndroidBackgroundSync(private val context: Context) : BackgroundSync {
    override fun enqueue() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private companion object {
        const val WORK_NAME = "minoreader-sync"
    }
}

/** Runs a full sync in the background; retries (with backoff) if it fails. */
class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val service = GlobalContext.getOrNull()?.get<SyncService>() ?: return Result.success()
        return when (service.syncNow()) {
            is SyncOutcome.Failed -> Result.retry()
            else -> Result.success()
        }
    }
}
