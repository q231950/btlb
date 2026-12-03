package dev.neoneon.btlb.core.data.review

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.neoneon.btlb.core.model.AppReviewCounts
import kotlinx.coroutines.flow.first
import java.time.Instant

/**
 * The counts the request for a rating depends on ([dev.neoneon.btlb.core.model.AppReviewRule]),
 * like iOS's `AppReviewService` keeps them in its user defaults.
 */
interface AppReviewStore {

    suspend fun counts(): AppReviewCounts

    /** Counts a successful renewal. */
    suspend fun recordRenewal()

    /** Counts a launch of the app. */
    suspend fun recordLaunch()

    /** Stores that a rating was asked for at [instant] and starts the counts again. */
    suspend fun recordRequest(instant: Instant)
}

/**
 * [AppReviewStore] in its own DataStore file, `app_review.preferences_pb`, which stays on the device
 * (ADR 0010).
 *
 * @param dataStore the file; no other code may use it
 */
class DataStoreAppReviewStore(
    private val dataStore: DataStore<Preferences>,
) : AppReviewStore {

    override suspend fun counts(): AppReviewCounts {
        val preferences = dataStore.data.first()
        return AppReviewCounts(
            renewals = preferences[RENEWALS_KEY] ?: 0,
            launches = preferences[LAUNCHES_KEY] ?: 0,
            lastRequest = preferences[LAST_REQUEST_KEY]?.let(Instant::ofEpochMilli),
        )
    }

    override suspend fun recordRenewal() {
        dataStore.edit { it[RENEWALS_KEY] = (it[RENEWALS_KEY] ?: 0) + 1 }
    }

    override suspend fun recordLaunch() {
        dataStore.edit { it[LAUNCHES_KEY] = (it[LAUNCHES_KEY] ?: 0) + 1 }
    }

    override suspend fun recordRequest(instant: Instant) {
        dataStore.edit {
            it[RENEWALS_KEY] = 0
            it[LAUNCHES_KEY] = 0
            it[LAST_REQUEST_KEY] = instant.toEpochMilli()
        }
    }

    companion object {

        private const val FILE_NAME = "app_review"

        private val RENEWALS_KEY = intPreferencesKey("renewals")
        private val LAUNCHES_KEY = intPreferencesKey("launches")
        private val LAST_REQUEST_KEY = longPreferencesKey("last_request")

        /** The app's counts. Create them once per process, as DataStore allows one per file. */
        fun create(context: Context): DataStoreAppReviewStore = DataStoreAppReviewStore(
            PreferenceDataStoreFactory.create(
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
            ),
        )
    }
}
