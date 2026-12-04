package dev.neoneon.btlb.feature.search.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.search.SearchStore
import dev.neoneon.btlb.core.model.DEFAULT_SEARCH_LIBRARY_IDENTIFIER
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.SearchHistory
import dev.neoneon.btlb.core.model.SearchHistoryEntry
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultPage
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.search.SearchDependencies
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException

/** What the search screen shows below the search bar, the counterpart of iOS's `State`. */
sealed interface SearchResultsState {

    /** Nothing was searched yet, or the library was changed: the suggestions are offered. */
    data object Idle : SearchResultsState

    /** The first page of results is loading. */
    data object Searching : SearchResultsState

    /**
     * The results found so far.
     *
     * @property libraryIdentifier the library they are from, which a result's details are loaded
     * from
     * @property resultCount how many hits the library says there are in all
     * @property isLoadingMore whether the next page is loading
     * @property loadMoreFailed whether loading the next page failed, which a retry can fix
     */
    data class Loaded(
        val text: String,
        val libraryIdentifier: String,
        val results: List<SearchResult>,
        val resultCount: Int,
        val canLoadMore: Boolean,
        val isLoadingMore: Boolean = false,
        val loadMoreFailed: Boolean = false,
    ) : SearchResultsState

    /** The search failed; the screen says why in general terms. */
    data class Failed(val error: LibraryError) : SearchResultsState
}

/**
 * What the search screen shows.
 *
 * @property query what is in the search field
 * @property libraries the libraries that can be searched, by name; empty until paper's list is read
 * @property library the library searches are made in, `null` until paper's list is read
 * @property suggestions the recent searches that contain [query], newest first
 * @property hasHistory whether any search is remembered, which tells the welcome hint from an empty
 * list of suggestions
 */
data class SearchUiState(
    val query: String = "",
    val libraries: List<Library> = emptyList(),
    val library: Library? = null,
    val suggestions: List<SearchHistoryEntry> = emptyList(),
    val hasHistory: Boolean = false,
    val results: SearchResultsState = SearchResultsState.Idle,
)

/** paper's list of libraries, of which search uses those that can be searched */
private sealed interface Libraries {
    data object Loading : Libraries
    data class Loaded(val searchable: List<Library>) : Libraries
    data class Failed(val error: LibraryError) : Libraries
}

/**
 * Catalogue search (ADR 0004), the counterpart of iOS's `SearchSectionViewModel`: searches the
 * chosen library, loads the next page as the end of the list comes near, remembers searches and
 * the library (ADR 0010), and walks through [SearchResultsState].
 *
 * Only the last search counts: starting another one, or changing the library, ends the one that
 * is running. Searches are recorded in the history when they succeed, as on iOS.
 */
