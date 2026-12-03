package dev.neoneon.btlb.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import dev.neoneon.btlb.core.model.Reminder
import dev.neoneon.btlb.core.model.ReminderAction

/**
 * Takes the buttons of reminders, iOS's notification actions `RENEW`, `TRY_RENEW` and
 * `REFRESH_ACCOUNTS` (ADR 0009), and hands them to WorkManager as expedited work, which may
 * outlive the receiver: renewing the loan, or updating all accounts. It isn't exported; only
 * BTLB's own notifications reach it.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val work = BackgroundWork(WorkManager.getInstance(context))
        when (intent.action) {
            ACTION_RENEW, ACTION_TRY_TO_RENEW -> {
                val item = intent.getStringExtra(EXTRA_ITEM) ?: return
                work.renewFromNotification(item = item, loanId = intent.getLongExtra(EXTRA_LOAN_ID, -1))
            }
            ACTION_REFRESH_ACCOUNTS -> work.refreshFromNotification()
        }
    }

    companion object {
        const val ACTION_RENEW = "dev.neoneon.btlb.action.RENEW"
        const val ACTION_TRY_TO_RENEW = "dev.neoneon.btlb.action.TRY_TO_RENEW"
        const val ACTION_REFRESH_ACCOUNTS = "dev.neoneon.btlb.action.REFRESH_ACCOUNTS"
        /** The loan as `Reminder.item`: its barcode, which stays the same across updates */
        const val EXTRA_ITEM = "dev.neoneon.btlb.extra.ITEM"

        /** The loan's ID when the reminder was posted, for loans without barcode */
        const val EXTRA_LOAN_ID = "dev.neoneon.btlb.extra.LOAN_ID"

        /** The intent of a reminder's button */
        fun intent(context: Context, action: ReminderAction, reminder: Reminder): Intent =
            Intent(context, NotificationActionReceiver::class.java)
                .setAction(
                    when (action) {
                        ReminderAction.RENEW -> ACTION_RENEW
                        ReminderAction.TRY_TO_RENEW -> ACTION_TRY_TO_RENEW
                        ReminderAction.REFRESH_ACCOUNTS -> ACTION_REFRESH_ACCOUNTS
                    },
                )
                .putExtra(EXTRA_ITEM, reminder.item)
                .putExtra(EXTRA_LOAN_ID, reminder.loanId)
    }
}
