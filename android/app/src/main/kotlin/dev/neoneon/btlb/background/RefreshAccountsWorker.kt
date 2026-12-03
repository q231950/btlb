package dev.neoneon.btlb.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import dev.neoneon.btlb.core.data.AccountRefreshResult
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.core.model.ReminderPlanner
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException

/**
 * Updates all active accounts in the background, the counterpart of iOS's `BGAppRefreshTask`
 * (ADR 0009): every 12 hours, and right away from a reminder's "Refresh accounts".
 *
 * A successful update is stored as the last automatic update. When it changed the loans or
 * charges and the settings allow it, a notification says so. Then the reminders of today are
 * posted with the new loans, and the daily reminders enqueued again if they drifted.
 */
class RefreshAccountsWorker(
    context: Context,
    params: WorkerParameters,
    private val dependencies: BackgroundDependencies,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = dependencies.accountRepository
        val before = repository.snapshot()

        val results: List<AccountRefreshResult> = try {
            repository.refreshActiveAccounts(UpdateTrigger.AUTOMATIC)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // For example the database; the next run tries again.
            emptyList()
        }

        val settings = dependencies.reminderSettings.settings.first()
        if (results.any { it.error == null } &&
            ReminderPlanner.notifiesAccountUpdates(settings) &&
            repository.snapshot() != before
        ) {
            dependencies.notifier.postAccountsUpdated()
        }

        dependencies.reminderPoster.post()
        dependencies.backgroundWork.scheduleReminders(settings.preferredHour)
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        dependencies.notifier.foregroundInfo(ForegroundWork.REFRESH)

    /**
     * What an update can change in the active accounts: their data, loans and charges. Loans get
     * new IDs with every update, so they are compared without them, and in any order.
     */
    private suspend fun AccountRepository.snapshot(): Map<Long, Any> =
        observeAccounts().first()
            .filter { it.isActive }
            .associate { signedIn ->
                val account = signedIn.account
                signedIn.id to (account.copy(loans = emptyList()) to account.loans.map { it.copy(id = 0) }.toSet())
            }
}
