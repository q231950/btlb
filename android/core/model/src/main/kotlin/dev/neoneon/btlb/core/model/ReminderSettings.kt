package dev.neoneon.btlb.core.model

/**
 * How BTLB reminds people of their loans and tells them about updates, the counterpart of
 * `notificationsEnabled`, `itemExpirationNotificationDaysThreshold`,
 * `accountUpdateNotificationsEnabled` and `preferredNotificationHour` in iOS's user defaults.
 *
 * @property notificationsEnabled whether BTLB posts notifications at all, on by default as on iOS.
 * Android may still not allow them (the notification permission from Android 13 on, or the app's
 * notifications switched off in the system settings); nothing is posted then either.
 * @property reminderDays on how many of the last days before a loan's due date it is reminded of,
 * from [MIN_REMINDER_DAYS] to [MAX_REMINDER_DAYS]; these are also the days "due soon" counts
 * @property accountUpdateNotifications whether a background update that changed something says so,
 * off by default as on iOS
 * @property preferredHour the hour of the day, 0 to 23, at which reminders are posted; it has no
 * setting on screen, as on iOS
 */
data class ReminderSettings(
    val notificationsEnabled: Boolean = true,
    val reminderDays: Int = DEFAULT_REMINDER_DAYS,
    val accountUpdateNotifications: Boolean = false,
    val preferredHour: Int = DEFAULT_PREFERRED_HOUR,
) {
    init {
        require(reminderDays in MIN_REMINDER_DAYS..MAX_REMINDER_DAYS) { "reminderDays $reminderDays" }
        require(preferredHour in 0..23) { "preferredHour $preferredHour" }
    }

    companion object {
        /** The fewest reminder days the settings offer, as on iOS */
        const val MIN_REMINDER_DAYS = 2

        /** The most reminder days the settings offer, as on iOS */
        const val MAX_REMINDER_DAYS = 7

        /** iOS's default */
        const val DEFAULT_REMINDER_DAYS = 3

        /** iOS's default: 6 in the morning */
        const val DEFAULT_PREFERRED_HOUR = 6
    }
}
