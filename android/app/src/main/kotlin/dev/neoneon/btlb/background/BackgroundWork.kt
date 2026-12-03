package dev.neoneon.btlb.background

import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import androidx.work.workDataOf
import dev.neoneon.btlb.core.model.BackgroundSchedule
import dev.neoneon.btlb.core.model.ScheduledRun
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Enqueues BTLB's background work with WorkManager (ADR 0009):
 *
 * - [RefreshAccountsWorker] every 12 hours with a network connection, aimed at an hour before the
 *   preferred reminder hour and 12 hours later ([BackgroundSchedule.refreshHours]);
 * - [ReminderWorker] once a day at the preferred hour;
 * - the reminders again soon, after the loans or the settings changed;
 * - renewing a loan and updating the accounts from a notification's buttons, as expedited work.
 *
 * No exact alarms: WorkManager may run the work later than aimed, especially in Doze. The periodic
 * work is enqueued again with a new delay when it has drifted or the preferred hour changed
 * ([BackgroundSchedule.shouldReanchor]).
 */
class BackgroundWork(
    private val workManager: WorkManager,
    private val clock: Clock = Clock.systemDefaultZone(),
) {

    /** Enqueues the periodic work that isn't enqueued yet, or has drifted. */
    suspend fun schedule(preferredHour: Int) {
        scheduleRefresh(preferredHour)
        scheduleReminders(preferredHour)
    }

    /** Enqueues the update of the accounts unless it is enqueued on time for [preferredHour]. */
    suspend fun scheduleRefresh(preferredHour: Int) {
        schedulePeriodic(
            name = REFRESH_WORK,
            worker = RefreshAccountsWorker::class.java,
            interval = BackgroundSchedule.REFRESH_INTERVAL,
            hours = BackgroundSchedule.refreshHours(preferredHour),
            preferredHour = preferredHour,
            constraints = networkConstraints,
        )
    }

    /** Enqueues the daily reminders unless they are enqueued on time for [preferredHour]. */
    suspend fun scheduleReminders(preferredHour: Int) {
        schedulePeriodic(
            name = REMINDER_WORK,
            worker = ReminderWorker::class.java,
            interval = BackgroundSchedule.REMINDER_INTERVAL,
            hours = BackgroundSchedule.reminderHours(preferredHour),
            preferredHour = preferredHour,
            constraints = Constraints.NONE,
        )
    }

    /**
     * Posts the reminders of today again soon, after the loans or the settings changed, so a loan
     * due today is still reminded of when the preferred hour has passed, like iOS's five-minute
     * fallback. A run that is already going finishes first.
     */
    fun postRemindersSoon() {
        workManager.enqueueUniqueWork(
            REMINDERS_NOW_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<ReminderWorker>().build(),
        )
    }

    /**
     * Renews a loan from a reminder's "Renew" or "Try to renew"
     *
     * @param item the loan as `Reminder.item`
     * @param loanId the loan's ID when the reminder was posted
     */
    fun renewFromNotification(item: String, loanId: Long) {
        workManager.enqueueUniqueWork(
            renewWorkName(item),
            ExistingWorkPolicy.KEEP,
            expedited<RenewLoanWorker>()
                .setInputData(
                    workDataOf(RenewLoanWorker.KEY_ITEM to item, RenewLoanWorker.KEY_LOAN_ID to loanId),
                )
                .build(),
        )
    }

    /** Updates all active accounts, from a reminder's "Refresh accounts" */
    fun refreshFromNotification() {
        workManager.enqueueUniqueWork(
            REFRESH_NOW_WORK,
            ExistingWorkPolicy.KEEP,
            expedited<RefreshAccountsWorker>().build(),
        )
    }

    private inline fun <reified W : ListenableWorker> expedited(): OneTimeWorkRequest.Builder =
        OneTimeWorkRequestBuilder<W>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(networkConstraints)

    private suspend fun schedulePeriodic(
        name: String,
        worker: Class<out ListenableWorker>,
        interval: Duration,
        hours: List<Int>,
        preferredHour: Int,
        constraints: Constraints,
    ) {
        val infos = workManager.getWorkInfosForUniqueWorkFlow(name).first()
        // A run that is going has no next run yet; it is looked at the next time.
        if (infos.any { it.state == WorkInfo.State.RUNNING }) return

        val scheduled = infos.firstOrNull { it.state == WorkInfo.State.ENQUEUED }?.let { info ->
            ScheduledRun(
                nextRun = Instant.ofEpochMilli(info.nextScheduleTimeMillis),
                preferredHour = info.tags.firstNotNullOfOrNull(::hourOfTag) ?: -1,
            )
        }
        val zone = clock.zone
        if (!BackgroundSchedule.shouldReanchor(scheduled, preferredHour, hours, zone)) return

        val delay = BackgroundSchedule.delayUntilNext(hours, clock.instant(), zone)
        val request = PeriodicWorkRequest.Builder(worker, interval.toMillis(), TimeUnit.MILLISECONDS)
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .addTag(hourTag(preferredHour))
            .build()
        workManager.enqueueUniquePeriodicWork(
            name,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request,
        ).await()
    }

    companion object {
        const val REFRESH_WORK = "refresh-accounts"
        const val REMINDER_WORK = "reminders"
        const val REMINDERS_NOW_WORK = "reminders-now"
        const val REFRESH_NOW_WORK = "refresh-accounts-now"

        fun renewWorkName(item: String) = "renew-loan-$item"

        private const val HOUR_TAG_PREFIX = "preferred-hour:"

        /** The tag that says which preferred hour periodic work was scheduled for */
        fun hourTag(hour: Int) = "$HOUR_TAG_PREFIX$hour"

        private fun hourOfTag(tag: String): Int? =
            tag.takeIf { it.startsWith(HOUR_TAG_PREFIX) }?.removePrefix(HOUR_TAG_PREFIX)?.toIntOrNull()

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
    }
}
