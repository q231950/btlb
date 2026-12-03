package dev.neoneon.btlb.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import dev.neoneon.btlb.core.model.ReminderPlanner
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException

/**
 * Renews a loan from a reminder's "Renew" or "Try to renew", as iOS's notification actions do
 * (ADR 0009). The loan is found by its barcode, as on iOS, since an update since the reminder gave
 * it a new ID. The reminder goes away; another notification says how the renewal went, when the
 * settings allow it, and the reminders of today follow the loan's new due date.
 */
class RenewLoanWorker(
    context: Context,
    params: WorkerParameters,
    private val dependencies: BackgroundDependencies,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val item = inputData.getString(KEY_ITEM) ?: return Result.failure()
        val repository = dependencies.accountRepository
        val notifier = dependencies.notifier
        notifier.cancelReminder(item)

        // "#42" is a loan without barcode, known by its ID only (Reminder.item)
        val loanId = if (item.startsWith("#")) {
            inputData.getLong(KEY_LOAN_ID, -1).takeIf { it >= 0 }
        } else {
            repository.activeLoanId(barcode = item)
        }
        val loan = loanId?.let { repository.observeLoan(it).first() }
        val notifies = ReminderPlanner.notifiesRenewals(dependencies.reminderSettings.settings.first())

        if (loanId != null && loan != null) {
            try {
                val renewed = repository.renew(loanId)
                if (notifies) notifier.postRenewed(item, renewed.title, renewed.dueDate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (notifies) notifier.postRenewalFailed(item, loan.title)
            }
        }
        // A loan that is gone, returned or in a deactivated account, has nothing to renew.

        dependencies.reminderPoster.post()
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        dependencies.notifier.foregroundInfo(ForegroundWork.RENEWAL)

    companion object {
        /** The loan to renew as `Reminder.item`, in the work's input */
        const val KEY_ITEM = "item"

        /** The loan's ID when the reminder was posted, for loans without barcode */
        const val KEY_LOAN_ID = "loan_id"
    }
}
