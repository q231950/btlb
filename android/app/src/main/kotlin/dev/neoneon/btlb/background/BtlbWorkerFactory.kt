package dev.neoneon.btlb.background

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/**
 * Creates BTLB's workers with the app's dependencies (ADR 0004), as WorkManager can only create
 * workers with a context and their parameters by itself. Other workers, for example of libraries,
 * are left to WorkManager.
 */
class BtlbWorkerFactory(
    private val dependencies: BackgroundDependencies,
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        RefreshAccountsWorker::class.java.name ->
            RefreshAccountsWorker(appContext, workerParameters, dependencies)
        ReminderWorker::class.java.name ->
            ReminderWorker(appContext, workerParameters, dependencies)
        RenewLoanWorker::class.java.name ->
            RenewLoanWorker(appContext, workerParameters, dependencies)
        else -> null
    }
}
