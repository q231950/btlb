package dev.neoneon.btlb.background

import android.app.Notification
import androidx.work.ForegroundInfo
import dev.neoneon.btlb.core.model.Reminder
import java.time.LocalDate

/**
 * A [Notifier] that records what would be posted, for tests that aren't about Android's
 * notifications.
 */
class FakeNotifier : Notifier {

    /** Whether Android allows notifications, see [Notifier.canPost] */
    var allowed = true

    val reminders = mutableListOf<Reminder>()
    val cancelledReminders = mutableListOf<String>()
    var accountsUpdated = 0
    val renewed = mutableListOf<Triple<String, String, LocalDate?>>()
    val renewalFailures = mutableListOf<Pair<String, String>>()

    override fun canPost(): Boolean = allowed

    override fun postReminder(reminder: Reminder) {
        reminders += reminder
    }

    override fun cancelReminder(item: String) {
        cancelledReminders += item
    }

    override fun postAccountsUpdated() {
        accountsUpdated++
    }

    override fun postRenewed(item: String, title: String, newDueDate: LocalDate?) {
        renewed += Triple(item, title, newDueDate)
    }

    override fun postRenewalFailed(item: String, title: String) {
        renewalFailures += item to title
    }

    @Suppress("DEPRECATION")
    override fun foregroundInfo(kind: ForegroundWork): ForegroundInfo =
        ForegroundInfo(1, Notification())
}
