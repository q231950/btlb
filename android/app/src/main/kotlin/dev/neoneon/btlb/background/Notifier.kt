package dev.neoneon.btlb.background

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import dev.neoneon.btlb.MainActivity
import dev.neoneon.btlb.R
import dev.neoneon.btlb.core.model.Reminder
import dev.neoneon.btlb.core.model.ReminderAction
import dev.neoneon.btlb.core.model.ReminderKind
import dev.neoneon.btlb.core.ui.formatDueDate
import java.time.LocalDate

/**
 * The notifications BTLB posts (ADR 0009). Nothing is posted while Android doesn't allow it
 * ([canPost]); whether the settings allow it is decided before.
 */
interface Notifier {

    /** Whether Android lets BTLB post notifications now, see [canPostNotifications] */
    fun canPost(): Boolean

    /** Posts a reminder of a loan, in place of an earlier reminder of the same loan. */
    fun postReminder(reminder: Reminder)

    /** Removes the reminder of the loan (`Reminder.item`), if it is shown. */
    fun cancelReminder(item: String)

    /** Says that a background update changed the accounts. */
    fun postAccountsUpdated()

    /**
     * Says that the loan (`Reminder.item`) was renewed from a notification, with its new due date
     * if it has one.
     */
    fun postRenewed(item: String, title: String, newDueDate: LocalDate?)

    /** Says that renewing the loan (`Reminder.item`) from a notification failed. */
    fun postRenewalFailed(item: String, title: String)

    /**
     * What Android 11 and earlier show while expedited work runs as a foreground service; later
     * versions run it as an expedited job and show nothing.
     */
    fun foregroundInfo(kind: ForegroundWork): ForegroundInfo
}

/** The background work that may run as a foreground service, see [Notifier.foregroundInfo] */
enum class ForegroundWork { REFRESH, RENEWAL }

/**
 * [Notifier] with Android's notifications, in three channels people can switch off one by one:
 * reminders, renewals and account updates.
 */
class AndroidNotifier(context: Context) : Notifier {

    private val context = context.applicationContext
    private val manager = NotificationManagerCompat.from(this.context)

    /**
     * Creates the channels, or updates their names to the app's language; Android keeps what
     * people changed in them. Called when the app starts.
     */
    fun createChannels() {
        manager.createNotificationChannelsCompat(
            listOf(
                channel(CHANNEL_REMINDERS, NotificationManagerCompat.IMPORTANCE_DEFAULT,
                    R.string.channel_reminders, R.string.channel_reminders_description),
                channel(CHANNEL_RENEWALS, NotificationManagerCompat.IMPORTANCE_DEFAULT,
                    R.string.channel_renewals, R.string.channel_renewals_description),
                // Passive, as on iOS
                channel(CHANNEL_ACCOUNT_UPDATES, NotificationManagerCompat.IMPORTANCE_LOW,
                    R.string.channel_account_updates, R.string.channel_account_updates_description),
            ),
        )
    }

    override fun canPost(): Boolean = context.canPostNotifications()