class SearchViewModel(
    private val paperGateway: PaperGateway,
    private val searchStore: SearchStore,
    private val clock: Clock,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val results = MutableStateFlow<SearchResultsState>(SearchResultsState.Idle)
    private val libraries = MutableStateFlow<Libraries>(Libraries.Loading)

    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var lastPage: SearchResultPage? = null

    val uiState: StateFlow<SearchUiState> = combine(
        query,
        results,
        libraries,
        searchStore.history,
        searchStore.libraryIdentifier,
    ) { query, results, libraries, history, chosenIdentifier ->
        val searchable = (libraries as? Libraries.Loaded)?.searchable.orEmpty()
        SearchUiState(
            query = query,
            libraries = searchable,
            library = chooseLibrary(searchable, chosenIdentifier),
            suggestions = SearchHistory.suggestions(history, query),
            hasHistory = history.isNotEmpty(),
            results = results,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = SearchUiState(),
    )

    init {
        viewModelScope.launch {
            libraries.value = try {
                Libraries.Loaded(
                    paperGateway.libraries()
                        .filter { it.enabledForSearch }
                        .sortedBy { it.name.lowercase() },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: LibraryException) {
                Libraries.Failed(e.error)
            } catch (e: Exception) {
                Libraries.Failed(LibraryError.Unknown(details = e.toString()))
            }
        }
    }

    /** The text of the search field changed. */
    fun onQueryChange(text: String) {
        query.value = text
    }

    /** Searches for what is in the search field. */
    fun onSearch() = search(query.value)

    /**
     * Searches for [text], which also fills the search field: a suggestion that was chosen, or the
     * query of a `btlb://search?query=...` link. Blank texts aren't searched.
     */
    fun search(text: String) {
        val term = text.trim()
        if (term.isEmpty()) return

        query.value = term
        loadMoreJob?.cancel()
        searchJob?.cancel()
        results.value = SearchResultsState.Searching
        searchJob = viewModelScope.launch { runSearch(term) }
    }

    private suspend fun runSearch(term: String) {
        val loaded = libraries.first { it !is Libraries.Loading }
        val library = chooseLibrary(
            (loaded as? Libraries.Loaded)?.searchable.orEmpty(),
            searchStore.libraryIdentifier.first(),
        )
        if (library == null) {
            // paper's list couldn't be read, or no library in it can be searched
            results.value = SearchResultsState.Failed(
                (loaded as? Libraries.Failed)?.error ?: LibraryError.NotSupported,
            )
            return
        }

        results.value = try {
            val page = paperGateway.search(library.identifier, term, nextPageUrl = null)
            lastPage = page
            recordSearch(term, page.resultCount)
            SearchResultsState.Loaded(
                text = term,
                libraryIdentifier = library.identifier,
                results = page.results,
                resultCount = page.resultCount,
                canLoadMore = page.canLoadMore(shown = page.results.size),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: LibraryException) {
            SearchResultsState.Failed(e.error)
        } catch (e: Exception) {
            SearchResultsState.Failed(LibraryError.Unknown(details = e.toString()))
        }
    }

    /** The history is a nicety; a search that worked shows its results whether it was recorded. */
    private suspend fun recordSearch(term: String, resultCount: Int) {
        try {
            searchStore.recordSearch(term, resultCount, clock.instant())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // not recorded
        }
    }

    /**
     * The end of the results is near: loads the next page, if there is one and none is loading.
     * Also the retry of a page that failed.
     */
    fun onLoadMore() {
        val current = results.value as? SearchResultsState.Loaded ?: return
        val page = lastPage ?: return
        val nextPageUrl = page.nextPageUrl ?: return
        if (!current.canLoadMore || current.isLoadingMore) return

        results.value = current.copy(isLoadingMore = true, loadMoreFailed = false)
        loadMoreJob = viewModelScope.launch {
            try {
                val next = paperGateway.search(current.libraryIdentifier, current.text, nextPageUrl)
                lastPage = next
                results.update { latest ->
                    if (latest is SearchResultsState.Loaded && latest.text == current.text) {
                        val shown = latest.results + next.results
                        latest.copy(
                            results = shown,
                            resultCount = next.resultCount,
                            canLoadMore = next.canLoadMore(shown = shown.size),
                            isLoadingMore = false,
                        )
                    } else {
                        latest
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The results so far stay; the screen offers to try again.
                results.update { latest ->
                    if (latest is SearchResultsState.Loaded) {
                        latest.copy(isLoadingMore = false, loadMoreFailed = true)
                    } else {
                        latest
                    }
                }
            }
        }
    }

    /**
     * Chooses the library to search in, and searches it again for the same text if results of
     * another library are shown, so results never belong to another library than the one named.
     */
    fun onLibrarySelected(library: Library) {
        viewModelScope.launch {
            searchStore.setLibraryIdentifier(library.identifier)
            val shown = results.value
            if (shown is SearchResultsState.Loaded && shown.libraryIdentifier != library.identifier) {
                search(shown.text)
            } else if (shown is SearchResultsState.Failed) {
                search(query.value)
            }
        }
    }

    /** Forgets a recent search. */
    fun onDeleteSuggestion(entry: SearchHistoryEntry) {
        viewModelScope.launch { searchStore.deleteSearch(entry.term) }
    }

    /** Goes back from the results to the suggestions, as iOS does when the last search is deleted. */
    fun onClearResults() {
        loadMoreJob?.cancel()
        searchJob?.cancel()
        results.value = SearchResultsState.Idle
    }

    private fun SearchResultPage.canLoadMore(shown: Int): Boolean =
        nextPageUrl != null && shown < resultCount

    companion object {

        /**
         * The library searches are made in: the one people chose, if it can be searched, otherwise
         * [DEFAULT_SEARCH_LIBRARY_IDENTIFIER], otherwise the first one. `null` without libraries.
         */
        internal fun chooseLibrary(searchable: List<Library>, chosenIdentifier: String?): Library? =
            searchable.firstOrNull { it.identifier == chosenIdentifier }
                ?: searchable.firstOrNull { it.identifier == DEFAULT_SEARCH_LIBRARY_IDENTIFIER }
                ?: searchable.firstOrNull()

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: SearchDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SearchViewModel(
                    paperGateway = dependencies.paperGateway,
                    searchStore = dependencies.searchStore,
                    clock = dependencies.clock,
                )
            }
        }
    }
}
