package dev.neoneon.btlb.core.data.search

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.neoneon.btlb.core.model.SearchHistory
import dev.neoneon.btlb.core.model.SearchHistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant

/**
 * What search remembers: the library searches are made in, and the recent searches (the counterparts
 * of iOS's `search_Library` user default and `SearchHistoryController`). Both stay on the device
 * (ADR 0010); iOS keeps the history in iCloud, which the Android app doesn't have.
 */
interface SearchStore {

    /** The recent searches, newest first, at most [SearchHistory.MAX_ENTRIES] */
    val history: Flow<List<SearchHistoryEntry>>

    /** The identifier of the library people chose to search in, `null` if they never chose one */
    val libraryIdentifier: Flow<String?>

    /** Remembers a search that was made, see [SearchHistory.record]. */
    suspend fun recordSearch(term: String, resultCount: Int, at: Instant)

    /** Forgets the search for [term]. */
    suspend fun deleteSearch(term: String)

    /** Remembers the library to search in. */
    suspend fun setLibraryIdentifier(identifier: String)
}

/**
 * [SearchStore] in its own DataStore file, `search.preferences_pb`. The history is one JSON array
 * of searches, as it is only ever read and written as a whole.
 *
 * @param dataStore the file; no other code may use it
 */
class DataStoreSearchStore(
    private val dataStore: DataStore<Preferences>,
) : SearchStore {

    override val history: Flow<List<SearchHistoryEntry>> = dataStore.data
        .map { preferences -> historyFromJson(preferences[HISTORY_KEY]) }
        .distinctUntilChanged()

    override val libraryIdentifier: Flow<String?> = dataStore.data
        .map { preferences -> preferences[LIBRARY_KEY]?.takeIf { it.isNotBlank() } }
        .distinctUntilChanged()

    override suspend fun recordSearch(term: String, resultCount: Int, at: Instant) {
        dataStore.edit { preferences ->
            val recorded = SearchHistory.record(
                history = historyFromJson(preferences[HISTORY_KEY]),
                term = term,
                resultCount = resultCount,
                now = at,
            )
            preferences[HISTORY_KEY] = historyToJson(recorded)
        }
    }

    override suspend fun deleteSearch(term: String) {
        dataStore.edit { preferences ->
            preferences[HISTORY_KEY] =
                historyToJson(SearchHistory.delete(historyFromJson(preferences[HISTORY_KEY]), term))
        }
    }

    override suspend fun setLibraryIdentifier(identifier: String) {
        dataStore.edit { it[LIBRARY_KEY] = identifier }
    }

    companion object {

        private const val FILE_NAME = "search"

        private val HISTORY_KEY = stringPreferencesKey("history")
        private val LIBRARY_KEY = stringPreferencesKey("library_identifier")

        /** The app's search settings. Create them once per process, as DataStore allows one per file. */
        fun create(context: Context): DataStoreSearchStore = DataStoreSearchStore(
            PreferenceDataStoreFactory.create(
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
            ),
        )

        internal fun historyToJson(history: List<SearchHistoryEntry>): String {
            val array = JSONArray()
            history.forEach { entry ->
                array.put(
                    JSONObject()
                        .put("term", entry.term)
                        .put("at", entry.searchedAt.toEpochMilli())
                        .put("count", entry.resultCount),
                )
            }
            return array.toString()
        }

        /**
         * The history stored in [json]. What can't be read is left out rather than failing the
         * search screen.
         */
        internal fun historyFromJson(json: String?): List<SearchHistoryEntry> {
            if (json.isNullOrEmpty()) return emptyList()

            return try {
                val array = JSONArray(json)
                (0 until array.length()).mapNotNull { index ->
                    val entry = array.optJSONObject(index) ?: return@mapNotNull null
                    val term = entry.optString("term")
                    if (term.isEmpty()) return@mapNotNull null
                    SearchHistoryEntry(
                        term = term,
                        searchedAt = Instant.ofEpochMilli(entry.optLong("at")),
                        resultCount = entry.optInt("count"),
                    )
                }.take(SearchHistory.MAX_ENTRIES)
            } catch (e: JSONException) {
                emptyList()
            }
        }
    }
}
