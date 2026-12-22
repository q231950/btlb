package dev.neoneon.btlb.feature.bookmarks.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.model.BookmarkFilter
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.bookmarks.BookmarksDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * What the list of bookmarks shows.
 *
 * @property isLoading whether the stored bookmarks haven't been read yet
 * @property query what is typed in the filter
 * @property bookmarks the bookmarks that match [query], by author and title as iOS sorts them
 * @property hasBookmarks whether there is any bookmark at all, which tells "no bookmarks yet" from
 * "none matches the filter"
 * @property libraryNames the names of the libraries by their identifiers, empty until paper's list
 * is read
 * @property pendingDeletion the bookmark whose removal is waiting for its confirmation
 */
data class BookmarkListUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val bookmarks: List<Bookmark> = emptyList(),
    val hasBookmarks: Boolean = false,
    val libraryNames: Map<String, String> = emptyMap(),
    val pendingDeletion: Bookmark? = null,
)

/**
 * The bookmarks (ADR 0004), the counterpart of iOS's `BookmarkListViewModel` and its filter: follows
 * the stored bookmarks, filters them as iOS does ([BookmarkFilter]) and removes a bookmark after its
 * confirmation.
 */
class BookmarkListViewModel(
    private val bookmarkRepository: BookmarkRepository,
    private val paperGateway: PaperGateway,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val pendingDeletion = MutableStateFlow<Bookmark?>(null)
    private val libraryNames = MutableStateFlow<Map<String, String>>(emptyMap())

    val uiState: StateFlow<BookmarkListUiState> = combine(
        bookmarkRepository.observeBookmarks(),
        query,
        pendingDeletion,
        libraryNames,
    ) { bookmarks, query, pendingDeletion, libraryNames ->
        BookmarkListUiState(
            isLoading = false,
            query = query,
            bookmarks = BookmarkFilter.filter(bookmarks, query),
            hasBookmarks = bookmarks.isNotEmpty(),
            libraryNames = libraryNames,
            // Gone if it was removed meanwhile
            pendingDeletion = pendingDeletion?.takeIf { pending -> bookmarks.any { it.id == pending.id } },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = BookmarkListUiState(),
    )

    init {
        viewModelScope.launch {
            // Only for the libraries' names; without them the rows show none.
            try {
                libraryNames.value = paperGateway.libraries().associate { it.identifier to it.name }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                libraryNames.value = emptyMap()
            }
        }
    }

    /** The text of the filter changed. */
    fun onQueryChange(text: String) {
        query.value = text
    }

    /** Asks to remove the bookmark, which needs a confirmation (swipe or action of its row). */
    fun onDeleteRequested(bookmark: Bookmark) {
        pendingDeletion.value = bookmark
    }

    /** Closes the confirmation without removing the bookmark. */
    fun onDeleteCancelled() {
        pendingDeletion.value = null
    }

    /** Removes the bookmark the confirmation was about. */
    fun onDeleteConfirmed() {
        val bookmark = pendingDeletion.getAndUpdate { null } ?: return

        viewModelScope.launch {
            try {
                bookmarkRepository.remove(bookmark.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The list shows what is stored, so it shows that the bookmark is still there.
            }
        }
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: BookmarksDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                BookmarkListViewModel(
                    bookmarkRepository = dependencies.bookmarkRepository,
                    paperGateway = dependencies.paperGateway,
                )
            }
        }
    }
}
