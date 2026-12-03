package dev.neoneon.btlb.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** What a reminder is about, the counterparts of iOS's `NotificationType` cases for loans */
enum class ReminderKind {
    /** One of the last reminder days before the due date (`expirationReminder`) */
    DUE_SOON,

    /** The due date is today (`expiresToday`). */
    DUE_TODAY,

    /** The due date has passed; reminded every day (`expired`). */
    OVERDUE,
}

/** The buttons of a reminder, iOS's notification actions `RENEW`, `TRY_RENEW` and `REFRESH_ACCOUNTS` */
enum class ReminderAction { RENEW, TRY_TO_RENEW, REFRESH_ACCOUNTS }

/**
 * A reminder to post about a loan.
 *
 * @property loanId the ID of the loan on this device when the reminder was planned; it changes
 * when the account is updated, so the reminder is known by [item]
 * @property barcode the loan's barcode, which identifies it within its account across updates
 * @property actions the notification's buttons, in order
 */
data class Reminder(
    val loanId: Long,
    val barcode: String,
    val title: String,
    val dueDate: LocalDate,
    val kind: ReminderKind,
    val actions: List<ReminderAction>,
) {
    /**
     * The loan the reminder is about, across updates of its account: its barcode, as iOS's
     * notification identifiers have it, or its ID if the library sent no barcode
     */
    val item: String get() = barcode.ifBlank { "#$loanId" }

    /**
     * Tells this reminder apart from every other reminder of the same day, so it is posted once a
     * day however often the planner runs: the kind, the loan and its due date, which a renewal
     * changes. The parts are separated by `|`, see [itemOfKey].
     */
    val key: String get() = "${kind.name.lowercase()}|$item|$dueDate"

    companion object {
        /** The [item] of a reminder's [key], `null` if it isn't one */
        fun itemOfKey(key: String): String? =
            key.substringAfter('|', "").substringBeforeLast('|', "").ifEmpty { null }
    }
}

/**
 * The next reminder of a loan, which the loan detail tells about, like `ExpirationNotificationView`
 * on iOS.
 *
 * @property at when it is posted, at the preferred hour of its day; for a loan due today it may be
 * earlier today, as that reminder is posted as soon as the app can
 */
data class NextReminder(val at: ZonedDateTime, val kind: ReminderKind)

/**
 * When loans are reminded of: the rules of iOS's `NotificationSynchronisation` and
 * `NotificationType`, without the notifications themselves (ADR 0009).
 *
 * iOS schedules a calendar notification per reminder. Android posts every reminder of a day at
 * once, at the preferred hour (by `ReminderWorker`), and again after updates and changed settings,
 * so a loan due today is still reminded of when the preferred hour has passed, like iOS's
 * five-minute fallback. For a loan due on day D with N reminder days, that is:
 *
 * - [ReminderKind.DUE_SOON] on each of the days D - N to D - 1, with "Renew" if it can be renewed;
 * - [ReminderKind.DUE_TODAY] on D, with "Refresh accounts" and "Try to renew" if it can be renewed;
 * - [ReminderKind.OVERDUE] on every day after D, without buttons, as on iOS.
 *
 * Nothing is reminded of when notifications are off, nor loans without a due date.
 */
object ReminderPlanner {

    /**
     * The reminders to post today: none before the preferred hour, every one of today after it,
     * the loans due soonest first.
     *
     * @param loans the loans of the active accounts
     * @param now the moment it is now
     * @param zone the time zone of the phone, which says which day it is and when the hour is
     */
    fun dueReminders(
        loans: List<Loan>,
        settings: ReminderSettings,
        now: Instant,
        zone: ZoneId,
    ): List<Reminder> {
        if (!settings.notificationsEnabled) return emptyList()

        val today = now.atZone(zone).toLocalDate()
        if (now.isBefore(postingTime(today, settings, zone).toInstant())) return emptyList()

        return loans
            .mapNotNull { loan ->
                val dueDate = loan.dueDate ?: return@mapNotNull null
                val kind = kindOn(today, dueDate, settings.reminderDays) ?: return@mapNotNull null
                Reminder(
                    loanId = loan.id,
                    barcode = loan.barcode,
                    title = loan.title,
                    dueDate = dueDate,
                    kind = kind,
                    actions = actions(kind, loan.canRenew),
                )
            }
            .sortedWith(compareBy<Reminder> { it.dueDate }.thenBy { it.title })
    }

    /**
     * The next reminder of the loan, `null` if there is none: notifications are off or the loan
     * has no due date.
     */
    fun nextReminder(
        loan: Loan,
        settings: ReminderSettings,
        now: Instant,
        zone: ZoneId,
    ): NextReminder? {
        if (!settings.notificationsEnabled) return null
        val dueDate = loan.dueDate ?: return null
        val nowAtZone = now.atZone(zone)
        val today = nowAtZone.toLocalDate()

        if (dueDate == today) {
            return NextReminder(postingTime(today, settings, zone), ReminderKind.DUE_TODAY)
        }

        // From the first reminder day on, every day has a reminder: at most two days to look at.
        var day = maxOf(today, dueDate.minusDays(settings.reminderDays.toLong()))
        while (true) {
            val at = postingTime(day, settings, zone)
            val kind = kindOn(day, dueDate, settings.reminderDays)
            if (kind != null && !at.isBefore(nowAtZone)) return NextReminder(at, kind)
            day = day.plusDays(1)
        }
    }

    /**
     * Whether a background update that changed something says so, iOS's
     * `shouldTriggerNotification` for `accountUpdate`: only with notifications and account update
     * notifications both on.
     */
    fun notifiesAccountUpdates(settings: ReminderSettings): Boolean =
        settings.notificationsEnabled && settings.accountUpdateNotifications

    /**
     * Whether renewing from a notification tells how it went, iOS's `shouldTriggerNotification`
     * for `renewalSuccess` and `renewalFailure`: whenever notifications are on.
     */
    fun notifiesRenewals(settings: ReminderSettings): Boolean = settings.notificationsEnabled

    /** The preferred hour on the day, later if a daylight saving change skips it */
    private fun postingTime(day: LocalDate, settings: ReminderSettings, zone: ZoneId): ZonedDateTime =
        ZonedDateTime.of(day, LocalTime.of(settings.preferredHour, 0), zone)

    private fun kindOn(day: LocalDate, dueDate: LocalDate, reminderDays: Int): ReminderKind? {
        val daysLeft = ChronoUnit.DAYS.between(day, dueDate)
        return when {
            daysLeft < 0 -> ReminderKind.OVERDUE
            daysLeft == 0L -> ReminderKind.DUE_TODAY
            daysLeft <= reminderDays -> ReminderKind.DUE_SOON
            else -> null
        }
    }

    /** The categories of iOS: `ITEM_EXPIRATION_RENEWABLE`, `ITEM_EXPIRES_TODAY`, none otherwise */
    private fun actions(kind: ReminderKind, canRenew: Boolean): List<ReminderAction> = when {
        !canRenew -> emptyList()
        kind == ReminderKind.DUE_SOON -> listOf(ReminderAction.RENEW)
        kind == ReminderKind.DUE_TODAY ->
            listOf(ReminderAction.REFRESH_ACCOUNTS, ReminderAction.TRY_TO_RENEW)
        else -> emptyList()
    }
}
