package dev.neoneon.btlb.feature.bookmarks.detail

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.filterIsInstance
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
 * [BookmarkDetailViewModel] with an in-memory database (ADR 0013): the saved bookmark, and removing
 * it after its confirmation.
 */
@RunWith(AndroidJUnit4::class)
class BookmarkDetailViewModelTest {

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

    private suspend fun saveBookmark(): Long = repository.add(
        BookmarkDraft(
            identifier = "T1",
            libraryIdentifier = "BERLIN",
            title = "Effi Briest",
            author = "Theodor Fontane",
            barcode = null,
            isbn = "T1",
            shelfMark = "DE 5 FON",
            imageUrl = null,
            source = BookmarkSource.SEARCH_RESULT,
            infos = listOf(CatalogEntry("Verlag", "Insel")),
        ),
    )

    private fun TestScope.viewModel(bookmarkId: Long): BookmarkDetailViewModel {
        val viewModel = BookmarkDetailViewModel(bookmarkId, repository, gateway)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun BookmarkDetailViewModel.loaded(
        predicate: (BookmarkDetailUiState.Loaded) -> Boolean = { true },
    ): BookmarkDetailUiState.Loaded =
        uiState.filterIsInstance<BookmarkDetailUiState.Loaded>().first(predicate)

    @Test
    fun showsTheBookmarkAsItWasSavedWithItsLibrary() = runTest {
        val id = saveBookmark()

        val state = viewModel(id).loaded { it.libraryName != null }

        assertEquals("Effi Briest", state.bookmark.title)
        assertEquals(listOf(CatalogEntry("Verlag", "Insel")), state.bookmark.infos)
        assertEquals("Berlin", state.libraryName)
        assertFalse(state.showsDeleteConfirmation)
    }

    @Test
    fun aBookmarkThatIsntThereIsNotFound() = runTest {
        val state = viewModel(bookmarkId = 12345).uiState.first { it != BookmarkDetailUiState.Loading }

        assertEquals(BookmarkDetailUiState.NotFound, state)
    }

    @Test
    fun removingAsksFirstAndThenTheBookmarkIsGone() = runTest {
        val id = saveBookmark()
        val viewModel = viewModel(id)
        viewModel.loaded()

        viewModel.onDeleteRequested()

        assertTrue(viewModel.loaded { it.showsDeleteConfirmation }.showsDeleteConfirmation)
        assertEquals(1, repository.observeBookmarks().first().size)

        viewModel.onDeleteConfirmed()

        assertEquals(BookmarkDetailUiState.NotFound, viewModel.uiState.first { it == BookmarkDetailUiState.NotFound })
        assertNull(repository.observeBookmark(id).first())
    }

    @Test
    fun cancellingTheConfirmationKeepsTheBookmark() = runTest {
        val id = saveBookmark()
        val viewModel = viewModel(id)
        viewModel.loaded()
        viewModel.onDeleteRequested()
        viewModel.loaded { it.showsDeleteConfirmation }

        viewModel.onDeleteCancelled()

        assertFalse(viewModel.loaded { !it.showsDeleteConfirmation }.showsDeleteConfirmation)
        assertEquals(1, repository.observeBookmarks().first().size)
    }
}
