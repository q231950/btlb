package dev.neoneon.btlb.feature.bookmarks.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.bookmarks.BookmarksDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** What the detail of a bookmark shows. */
sealed interface BookmarkDetailUiState {

    /** The bookmark hasn't been read yet. */
    data object Loading : BookmarkDetailUiState

    /** The bookmark isn't stored any more, for example because it was removed. */
    data object NotFound : BookmarkDetailUiState

    /**
     * The bookmark as it was saved.
     *
     * @property libraryName the name of its library, `null` until paper's list is read or if the
     * library isn't in it
     * @property showsDeleteConfirmation whether the confirmation to remove it is open
     */
    data class Loaded(
        val bookmark: Bookmark,
        val libraryName: String? = null,
        val showsDeleteConfirmation: Boolean = false,
    ) : BookmarkDetailUiState
}

/**
 * A bookmark with what was saved about it (ADR 0004), the counterpart of iOS's `BookmarkViewModel`:
 * follows the stored bookmark and removes it after a confirmation.
 *
 * @param bookmarkId the ID of the bookmark on this device
 */
class BookmarkDetailViewModel(
    private val bookmarkId: Long,
    private val bookmarkRepository: BookmarkRepository,
    private val paperGateway: PaperGateway,
) : ViewModel() {

    private val showsDeleteConfirmation = MutableStateFlow(false)
    private val libraryNames = MutableStateFlow<Map<String, String>>(emptyMap())

    val uiState: StateFlow<BookmarkDetailUiState> = combine(
        bookmarkRepository.observeBookmark(bookmarkId),
        showsDeleteConfirmation,
        libraryNames,
    ) { bookmark, showsDeleteConfirmation, libraryNames ->
        if (bookmark == null) {
            BookmarkDetailUiState.NotFound
        } else {
            BookmarkDetailUiState.Loaded(
                bookmark = bookmark,
                libraryName = libraryNames[bookmark.libraryIdentifier],
                showsDeleteConfirmation = showsDeleteConfirmation,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = BookmarkDetailUiState.Loading,
    )

    init {
        viewModelScope.launch {
            // Only for the library's name; without it the detail shows none.
            try {
                libraryNames.value = paperGateway.libraries().associate { it.identifier to it.name }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                libraryNames.value = emptyMap()
            }
        }
    }

    /** Asks whether to remove the bookmark. */
    fun onDeleteRequested() {
        showsDeleteConfirmation.value = true
    }

    /** Closes the confirmation without removing the bookmark. */
    fun onDeleteCancelled() {
        showsDeleteConfirmation.value = false
    }

    /**
     * Removes the bookmark after the confirmation. The state becomes [BookmarkDetailUiState.NotFound],
     * which the screen answers by going back.
     */
    fun onDeleteConfirmed() {
        showsDeleteConfirmation.value = false
        viewModelScope.launch {
            try {
                bookmarkRepository.remove(bookmarkId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The detail shows what is stored, so it shows that the bookmark is still there.
            }
        }
    }

    companion object {

        /** Creates the view model of the bookmark with the given ID with the app's dependencies. */
        fun factory(bookmarkId: Long, dependencies: BookmarksDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    BookmarkDetailViewModel(
                        bookmarkId = bookmarkId,
                        bookmarkRepository = dependencies.bookmarkRepository,
                        paperGateway = dependencies.paperGateway,
                    )
                }
            }
    }
}
