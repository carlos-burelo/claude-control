package dev.claudecontrol.companion.wear

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.claudecontrol.companion.data.UsageRepository
import java.util.concurrent.TimeUnit

/** Refresco periódico en segundo plano para mantener actualizado al reloj. */
class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = UsageRepository.get(applicationContext)
        if (!repository.hasSession()) return Result.success()
        val outcome = repository.sync(force = false)
        return if (outcome.ok || outcome.code == "reauth_required" || outcome.code == "no_session") {
            Result.success()
        } else {
            Result.retry()
        }
    }
}

fun schedulePeriodicSync(context: Context) {
    runCatching {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            repeatInterval = 30,
            repeatIntervalTimeUnit = TimeUnit.MINUTES,
            flexTimeInterval = 10,
            flexTimeIntervalUnit = TimeUnit.MINUTES,
        )
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork("claude_usage_sync", ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
