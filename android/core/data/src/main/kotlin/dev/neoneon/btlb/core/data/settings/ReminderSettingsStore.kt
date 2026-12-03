package dev.neoneon.btlb.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.neoneon.btlb.core.model.ReminderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The settings of reminders and notifications (ADR 0007), which Settings changes and the
 * background work, the loan detail and the list of accounts read.
 */
interface ReminderSettingsStore {

    /** The settings as they are now and whenever they change; the defaults until one is changed */
    val settings: Flow<ReminderSettings>

    suspend fun setNotificationsEnabled(enabled: Boolean)

    /** @param days from [ReminderSettings.MIN_REMINDER_DAYS] to [ReminderSettings.MAX_REMINDER_DAYS] */
    suspend fun setReminderDays(days: Int)

    suspend fun setAccountUpdateNotifications(enabled: Boolean)

    /** @param hour 0 to 23; no screen sets it, as on iOS */
    suspend fun setPreferredHour(hour: Int)
}

/**
 * [ReminderSettingsStore] in its own DataStore file, `settings.preferences_pb`, which stays on the
 * device (ADR 0010). Values out of range, which only an older or newer version could have written,
 * are brought into range when read.
 *
 * @param dataStore the file; no other code may use it
 */
class DataStoreReminderSettings(
    private val dataStore: DataStore<Preferences>,
) : ReminderSettingsStore {

    override val settings: Flow<ReminderSettings> = dataStore.data
        .map { preferences ->
            val defaults = ReminderSettings()
            ReminderSettings(
                notificationsEnabled = preferences[NOTIFICATIONS_KEY] ?: defaults.notificationsEnabled,
                reminderDays = (preferences[REMINDER_DAYS_KEY] ?: defaults.reminderDays)
                    .coerceIn(ReminderSettings.MIN_REMINDER_DAYS, ReminderSettings.MAX_REMINDER_DAYS),
                accountUpdateNotifications = preferences[ACCOUNT_UPDATES_KEY]
                    ?: defaults.accountUpdateNotifications,
                preferredHour = (preferences[PREFERRED_HOUR_KEY] ?: defaults.preferredHour)
                    .coerceIn(0, 23),
            )
        }
        .distinctUntilChanged()

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[NOTIFICATIONS_KEY] = enabled }
    }

    override suspend fun setReminderDays(days: Int) {
        require(days in ReminderSettings.MIN_REMINDER_DAYS..ReminderSettings.MAX_REMINDER_DAYS)
        dataStore.edit { it[REMINDER_DAYS_KEY] = days }
    }

    override suspend fun setAccountUpdateNotifications(enabled: Boolean) {
        dataStore.edit { it[ACCOUNT_UPDATES_KEY] = enabled }
    }

    override suspend fun setPreferredHour(hour: Int) {
        require(hour in 0..23)
        dataStore.edit { it[PREFERRED_HOUR_KEY] = hour }
    }

    companion object {

        private const val FILE_NAME = "settings"

        private val NOTIFICATIONS_KEY = booleanPreferencesKey("notifications_enabled")
        private val REMINDER_DAYS_KEY = intPreferencesKey("reminder_days")
        private val ACCOUNT_UPDATES_KEY = booleanPreferencesKey("account_update_notifications")
        private val PREFERRED_HOUR_KEY = intPreferencesKey("preferred_hour")

        /** The app's settings. Create them once per process, as DataStore allows one per file. */
        fun create(context: Context): DataStoreReminderSettings = DataStoreReminderSettings(
            PreferenceDataStoreFactory.create(
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
            ),
        )
    }
}
