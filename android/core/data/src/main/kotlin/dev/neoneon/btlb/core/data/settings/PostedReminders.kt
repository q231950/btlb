package dev.neoneon.btlb.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * The reminders posted today, by their keys (`Reminder.key`), so that the reminders of a day are
 * posted once, however often they are planned: at the preferred hour, after every update and
 * after settings change. Only one day is kept.
 */
interface PostedReminders {

    /** The keys of the reminders posted on [day], empty for any other day than the last one stored */
    suspend fun postedOn(day: LocalDate): Set<String>

    /** Stores that exactly the reminders with these keys are posted on [day]; other days are forgotten. */
    suspend fun setPosted(day: LocalDate, keys: Set<String>)
}

/**
 * [PostedReminders] in their own DataStore file, `posted_reminders.preferences_pb`, which stays on
 * the device (ADR 0010).
 *
 * @param dataStore the file; no other code may use it
 */
class DataStorePostedReminders(
    private val dataStore: DataStore<Preferences>,
) : PostedReminders {

    override suspend fun postedOn(day: LocalDate): Set<String> {
        val preferences = dataStore.data.first()
        return if (preferences[DAY_KEY] == day.toEpochDay()) preferences[KEYS_KEY].orEmpty() else emptySet()
    }

    override suspend fun setPosted(day: LocalDate, keys: Set<String>) {
        dataStore.edit {
            it[DAY_KEY] = day.toEpochDay()
            it[KEYS_KEY] = keys
        }
    }

    companion object {

        private const val FILE_NAME = "posted_reminders"

        private val DAY_KEY = longPreferencesKey("day")
        private val KEYS_KEY = stringSetPreferencesKey("keys")

        /** The app's record. Create it once per process, as DataStore allows one per file. */
        fun create(context: Context): DataStorePostedReminders = DataStorePostedReminders(
            PreferenceDataStoreFactory.create(
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
            ),
        )
    }
}
