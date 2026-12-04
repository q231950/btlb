package dev.neoneon.btlb.feature.search.search

import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.SearchHistoryEntry
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.FakeSearchStore
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * [SearchViewModel] with the fake gateway and store: libraries, searching, paging, errors,
 * history.
 */
class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    /** A library that can be signed in to but not searched */
    private val zittau = Library("ZITTAU", "Zittau", "Hochschulbibliothek", enabledForLogin = true, enabledForSearch = false)

    private val gateway = FakePaperGateway(knownLibraries = TestData.libraries + zittau)
    private val store = FakeSearchStore()

    /** The view model, with its state collected as a screen would */
    private fun TestScope.viewModel(): SearchViewModel {
        val viewModel = SearchViewModel(gateway, store, clock)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun SearchViewModel.state(
        predicate: (SearchUiState) -> Boolean = { true },
    ): SearchUiState = uiState.first(predicate)

    private suspend fun SearchViewModel.loaded(
        predicate: (SearchResultsState.Loaded) -> Boolean = { true },
    ): SearchResultsState.Loaded =
        uiState.map { it.results }.filterIsInstance<SearchResultsState.Loaded>().first(predicate)

    // Libraries

    @Test
    fun offersTheLibrariesThatCanBeSearchedByName() = runTest {
        val viewModel = viewModel()

        val state = viewModel.state { it.libraries.isNotEmpty() }

        assertEquals(listOf("Berlin", "Hamburg", "K10plus"), state.libraries.map { it.name })
    }

    @Test
    fun searchesInBerlinUntilAnotherLibraryIsChosen() = runTest {
        val viewModel = viewModel()
        assertEquals("BERLIN", viewModel.state { it.library != null }.library?.identifier)

        viewModel.onLibrarySelected(TestData.hamburg)

        assertEquals("HAMBURGPUBLIC", viewModel.state { it.library?.identifier == "HAMBURGPUBLIC" }.library?.identifier)
        assertEquals("HAMBURGPUBLIC", store.libraryValue)
    }

    @Test
    fun aChosenLibraryThatCantBeSearchedAnyMoreFallsBackToBerlin() = runTest {
        store.setLibraryIdentifier("ZITTAU")
        val viewModel = viewModel()

        assertEquals("BERLIN", viewModel.state { it.library != null }.library?.identifier)
    }

    // Searching

    @Test
    fun withoutASearchTheSuggestionsAreShown() = runTest {
        val viewModel = viewModel()

        val state = viewModel.state()

        assertEquals(SearchResultsState.Idle, state.results)
        assertTrue(state.suggestions.isEmpty())
        assertEquals(false, state.hasHistory)
    }

    @Test
    fun searchingShowsTheFirstPageAndRemembersTheSearch() = runTest {
        gateway.addSearchResults("BERLIN", "effi briest", TestData.searchResults(3))
        val viewModel = viewModel()

        viewModel.onQueryChange("effi briest")
        viewModel.onSearch()

        val loaded = viewModel.loaded()
        assertEquals("effi briest", loaded.text)
        assertEquals("BERLIN", loaded.libraryIdentifier)
        assertEquals(listOf("Book 1", "Book 2", "Book 3"), loaded.results.map { it.title })
        assertEquals(3, loaded.resultCount)
        assertEquals(false, loaded.canLoadMore)
        assertEquals(listOf(SearchHistoryEntry("effi briest", now, 3)), store.historyValue)
        assertEquals(listOf(FakePaperGateway.SearchCall("BERLIN", "effi briest", null)), gateway.searchCalls)
    }

    @Test
    fun whileSearchingTheStateSaysSo() = runTest {
        val gate = CompletableDeferred<Unit>()
        gateway.searchGate = gate
        gateway.addSearchResults("BERLIN", "faust", TestData.searchResults(1))
        val viewModel = viewModel()

        viewModel.search("faust")

        assertEquals(SearchResultsState.Searching, viewModel.state().results)
        gate.complete(Unit)
        assertEquals(1, viewModel.loaded().results.size)
    }

    @Test
    fun aSearchWithoutHitsIsLoadedWithNoResultsAndStillRemembered() = runTest {
        val viewModel = viewModel()

        viewModel.search("zzzz")

        val loaded = viewModel.loaded()
        assertTrue(loaded.results.isEmpty())
        assertEquals(0, loaded.resultCount)
        assertEquals(listOf("zzzz"), store.historyValue.map { it.term })
    }

    @Test
    fun blankTextIsNotSearched() = runTest {
        val viewModel = viewModel()

        viewModel.onQueryChange("   ")
        viewModel.onSearch()

        assertEquals(SearchResultsState.Idle, viewModel.state().results)
        assertTrue(gateway.searchCalls.isEmpty())
    }

    @Test
    fun theSearchedTextIsTrimmedAndFillsTheSearchField() = runTest {
        val viewModel = viewModel()

        viewModel.search("  faust ")

        assertEquals("faust", viewModel.state { it.results is SearchResultsState.Loaded }.query)
        assertEquals("faust", gateway.searchCalls.single().text)
    }

    @Test
    fun searchingAgainReplacesTheResults() = runTest {
        gateway.addSearchResults("BERLIN", "faust", TestData.searchResults(2))
        gateway.addSearchResults("BERLIN", "effi briest", TestData.searchResults(4))
        val viewModel = viewModel()

        viewModel.search("faust")
        viewModel.loaded { it.text == "faust" }
        viewModel.search("effi briest")

        val loaded = viewModel.loaded { it.text == "effi briest" }
        assertEquals(4, loaded.results.size)
        assertEquals(listOf("effi briest", "faust"), store.historyValue.map { it.term })
    }

    // Paging

    @Test
    fun theNextPageIsAddedToTheResults() = runTest {
        gateway.addSearchResults("BERLIN", "book", TestData.searchResults(12), pageSize = 5)
        val viewModel = viewModel()
        viewModel.search("book")
        val first = viewModel.loaded()
        assertEquals(5, first.results.size)
        assertEquals(12, first.resultCount)
        assertTrue(first.canLoadMore)

        viewModel.onLoadMore()
        val second = viewModel.loaded { it.results.size == 10 }
        assertTrue(second.canLoadMore)

        viewModel.onLoadMore()
        val third = viewModel.loaded { it.results.size == 12 }

        assertEquals((1..12).map { "Book $it" }, third.results.map { it.title })
        assertEquals(false, third.canLoadMore)
        assertEquals(
            listOf(null, FakePaperGateway.pageUrl(5), FakePaperGateway.pageUrl(10)),
            gateway.searchCalls.map { it.nextPageUrl },
        )
        // Only the search is remembered, not each page
        assertEquals(1, store.historyValue.size)
    }

    @Test
    fun nothingLoadsWhenThereAreNoMoreResults() = runTest {
        gateway.addSearchResults("BERLIN", "book", TestData.searchResults(3))
        val viewModel = viewModel()
        viewModel.search("book")
        viewModel.loaded()

        viewModel.onLoadMore()

        assertEquals(1, gateway.searchCalls.size)
    }

    @Test
    fun aPageThatFailsLeavesTheResultsAndCanBeTriedAgain() = runTest {
        gateway.addSearchResults("BERLIN", "book", TestData.searchResults(8), pageSize = 5)
        gateway.pageErrors[FakePaperGateway.pageUrl(5)] = LibraryError.Network(details = "offline")
        val viewModel = viewModel()
        viewModel.search("book")
        viewModel.loaded()

        viewModel.onLoadMore()

        val failed = viewModel.loaded { it.loadMoreFailed }
        assertEquals(5, failed.results.size)
        assertEquals(false, failed.isLoadingMore)

        gateway.pageErrors.clear()
        viewModel.onLoadMore()

        val retried = viewModel.loaded { it.results.size == 8 }
        assertEquals(false, retried.loadMoreFailed)
        assertEquals(false, retried.canLoadMore)
    }

    @Test
    fun aPageIsNotLoadedTwiceAtOnce() = runTest {
        gateway.addSearchResults("BERLIN", "book", TestData.searchResults(12), pageSize = 5)
        val viewModel = viewModel()
        viewModel.search("book")
        viewModel.loaded()
        val gate = CompletableDeferred<Unit>()
        gateway.searchGate = gate

        viewModel.onLoadMore()
        viewModel.onLoadMore()
        gate.complete(Unit)

        viewModel.loaded { it.results.size == 10 }
        assertEquals(2, gateway.searchCalls.size)
    }

    // Errors

    @Test
    fun aFailedSearchSaysWhyAndIsNotRemembered() = runTest {
        gateway.searchError = LibraryError.Network(details = "offline")
        val viewModel = viewModel()

        viewModel.search("faust")

        val failed = viewModel.state { it.results is SearchResultsState.Failed }.results
        assertEquals(SearchResultsState.Failed(LibraryError.Network(details = "offline")), failed)
        assertTrue(store.historyValue.isEmpty())
    }

    @Test
    fun aLibraryPaperCantSearchIsNotSupported() = runTest {
        gateway.knownLibraries = TestData.libraries.map { it.copy(enabledForSearch = false) }
        val viewModel = viewModel()

        viewModel.search("faust")

        assertEquals(
            SearchResultsState.Failed(LibraryError.NotSupported),
            viewModel.state { it.results is SearchResultsState.Failed }.results,
        )
        assertTrue(gateway.searchCalls.isEmpty())
    }

    @Test
    fun withoutPapersListASearchFailsWithTheListsError() = runTest {
        gateway.librariesError = IllegalStateException("no list")
        val viewModel = viewModel()

        viewModel.search("faust")

        val failed = viewModel.state { it.results is SearchResultsState.Failed }.results
        assertTrue((failed as SearchResultsState.Failed).error is LibraryError.Unknown)
        assertNull(viewModel.state().library)
    }

    @Test
    fun searchingAgainAfterAFailureWorks() = runTest {
        gateway.addSearchResults("BERLIN", "faust", TestData.searchResults(1))
        gateway.searchError = LibraryError.LibraryUnavailable
        val viewModel = viewModel()
        viewModel.search("faust")
        viewModel.state { it.results is SearchResultsState.Failed }

        gateway.searchError = null
        viewModel.onSearch()

        assertEquals(1, viewModel.loaded().results.size)
    }

    // Changing the library

    @Test
    fun changingTheLibraryAfterASearchSearchesTheNewLibraryForTheSameText() = runTest {
        gateway.addSearchResults("BERLIN", "faust", TestData.searchResults(2))
        gateway.addSearchResults("HAMBURGPUBLIC", "faust", TestData.searchResults(5))
        val viewModel = viewModel()
        viewModel.search("faust")
        assertEquals("BERLIN", viewModel.loaded().libraryIdentifier)

        viewModel.onLibrarySelected(TestData.hamburg)

        val loaded = viewModel.loaded { it.libraryIdentifier == "HAMBURGPUBLIC" }
        assertEquals(5, loaded.results.size)
    }

    @Test
    fun changingTheLibraryWithoutResultsSearchesNothing() = runTest {
        val viewModel = viewModel()

        viewModel.onLibrarySelected(TestData.hamburg)

        viewModel.state { it.library?.identifier == "HAMBURGPUBLIC" }
        assertTrue(gateway.searchCalls.isEmpty())
    }

    // History

    @Test
    fun suggestionsAreTheRecentSearchesThatContainWhatIsTyped() = runTest {
        store.recordSearch("faust", 10, now)
        store.recordSearch("effi briest", 20, now)
        store.recordSearch("der process", 30, now)
        val viewModel = viewModel()

        assertEquals(
            listOf("der process", "effi briest", "faust"),
            viewModel.state { it.hasHistory }.suggestions.map { it.term },
        )

        viewModel.onQueryChange("EF")

        assertEquals(listOf("effi briest"), viewModel.state { it.query == "EF" }.suggestions.map { it.term })
        assertTrue(viewModel.state().hasHistory)
    }

    @Test
    fun aSuggestionCanBeDeleted() = runTest {
        store.recordSearch("faust", 10, now)
        store.recordSearch("effi briest", 20, now)
        val viewModel = viewModel()
        val faust = viewModel.state { it.suggestions.size == 2 }.suggestions.last()

        viewModel.onDeleteSuggestion(faust)

        assertEquals(listOf("effi briest"), viewModel.state { it.suggestions.size == 1 }.suggestions.map { it.term })
    }

    @Test
    fun clearingTheResultsGoesBackToTheSuggestions() = runTest {
        val viewModel = viewModel()
        viewModel.search("faust")
        viewModel.loaded()

        viewModel.onClearResults()

        assertEquals(SearchResultsState.Idle, viewModel.state().results)
    }
}
