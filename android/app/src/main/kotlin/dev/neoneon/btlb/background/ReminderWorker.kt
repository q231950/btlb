package dev.neoneon.btlb.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Posts the reminders of today ([ReminderPoster]): once a day at the preferred hour, and soon
 * after the loans or the settings changed (ADR 0009).
 */
class ReminderWorker(
    context: Context,
    params: WorkerParameters,
    private val dependencies: BackgroundDependencies,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        dependencies.reminderPoster.post()
        return Result.success()
    }
}
