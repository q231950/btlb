package dev.neoneon.btlb.feature.search

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.Availability
import dev.neoneon.btlb.core.model.AvailabilityState
import dev.neoneon.btlb.core.model.AvailabilityStatus
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.SearchHistoryEntry
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.search.detail.SearchResultDetailScreen
import dev.neoneon.btlb.feature.search.detail.SearchResultDetailUiState
import dev.neoneon.btlb.feature.search.search.SearchResultsState
import dev.neoneon.btlb.feature.search.search.SearchScreen
import dev.neoneon.btlb.feature.search.search.SearchUiState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The search screens with their states, with Compose's accessibility checks on Android 14 and
 * later (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class SearchScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun plural(id: Int, count: Int, vararg args: Any): String =
        context.resources.getQuantityString(id, count, *args)

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }
    }

    private class SearchEvents {
        val suggestions = mutableListOf<String>()
        val deleted = mutableListOf<String>()
        val libraries = mutableListOf<String>()
        val opened = mutableListOf<Pair<String, String>>()
        var searches = 0
        var loadMore = 0
    }

    private val berlin = TestData.berlin
    private val history = listOf(
        SearchHistoryEntry("effi briest", Instant.parse("2026-12-04T10:00:00Z"), 42),
        SearchHistoryEntry("faust", Instant.parse("2026-12-03T10:00:00Z"), 1),
    )

    private fun showSearch(state: SearchUiState): SearchEvents {
        val events = SearchEvents()
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                SearchScreen(
                    state = state,
                    onQueryChange = {},
                    onSearch = { events.searches++ },
                    onSuggestionClick = { events.suggestions += it.term },
                    onDeleteSuggestion = { events.deleted += it.term },
                    onLibrarySelected = { events.libraries += it.identifier },
                    onLoadMore = { events.loadMore++ },
                    onResultClick = { result, library -> events.opened += result.title to library },
                )
            }
        }
        return events
    }

    private val searchable = SearchUiState(
        libraries = listOf(berlin, TestData.hamburg),
        library = berlin,
    )

    // Search

    @Test
    fun withoutHistoryTheWelcomeHintIsShown() {
        showSearch(searchable)

        composeTestRule.onNodeWithText(string(R.string.search_welcome)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_placeholder, "Berlin")).assertExists()
    }

    @Test
    fun theRecentSearchesCanBeSearchedAgainAndDeleted() {
        val events = showSearch(searchable.copy(suggestions = history, hasHistory = true))

        composeTestRule.onNodeWithText(string(R.string.search_recent_searches)).assertExists()
        composeTestRule.onNodeWithText(plural(R.plurals.search_hits, 42, 42)).assertExists()
        composeTestRule.onNodeWithText("faust").performClick()
        composeTestRule.onNodeWithContentDescription(string(R.string.search_delete_history_entry, "effi briest"))
            .performClick()

        assertEquals(listOf("faust"), events.suggestions)
        assertEquals(listOf("effi briest"), events.deleted)
    }

    @Test
    fun theResultsSayHowManyWereFoundAndOpenTheirDetails() {
        val events = showSearch(
            searchable.copy(
                query = "book",
                results = SearchResultsState.Loaded(
                    text = "book",
                    libraryIdentifier = "BERLIN",
                    results = TestData.searchResults(3),
                    resultCount = 3,
                    canLoadMore = false,
                ),
            ),
        )

        composeTestRule.onNodeWithText(plural(R.plurals.search_results_header, 3, 3, "book")).assertExists()
        composeTestRule.onNodeWithText("Book 2").performClick()

        assertEquals(listOf("Book 2" to "BERLIN"), events.opened)
    }

    @Test
    fun aSearchWithoutHitsSaysSo() {
        showSearch(
            searchable.copy(
                results = SearchResultsState.Loaded(
                    text = "zzzz",
                    libraryIdentifier = "BERLIN",
                    results = emptyList(),
                    resultCount = 0,
                    canLoadMore = false,
                ),
            ),
        )

        composeTestRule.onNodeWithText(string(R.string.search_no_results, "zzzz")).assertExists()
    }

    @Test
    fun theNextPageIsRequestedWhenTheEndOfTheListIsShown() {
        val events = showSearch(
            searchable.copy(
                results = SearchResultsState.Loaded(
                    text = "book",
                    libraryIdentifier = "BERLIN",
                    results = TestData.searchResults(3),
                    resultCount = 40,
                    canLoadMore = true,
                ),
            ),
        )

        composeTestRule.waitForIdle()

        assertEquals(true, events.loadMore > 0)
    }

    @Test
    fun aPageThatFailedCanBeTriedAgain() {
        val events = showSearch(
            searchable.copy(
                results = SearchResultsState.Loaded(
                    text = "book",
                    libraryIdentifier = "BERLIN",
                    results = TestData.searchResults(3),
                    resultCount = 80,
                    canLoadMore = true,
                    loadMoreFailed = true,
                ),
            ),
        )

        composeTestRule.onNodeWithText(string(R.string.search_load_more_failed)).assertExists()
        // Not tried again by itself
        assertEquals(0, events.loadMore)
        composeTestRule.onNodeWithText(string(R.string.search_try_again)).performClick()

        assertEquals(1, events.loadMore)
    }

    @Test
    fun aFailedSearchSaysWhyAndCanBeTriedAgain() {
        val events = showSearch(
            searchable.copy(results = SearchResultsState.Failed(LibraryError.LibraryUnavailable)),
        )

        composeTestRule.onNodeWithText(string(R.string.search_error_title)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_error_library_unavailable)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_try_again)).performClick()

        assertEquals(1, events.searches)
    }

    @Test
    fun aLibraryThatCantBeSearchedIsSaidToBeUnsupported() {
        showSearch(searchable.copy(results = SearchResultsState.Failed(LibraryError.NotSupported)))

        composeTestRule.onNodeWithText(string(R.string.search_error_not_supported_title)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_error_not_supported)).assertExists()
    }

    @Test
    fun theLibraryButtonOffersTheLibrariesToChooseFrom() {
        val events = showSearch(searchable)

        composeTestRule.onNodeWithContentDescription(string(R.string.search_library_button)).performClick()
        composeTestRule.onNodeWithText(TestData.hamburg.name).performClick()

        assertEquals(listOf("HAMBURGPUBLIC"), events.libraries)
    }

    // Result details

    private val result: SearchResult = TestData.searchResult()

    private fun showDetail(state: SearchResultDetailUiState): List<String> {
        val events = mutableListOf<String>()
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                SearchResultDetailScreen(
                    state = state,
                    onBack = {},
                    onRetry = { events += "retry" },
                    onToggleBookmark = { events += "bookmark" },
                )
            }
        }
        return events
    }

    @Test
    fun theBookmarkButtonSaysWhatItDoesAndTogglesTheBookmark() {
        val events = showDetail(SearchResultDetailUiState(result = result, isBookmarked = false))

        composeTestRule.onNodeWithContentDescription(string(R.string.search_add_bookmark)).performClick()

        assertEquals(listOf("bookmark"), events)
    }

    @Test
    fun aBookmarkedResultOffersToRemoveTheBookmark() {
        showDetail(SearchResultDetailUiState(result = result, isBookmarked = true))

        composeTestRule.onNodeWithContentDescription(string(R.string.search_remove_bookmark)).assertExists()
    }

    @Test
    fun theExportMenuWaitsForTheDetails() {
        showDetail(SearchResultDetailUiState(result = result, isLoading = true))

        composeTestRule.onNodeWithContentDescription(string(UiR.string.export_menu)).assertIsNotEnabled()
    }

    @Test
    fun withTheDetailsTheExportMenuOffersTextMarkdownAndRis() {
        showDetail(
            SearchResultDetailUiState(
                result = result,
                detail = TestData.searchResultDetail(),
                libraryName = "Berlin",
            ),
        )

        composeTestRule.onNodeWithContentDescription(string(UiR.string.export_menu)).assertIsEnabled().performClick()

        composeTestRule.onNodeWithText(string(UiR.string.export_format_text)).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.export_format_markdown)).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.export_format_ris)).assertExists()
    }

    @Test
    fun theDetailShowsTheResultAtOnceWhileTheDetailsLoad() {
        showDetail(SearchResultDetailUiState(result = result, isLoading = true))

        composeTestRule.onNodeWithText(result.subtitle).assertExists()
        composeTestRule.onNodeWithContentDescription(string(R.string.search_detail_loading)).assertExists()
    }

    @Test
    fun theDetailShowsTheEntriesAndWhereTheItemIsAvailable() {
        showDetail(
            SearchResultDetailUiState(
                result = result,
                detail = TestData.searchResultDetail(
                    availabilities = listOf(
                        Availability("Freihand", AvailabilityState.AVAILABLE),
                        Availability("Magazin", AvailabilityState.NOT_AVAILABLE),
                    ),
                    status = AvailabilityStatus.SOME_AVAILABLE,
                ),
            ),
        )

        composeTestRule.onNodeWithText("Insel").assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_availability_some)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_availability_location_available, "Freihand")).assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_availability_location_not_available, "Magazin")).assertExists()
    }

    @Test
    fun withoutAvailabilitiesTheDetailSaysThereIsNoInformation() {
        showDetail(SearchResultDetailUiState(result = result, detail = TestData.searchResultDetail()))

        composeTestRule.onNodeWithText(string(R.string.search_availability_no_information)).assertExists()
    }

    @Test
    fun aFailureToLoadTheDetailsCanBeTriedAgain() {
        val events = showDetail(
            SearchResultDetailUiState(result = result, error = LibraryError.Network(details = "offline")),
        )

        composeTestRule.onNodeWithText(string(R.string.search_error_network)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.search_try_again)).performClick()

        assertEquals(listOf("retry"), events)
    }

    @Test
    fun aResultWithoutAnAddressSaysThereAreNoMoreDetails() {
        showDetail(SearchResultDetailUiState(result = TestData.searchResult(detailUrl = null)))

        composeTestRule.onNodeWithText(string(R.string.search_detail_unavailable)).assertExists()
    }
}
