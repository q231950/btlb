package dev.neoneon.btlb.feature.search.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultDetail
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.search.SearchDependencies
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * What the detail of a search result shows. The result from the list is shown at once; the
 * catalogue's details follow.
 *
 * @property result what the list knew: title, author, cover
 * @property detail what the catalogue says about the item, `null` while it loads, if it failed or
 * if the result has no address to load them from
 * @property isLoading whether the details are loading
 * @property error why loading the details failed
 * @property isBookmarked whether the result is bookmarked at its library
 * @property libraryName the name of the library the result is from, `null` until paper's list is
 * read or if the library isn't in it
 */
data class SearchResultDetailUiState(
    val result: SearchResult,
    val detail: SearchResultDetail? = null,
    val isLoading: Boolean = false,
    val error: LibraryError? = null,
    val isBookmarked: Boolean = false,
    val libraryName: String? = null,
)

/**
 * The details of a search result (ADR 0004), the counterpart of iOS's `SearchResultInfoViewModel`:
 * loads them from the library's catalogue, with the availability summed up. The result can be
 * bookmarked with what is known of it, and the bookmark removed again (Step 7), and exported once
 * its details are loaded (Step 8).
 *
 * @param libraryIdentifier the library the result is from
 */
class SearchResultDetailViewModel(
    private val result: SearchResult,
    private val libraryIdentifier: String,
    private val paperGateway: PaperGateway,
    private val bookmarks: BookmarkRepository,
) : ViewModel() {

    /** What loading the details has made of the screen; the bookmark is added to it below */
    private val _uiState = MutableStateFlow(
        SearchResultDetailUiState(result = result, isLoading = result.detailUrl != null),
    )

    private val libraryName = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SearchResultDetailUiState> = combine(
        _uiState,
        bookmarks.observeIsBookmarked(libraryIdentifier, BookmarkDraft.identifierOf(result.number, result.title)),
        libraryName,
    ) { state, isBookmarked, libraryName -> state.copy(isBookmarked = isBookmarked, libraryName = libraryName) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = _uiState.value,
        )

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            // Only for the library's name, which names the catalogue in an export
            libraryName.value = try {
                paperGateway.libraries().firstOrNull { it.identifier == libraryIdentifier }?.name
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }

    /** Loads the details again, after they failed to load. */
    fun onRetry() {
        if (_uiState.value.isLoading) return
        load()
    }

    /**
     * Bookmarks the result with what is known of it, the details if they are loaded, or removes its
     * bookmark if it has one.
     */
    fun onToggleBookmark() {
        val draft = BookmarkDraft.fromSearchResult(result, libraryIdentifier, _uiState.value.detail)

        viewModelScope.launch {
            try {
                bookmarks.toggle(draft)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The bookmark button shows what is stored, so it shows that nothing changed.
            }
        }
    }

    private fun load() {
        val detailUrl = result.detailUrl ?: return

        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = try {
                val detail = paperGateway.searchResultDetail(libraryIdentifier, detailUrl)
                SearchResultDetailUiState(result = result, detail = detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: LibraryException) {
                SearchResultDetailUiState(result = result, error = e.error)
            } catch (e: Exception) {
                SearchResultDetailUiState(result = result, error = LibraryError.Unknown(details = e.toString()))
            }
        }
    }

    companion object {

        /** Creates the view model of a result with the app's dependencies (ADR 0004). */
        fun factory(
            result: SearchResult,
            libraryIdentifier: String,
            dependencies: SearchDependencies,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SearchResultDetailViewModel(
                    result = result,
                    libraryIdentifier = libraryIdentifier,
                    paperGateway = dependencies.paperGateway,
                    bookmarks = dependencies.bookmarkRepository,
                )
            }
        }
    }
}
