package dev.neoneon.btlb.feature.bookmarks.list

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [BookmarkListViewModel] with an in-memory database (ADR 0013): the list, its filter, and removing
 * a bookmark after its confirmation.
 */
@RunWith(AndroidJUnit4::class)
class BookmarkListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: BtlbDatabase
    private lateinit var repository: BookmarkRepository
    private val gateway = FakePaperGateway()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        repository = BookmarkRepository(database.bookmarkDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun draft(
        identifier: String,
        title: String,
        author: String? = null,
        shelfMark: String? = null,
        libraryIdentifier: String = "BERLIN",
    ) = BookmarkDraft(
        identifier = identifier,
        libraryIdentifier = libraryIdentifier,
        title = title,
        author = author,
        barcode = null,
        isbn = null,
        shelfMark = shelfMark,
        imageUrl = null,
        source = BookmarkSource.SEARCH_RESULT,
        infos = emptyList(),
    )

    /** The view model, with its state collected as a screen would */
    private fun TestScope.viewModel(): BookmarkListViewModel {
        val viewModel = BookmarkListViewModel(repository, gateway)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun BookmarkListViewModel.state(
        predicate: (BookmarkListUiState) -> Boolean = { !it.isLoading },
    ): BookmarkListUiState = uiState.first(predicate)

    @Test
    fun withoutBookmarksTheListIsEmptyAndSaysSo() = runTest {
        val state = viewModel().state()

        assertFalse(state.hasBookmarks)
        assertTrue(state.bookmarks.isEmpty())
    }

    @Test
    fun theBookmarksAreSortedByAuthorThenTitleAndTheLibrariesAreNamed() = runTest {
        repository.add(draft("1", "Faust", author = "Goethe"))
        repository.add(draft("2", "Effi Briest", author = "Fontane"))
        repository.add(draft("3", "Anonym"))

        val state = viewModel().state { it.libraryNames.isNotEmpty() && it.hasBookmarks }

        assertEquals(listOf("Anonym", "Effi Briest", "Faust"), state.bookmarks.map { it.title })
        assertEquals("Berlin", state.libraryNames["BERLIN"])
    }

    @Test
    fun theFilterLooksUpEveryWordInTitleAuthorAndShelfMark() = runTest {
        repository.add(draft("1", "Faust", author = "Goethe", shelfMark = "DE 1 GOE"))
        repository.add(draft("2", "Effi Briest", author = "Fontane", shelfMark = "DE 5 FON"))
        val viewModel = viewModel()
        viewModel.state { it.bookmarks.size == 2 }

        viewModel.onQueryChange("fontane briest")
        assertEquals(listOf("Effi Briest"), viewModel.state { it.query == "fontane briest" }.bookmarks.map { it.title })

        viewModel.onQueryChange("de 1")
        assertEquals(listOf("Faust"), viewModel.state { it.query == "de 1" }.bookmarks.map { it.title })

        viewModel.onQueryChange("")
        assertEquals(2, viewModel.state { it.query.isEmpty() }.bookmarks.size)
    }

    @Test
    fun aFilterThatMatchesNothingStillKnowsThereAreBookmarks() = runTest {
        repository.add(draft("1", "Faust", author = "Goethe"))
        val viewModel = viewModel()
        viewModel.state { it.hasBookmarks }

        viewModel.onQueryChange("zzzz")

        val state = viewModel.state { it.query == "zzzz" }
        assertTrue(state.bookmarks.isEmpty())
        assertTrue(state.hasBookmarks)
    }

    @Test
    fun aBookmarkIsOnlyRemovedAfterItsConfirmation() = runTest {
        val id = repository.add(draft("1", "Faust", author = "Goethe"))
        val viewModel = viewModel()
        val bookmark = viewModel.state { it.hasBookmarks }.bookmarks.single()

        viewModel.onDeleteRequested(bookmark)

        assertEquals(bookmark, viewModel.state { it.pendingDeletion != null }.pendingDeletion)
        assertEquals(1, repository.observeBookmarks().first().size)

        viewModel.onDeleteConfirmed()

        val state = viewModel.state { !it.hasBookmarks }
        assertNull(state.pendingDeletion)
        assertNull(repository.observeBookmark(id).first())
    }

    @Test
    fun cancellingTheConfirmationKeepsTheBookmark() = runTest {
        repository.add(draft("1", "Faust", author = "Goethe"))
        val viewModel = viewModel()
        viewModel.onDeleteRequested(viewModel.state { it.hasBookmarks }.bookmarks.single())
        viewModel.state { it.pendingDeletion != null }

        viewModel.onDeleteCancelled()

        assertNull(viewModel.state { it.pendingDeletion == null }.pendingDeletion)
        assertEquals(1, repository.observeBookmarks().first().size)
    }

    @Test
    fun confirmingWithoutAskingRemovesNothing() = runTest {
        repository.add(draft("1", "Faust", author = "Goethe"))
        val viewModel = viewModel()
        viewModel.state { it.hasBookmarks }

        viewModel.onDeleteConfirmed()

        assertEquals(1, repository.observeBookmarks().first().size)
    }
}
