package dev.neoneon.btlb.core.data.updates

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant

/**
 * How accounts were updated: by people, pulling the list down or from the menu, or by the app
 * itself, at launch and (from Step 5) in the background.
 */
enum class UpdateTrigger { MANUAL, AUTOMATIC }

/**
 * When the accounts were last updated successfully, by people and by the app (ADR 0007), the
 * counterparts of `latestSuccessfulManualAccountUpdateDate` and
 * `latestSuccessfulAccountBackgroundUpdateDate` in iOS's user defaults.
 */
interface AccountUpdateDates {

    /** When people last updated the accounts successfully, `null` if they never did */
    val lastManualUpdate: Flow<Instant?>

    /** When the app last updated the accounts by itself successfully, `null` if it never did */
    val lastAutomaticUpdate: Flow<Instant?>

    /** Stores that the accounts were updated successfully at the given time. */
    suspend fun setLastUpdate(trigger: UpdateTrigger, instant: Instant)
}

/**
 * The later of the last manual and the last automatic update, `null` if there was neither, as
 * iOS's `latestSuccessfulAccountUpdateDate`
 */
suspend fun AccountUpdateDates.lastSuccessfulUpdate(): Instant? =
    listOfNotNull(lastManualUpdate.first(), lastAutomaticUpdate.first()).maxOrNull()

/**
 * [AccountUpdateDates] in their own DataStore file, `account_updates.preferences_pb`, which stays
 * on the device (ADR 0010).
 *
 * @param dataStore the file; no other code may use it
 */
class DataStoreAccountUpdateDates(
    private val dataStore: DataStore<Preferences>,
) : AccountUpdateDates {

    override val lastManualUpdate: Flow<Instant?> = instant(MANUAL_KEY)

    override val lastAutomaticUpdate: Flow<Instant?> = instant(AUTOMATIC_KEY)

    override suspend fun setLastUpdate(trigger: UpdateTrigger, instant: Instant) {
        dataStore.edit { it[key(trigger)] = instant.toEpochMilli() }
    }

    private fun instant(key: Preferences.Key<Long>): Flow<Instant?> =
        dataStore.data.map { preferences -> preferences[key]?.let(Instant::ofEpochMilli) }

    companion object {

        private const val FILE_NAME = "account_updates"

        private val MANUAL_KEY = longPreferencesKey("last_manual_update")
        private val AUTOMATIC_KEY = longPreferencesKey("last_automatic_update")

        private fun key(trigger: UpdateTrigger) = when (trigger) {
            UpdateTrigger.MANUAL -> MANUAL_KEY
            UpdateTrigger.AUTOMATIC -> AUTOMATIC_KEY
        }

        /** The dates of the app. Create them once per process, as DataStore allows one per file. */
        fun create(context: Context): DataStoreAccountUpdateDates = DataStoreAccountUpdateDates(
            PreferenceDataStoreFactory.create(
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
            ),
        )
    }
}
