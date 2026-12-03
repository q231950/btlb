package dev.neoneon.btlb.background

import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.settings.PostedReminders
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.model.Reminder
import dev.neoneon.btlb.core.model.ReminderPlanner
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/**
 * Posts what [ReminderPlanner] says is due today, the counterpart of iOS's
 * `NotificationSynchronisation`: at the preferred hour ([ReminderWorker]), after background
 * updates, and whenever the loans or the settings change. Each reminder is posted once a day;
 * reminders posted earlier today whose loan isn't due any more, because it was renewed, returned
 * or its account deleted or deactivated, are taken away, as iOS removes their notifications.
 *
 * Nothing is posted, nor counted as posted, while Android doesn't allow notifications, so the
 * reminders of the day follow once it does. With notifications off in the settings, the reminders
 * of today are taken away.
 */
class ReminderPoster(
    private val accountRepository: AccountRepository,
    private val reminderSettings: ReminderSettingsStore,
    private val postedReminders: PostedReminders,
    private val notifier: Notifier,
    private val clock: Clock,
) {

    suspend fun post() {
        val today = LocalDate.now(clock)
        val posted = postedReminders.postedOn(today)
        val settings = reminderSettings.settings.first()

        if (!settings.notificationsEnabled) {
            posted.mapNotNull { Reminder.itemOfKey(it) }.forEach(notifier::cancelReminder)
            if (posted.isNotEmpty()) postedReminders.setPosted(today, emptySet())
            return
        }
        if (!notifier.canPost()) return

        val loans = accountRepository.observeAccounts().first()
            .filter { it.isActive }
            .flatMap { it.account.loans }
        val due = ReminderPlanner.dueReminders(loans, settings, clock.instant(), clock.zone)
        val dueKeys = due.map { it.key }.toSet()
        val dueItems = due.map { it.item }.toSet()

        posted.filterNot { it in dueKeys }
            .mapNotNull { Reminder.itemOfKey(it) }
            .filterNot { it in dueItems }
            .forEach(notifier::cancelReminder)
        due.filterNot { it.key in posted }.forEach(notifier::postReminder)

        postedReminders.setPosted(today, dueKeys)
    }
}
