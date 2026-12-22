package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.data.search.SearchStore
import dev.neoneon.btlb.core.model.SearchHistory
import dev.neoneon.btlb.core.model.SearchHistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant

/**
 * [SearchStore] in memory, for tests that aren't about DataStore.
 */
class FakeSearchStore(
    initialHistory: List<SearchHistoryEntry> = emptyList(),
    initialLibraryIdentifier: String? = null,
) : SearchStore {

    private val historyState = MutableStateFlow(initialHistory)
    private val libraryState = MutableStateFlow(initialLibraryIdentifier)

    override val history: Flow<List<SearchHistoryEntry>> = historyState

    override val libraryIdentifier: Flow<String?> = libraryState

    /** The history as stored */
    val historyValue: List<SearchHistoryEntry> get() = historyState.value

    /** The library as stored */
    val libraryValue: String? get() = libraryState.value

    override suspend fun recordSearch(term: String, resultCount: Int, at: Instant) {
        historyState.update { SearchHistory.record(it, term, resultCount, at) }
    }

    override suspend fun deleteSearch(term: String) {
        historyState.update { SearchHistory.delete(it, term) }
    }

    override suspend fun setLibraryIdentifier(identifier: String) {
        libraryState.value = identifier
    }
}
