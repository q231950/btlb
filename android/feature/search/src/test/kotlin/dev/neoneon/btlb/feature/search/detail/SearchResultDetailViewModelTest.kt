package dev.neoneon.btlb.feature.search.detail

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.Availability
import dev.neoneon.btlb.core.model.AvailabilityState
import dev.neoneon.btlb.core.model.AvailabilityStatus
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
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
 * [SearchResultDetailViewModel] with the fake gateway and an in-memory database for the bookmarks:
 * loading, availability, errors, retry, bookmarking.
 */
@RunWith(AndroidJUnit4::class)
class SearchResultDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val gateway = FakePaperGateway()
    private val result = TestData.searchResult()

    private lateinit var database: BtlbDatabase
    private lateinit var bookmarks: BookmarkRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        bookmarks = BookmarkRepository(database.bookmarkDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun TestScope.viewModel(
        result: SearchResult = this@SearchResultDetailViewModelTest.result,
    ): SearchResultDetailViewModel {
        val viewModel = SearchResultDetailViewModel(result, "BERLIN", gateway, bookmarks)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun loadsTheDetailsOfTheResult() = runTest {
        val detail = TestData.searchResultDetail(
            availabilities = listOf(
                Availability("Freihand", AvailabilityState.AVAILABLE),
                Availability("Magazin", AvailabilityState.NOT_AVAILABLE),
            ),
            status = AvailabilityStatus.SOME_AVAILABLE,
        )
        gateway.addSearchResultDetail("BERLIN", result.detailUrl!!, detail)

        val state = viewModel().uiState.first { it.detail != null }

        assertEquals(detail, state.detail)
        assertEquals(result, state.result)
        assertEquals(false, state.isLoading)
        assertNull(state.error)
        assertEquals(listOf("BERLIN" to result.detailUrl), gateway.detailCalls)
    }

    @Test
    fun aResultWithoutAnAddressHasNoDetailsToLoad() = runTest {
        val withoutUrl = TestData.searchResult(detailUrl = null)

        val state = viewModel(withoutUrl).uiState.first()

        assertEquals(false, state.isLoading)
        assertNull(state.detail)
        assertNull(state.error)
        assertEquals(emptyList<Pair<String, String>>(), gateway.detailCalls)
    }

    @Test
    fun aFailureSaysWhyAndLoadingAgainWorks() = runTest {
        val detail = TestData.searchResultDetail()
        gateway.addSearchResultDetail("BERLIN", result.detailUrl!!, detail)
        gateway.searchError = LibraryError.LibraryUnavailable
        val viewModel = viewModel()

        val failed = viewModel.uiState.first { it.error != null }

        assertEquals(LibraryError.LibraryUnavailable, failed.error)
        assertNull(failed.detail)
        assertEquals(false, failed.isLoading)

        gateway.searchError = null
        viewModel.onRetry()

        val loaded = viewModel.uiState.first { it.detail != null }
        assertEquals(detail, loaded.detail)
        assertNull(loaded.error)
    }

    @Test
    fun aLibraryThatCantBeSearchedIsNotSupported() = runTest {
        gateway.knownLibraries = emptyList()

        val state = viewModel().uiState.first { it.error != null }

        assertEquals(LibraryError.NotSupported, state.error)
    }

    @Test
    fun theStateKnowsTheNameOfTheLibraryToNameTheCatalogueInAnExport() = runTest {
        gateway.addSearchResultDetail("BERLIN", result.detailUrl!!, TestData.searchResultDetail())

        val state = viewModel().uiState.first { it.detail != null && it.libraryName != null }

        assertEquals("Berlin", state.libraryName)
    }

    // Bookmarks

    @Test
    fun bookmarkingTheResultKeepsTheCataloguesEntriesAndTogglingAgainRemovesTheBookmark() = runTest {
        val detail = TestData.searchResultDetail(entries = listOf(CatalogEntry("Verlag", "Insel")))
        gateway.addSearchResultDetail("BERLIN", result.detailUrl!!, detail)
        val viewModel = viewModel()
        assertFalse(viewModel.uiState.first { it.detail != null }.isBookmarked)

        viewModel.onToggleBookmark()

        assertTrue(viewModel.uiState.first { it.isBookmarked }.isBookmarked)
        val bookmark = bookmarks.observeBookmarks().first().single()
        assertEquals("Effi Briest", bookmark.title)
        assertEquals("Fontane, Theodor", bookmark.author)
        assertEquals(result.number, bookmark.identifier)
        assertEquals("BERLIN", bookmark.libraryIdentifier)
        assertEquals(listOf(CatalogEntry("Verlag", "Insel")), bookmark.infos)
        assertEquals(BookmarkSource.SEARCH_RESULT, bookmark.source)

        viewModel.onToggleBookmark()

        assertFalse(viewModel.uiState.first { !it.isBookmarked }.isBookmarked)
        assertTrue(bookmarks.observeBookmarks().first().isEmpty())
    }

    @Test
    fun aResultWhoseDetailsFailedToLoadIsBookmarkedWithWhatTheListKnew() = runTest {
        gateway.searchError = LibraryError.LibraryUnavailable
        val viewModel = viewModel()
        viewModel.uiState.first { it.error != null }

        viewModel.onToggleBookmark()

        viewModel.uiState.first { it.isBookmarked }
        val bookmark = bookmarks.observeBookmarks().first().single()
        assertEquals("Effi Briest", bookmark.title)
        assertEquals(emptyList<CatalogEntry>(), bookmark.infos)
    }

    @Test
    fun aResultThatWasBookmarkedBeforeShowsAsBookmarked() = runTest {
        bookmarks.toggle(BookmarkDraft.fromSearchResult(result, "BERLIN", detail = null))

        val state = viewModel().uiState.first { it.isBookmarked }

        assertTrue(state.isBookmarked)
    }

    @Test
    fun theSameNumberAtAnotherLibraryIsNotTheSameBookmark() = runTest {
        bookmarks.toggle(BookmarkDraft.fromSearchResult(result, "HAMBURGPUBLIC", detail = null))
        gateway.addSearchResultDetail("BERLIN", result.detailUrl!!, TestData.searchResultDetail())

        val state = viewModel().uiState.first { it.detail != null }

        assertFalse(state.isBookmarked)
    }
}