    override fun postReminder(reminder: Reminder) {
        val dueDate = formatDueDate(reminder.dueDate, locale())
        val text = when (reminder.kind) {
            ReminderKind.DUE_SOON -> context.getString(R.string.notification_due_soon, dueDate)
            ReminderKind.DUE_TODAY -> context.getString(
                if (reminder.actions.isNotEmpty()) {
                    R.string.notification_due_today_renewable
                } else {
                    R.string.notification_due_today_not_renewable
                },
            )
            ReminderKind.OVERDUE -> context.getString(R.string.notification_overdue, dueDate)
        }
        val builder = builder(CHANNEL_REMINDERS)
            .setContentTitle(reminder.title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        reminder.actions.forEach { action ->
            builder.addAction(0, context.getString(action.title), actionIntent(action, reminder))
        }
        notify(reminderTag(reminder.item), builder.build())
    }

    override fun cancelReminder(item: String) {
        manager.cancel(reminderTag(item), NOTIFICATION_ID)
    }

    override fun postAccountsUpdated() {
        val notification = builder(CHANNEL_ACCOUNT_UPDATES)
            .setContentTitle(context.getString(R.string.notification_accounts_updated_title))
            .setContentText(context.getString(R.string.notification_accounts_updated_text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        notify(TAG_ACCOUNTS_UPDATED, notification)
    }

    override fun postRenewed(item: String, title: String, newDueDate: LocalDate?) {
        val text = if (newDueDate != null) {
            context.getString(R.string.notification_renewed_text, title, formatDueDate(newDueDate, locale()))
        } else {
            title
        }
        val notification = builder(CHANNEL_RENEWALS)
            .setContentTitle(context.getString(R.string.notification_renewed_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        notify(renewalTag(item), notification)
    }

    override fun postRenewalFailed(item: String, title: String) {
        val text = context.getString(R.string.notification_renewal_failed_text, title)
        val notification = builder(CHANNEL_RENEWALS)
            .setContentTitle(context.getString(R.string.notification_renewal_failed_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .build()
        notify(renewalTag(item), notification)
    }

    override fun foregroundInfo(kind: ForegroundWork): ForegroundInfo {
        val (channel, text, id) = when (kind) {
            ForegroundWork.REFRESH -> Triple(CHANNEL_ACCOUNT_UPDATES, R.string.notification_refreshing, FOREGROUND_REFRESH_ID)
            ForegroundWork.RENEWAL -> Triple(CHANNEL_RENEWALS, R.string.notification_renewing, FOREGROUND_RENEWAL_ID)
        }
        val notification = builder(channel)
            .setContentTitle(context.getString(text))
            .setOngoing(true)
            .setProgress(0, 0, true)
            .build()
        return ForegroundInfo(id, notification)
    }

    private fun channel(id: String, importance: Int, @StringRes name: Int, @StringRes description: Int) =
        NotificationChannelCompat.Builder(id, importance)
            .setName(context.getString(name))
            .setDescription(context.getString(description))
            .build()

    /** A notification that opens the app when tapped and goes away then */
    private fun builder(channel: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * A button's intent, one per loan and action, so each button keeps its own loan: intents that
     * differ only in their extras would share one pending intent, so the request code tells them
     * apart.
     */
    private fun actionIntent(action: ReminderAction, reminder: Reminder): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            reminder.item.hashCode() * ReminderAction.entries.size + action.ordinal,
            NotificationActionReceiver.intent(context, action, reminder),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /**
     * Posts the notification if Android allows it: the permission is checked right here, where
     * the notification is posted (ADR 0009).
     */
    private fun notify(tag: String, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!manager.areNotificationsEnabled()) return
        try {
            manager.notify(tag, NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // The permission was revoked in between; there is nothing to show then.
        }
    }

    private fun locale() = context.resources.configuration.locales[0]

    private val ReminderAction.title: Int
        get() = when (this) {
            ReminderAction.RENEW -> R.string.notification_action_renew
            ReminderAction.TRY_TO_RENEW -> R.string.notification_action_try_to_renew
            ReminderAction.REFRESH_ACCOUNTS -> R.string.notification_action_refresh_accounts
        }

    companion object {
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_RENEWALS = "renewals"
        const val CHANNEL_ACCOUNT_UPDATES = "account_updates"

        /** Every notification is told apart by its tag; the ID is the same for all. */
        const val NOTIFICATION_ID = 1
        const val TAG_ACCOUNTS_UPDATED = "accounts-updated"
        private const val FOREGROUND_REFRESH_ID = 10
        private const val FOREGROUND_RENEWAL_ID = 11

        /** The reminders of a loan replace each other, as iOS's identifiers do for a barcode. */
        fun reminderTag(item: String) = "reminder-$item"

        /** A renewal's result stays when the loan's reminder goes. */
        fun renewalTag(item: String) = "renewal-$item"
    }
}
