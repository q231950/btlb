package dev.neoneon.btlb.feature.search.detail

import dev.neoneon.btlb.core.model.Availability
import dev.neoneon.btlb.core.model.AvailabilityState
import dev.neoneon.btlb.core.model.AvailabilityStatus
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * [SearchResultDetailViewModel] with the fake gateway: loading, availability, errors, retry.
 */
class SearchResultDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val gateway = FakePaperGateway()
    private val result = TestData.searchResult()

    private fun TestScope.viewModel(
        result: SearchResult = this@SearchResultDetailViewModelTest.result,
    ): SearchResultDetailViewModel {
        val viewModel = SearchResultDetailViewModel(result, "BERLIN", gateway)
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
}
