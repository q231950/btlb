package dev.neoneon.btlb.feature.search.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultDetail
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.search.SearchDependencies
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 */
data class SearchResultDetailUiState(
    val result: SearchResult,
    val detail: SearchResultDetail? = null,
    val isLoading: Boolean = false,
    val error: LibraryError? = null,
)

/**
 * The details of a search result (ADR 0004), the counterpart of iOS's `SearchResultInfoViewModel`:
 * loads them from the library's catalogue, with the availability summed up.
 *
 * @param libraryIdentifier the library the result is from
 */
class SearchResultDetailViewModel(
    private val result: SearchResult,
    private val libraryIdentifier: String,
    private val paperGateway: PaperGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SearchResultDetailUiState(result = result, isLoading = result.detailUrl != null),
    )
    val uiState: StateFlow<SearchResultDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    /** Loads the details again, after they failed to load. */
    fun onRetry() {
        if (_uiState.value.isLoading) return
        load()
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
                )
            }
        }
    }
}
