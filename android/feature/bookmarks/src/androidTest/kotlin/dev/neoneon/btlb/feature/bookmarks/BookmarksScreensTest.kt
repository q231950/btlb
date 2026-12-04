package dev.neoneon.btlb.feature.bookmarks

import android.content.Context
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.bookmarks.detail.BookmarkDetailScreen
import dev.neoneon.btlb.feature.bookmarks.detail.BookmarkDetailUiState
import dev.neoneon.btlb.feature.bookmarks.list.BookmarkListScreen
import dev.neoneon.btlb.feature.bookmarks.list.BookmarkListUiState
import dev.neoneon.btlb.feature.bookmarks.list.bookmarkRowTestTag
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The bookmark screens with their states, with Compose's accessibility checks on Android 14 and
 * later (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class BookmarksScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }
    }

    private fun bookmark(
        id: Long,
        title: String,
        author: String? = "Theodor Fontane",
        source: BookmarkSource = BookmarkSource.LOAN,
        infos: List<CatalogEntry> = emptyList(),
    ) = Bookmark(
        id = id,
        identifier = "M$id",
        libraryIdentifier = "BERLIN",
        title = title,
        author = author,
        barcode = "M$id",
        isbn = null,
        shelfMark = "DE 5 FON",
        imageUrl = null,
        createdAt = Instant.EPOCH,
        source = source,
        infos = infos,
    )

    private class ListEvents {
        val queries = mutableListOf<String>()
        val opened = mutableListOf<Long>()
        val deleteRequests = mutableListOf<String>()
        var cancelled = 0
        var confirmed = 0
    }

    private fun showList(state: BookmarkListUiState): ListEvents {
        val events = ListEvents()
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                BookmarkListScreen(
                    state = state,
                    onQueryChange = { events.queries += it },
                    onBookmarkClick = { events.opened += it },
                    onDeleteRequested = { events.deleteRequests += it.title },
                    onDeleteCancelled = { events.cancelled++ },
                    onDeleteConfirmed = { events.confirmed++ },
                )
            }
        }
        return events
    }

    private val effi = bookmark(1, "Effi Briest")
    private val faust = bookmark(2, "Faust", author = "Goethe", source = BookmarkSource.SEARCH_RESULT)

    private fun listState(
        bookmarks: List<Bookmark> = listOf(effi, faust),
        hasBookmarks: Boolean = bookmarks.isNotEmpty(),
        query: String = "",
        pendingDeletion: Bookmark? = null,
    ) = BookmarkListUiState(
        isLoading = false,
        query = query,
        bookmarks = bookmarks,
        hasBookmarks = hasBookmarks,
        libraryNames = mapOf("BERLIN" to "Berlin"),
        pendingDeletion = pendingDeletion,
    )

    // The list

    @Test
    fun withoutBookmarksTheListSaysWhereTheyWillAppear() {
        showList(listState(bookmarks = emptyList()))

        composeTestRule.onNodeWithText(string(R.string.bookmarks_empty_hint)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.bookmarks_filter)).assertDoesNotExist()
    }

    @Test
    fun theListShowsTitleAuthorLibraryAndWhereEachCameFrom() {
        showList(listState())

        composeTestRule.onNodeWithText("Effi Briest").assertExists()
        composeTestRule.onNodeWithText("Theodor Fontane").assertExists()
        composeTestRule.onAllNodesWithText("Berlin").assertCountEquals(2)
        composeTestRule.onNodeWithContentDescription(string(R.string.bookmark_from_loan)).assertExists()
        composeTestRule.onNodeWithContentDescription(string(R.string.bookmark_from_search)).assertExists()
    }

    @Test
    fun aBookmarkOpensItsDetails() {
        val events = showList(listState())

        composeTestRule.onNodeWithText("Faust").performClick()

        assertEquals(listOf(2L), events.opened)
    }

    @Test
    fun typingInTheFilterTellsTheViewModel() {
        val events = showList(listState())

        composeTestRule.onNodeWithText(string(R.string.bookmarks_filter)).performTextInput("fau")

        assertEquals(true, events.queries.isNotEmpty())
        assertEquals("fau", events.queries.last())
    }

    @Test
    fun aFilterThatMatchesNothingSaysSo() {
        showList(listState(bookmarks = emptyList(), hasBookmarks = true, query = "zzzz"))

        composeTestRule.onNodeWithText(string(R.string.bookmarks_no_matches)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.bookmarks_no_match_hint)).assertExists()
        // The filter stays, to change it
        composeTestRule.onNodeWithText(string(R.string.bookmarks_filter)).assertExists()
    }

    @Test
    fun clearingTheFilterEmptiesIt() {
        val events = showList(listState(query = "fau"))

        composeTestRule.onNodeWithContentDescription(string(R.string.bookmarks_filter_clear)).performClick()

        assertEquals(listOf(""), events.queries)
    }

    @Test
    fun swipingARowFromTheEndAsksToDeleteIt() {
        val events = showList(listState())

        composeTestRule.onNodeWithTag(bookmarkRowTestTag(1)).performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertEquals(listOf("Effi Briest"), events.deleteRequests)
    }

    @Test
    fun theRowOffersDeleteAsAnActionForTalkBack() {
        val events = showList(listState())

        val row = composeTestRule.onNodeWithText("Effi Briest")
        val action = row.fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .single { it.label == string(R.string.bookmark_delete) }
        composeTestRule.runOnUiThread { action.action() }

        assertEquals(listOf("Effi Briest"), events.deleteRequests)
    }

    @Test
    fun theConfirmationDeletesOrCancels() {
        val events = showList(listState(pendingDeletion = effi))

        composeTestRule.onNodeWithText(string(R.string.bookmark_delete_confirmation_title)).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.cancel)).performClick()
        composeTestRule.onNodeWithText(string(R.string.bookmark_delete)).performClick()

        assertEquals(1, events.cancelled)
        assertEquals(1, events.confirmed)
    }

    @Test
    fun theListExportsTheBookmarksItShows() {
        showList(listState())

        composeTestRule.onNodeWithContentDescription(string(UiR.string.export_menu)).assertIsEnabled().performClick()

        composeTestRule.onNodeWithText(string(UiR.string.export_format_text)).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.export_format_markdown)).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.export_format_ris)).assertExists()
    }

    @Test
    fun aFilterThatMatchesNothingLeavesNothingToExport() {
        showList(listState(bookmarks = emptyList(), hasBookmarks = true, query = "zzzz"))

        composeTestRule.onNodeWithContentDescription(string(UiR.string.export_menu)).assertIsNotEnabled()
    }

    @Test
    fun withoutBookmarksThereIsNoExportMenu() {
        showList(listState(bookmarks = emptyList()))

        composeTestRule.onNodeWithContentDescription(string(UiR.string.export_menu)).assertDoesNotExist()
    }

    // The detail

    private class DetailEvents {
        var back = 0
        var deleteRequested = 0
        var cancelled = 0
        var confirmed = 0
    }

    private fun showDetail(state: BookmarkDetailUiState): DetailEvents {
        val events = DetailEvents()
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                BookmarkDetailScreen(
                    state = state,
                    onBack = { events.back++ },
                    onDeleteRequested = { events.deleteRequested++ },
                    onDeleteCancelled = { events.cancelled++ },
                    onDeleteConfirmed = { events.confirmed++ },
                )
            }
        }
        return events
    }

    @Test
    fun theDetailShowsWhatWasSavedAndOnlyOnceWhatTheLibrarySaidAlready() {
        showDetail(
            BookmarkDetailUiState.Loaded(
                bookmark = effi.copy(infos = listOf(CatalogEntry("Signatur", "DE 5 FON"), CatalogEntry("Verlag", "Insel"))),
                libraryName = "Berlin",
            ),
        )

        composeTestRule.onNodeWithText("Theodor Fontane").assertExists()
        composeTestRule.onNodeWithText("Berlin").assertExists()
        composeTestRule.onNodeWithText("Insel").assertExists()
        // The shelf mark is among what the library said, so it isn't shown twice
        composeTestRule.onAllNodesWithText("DE 5 FON").assertCountEquals(1)
        composeTestRule.onNodeWithText("M1").assertExists()
    }

    @Test
    fun theDetailExportsTheBookmark() {
        showDetail(BookmarkDetailUiState.Loaded(bookmark = effi, libraryName = "Berlin"))

        composeTestRule.onNodeWithContentDescription(string(UiR.string.export_menu)).performClick()

        composeTestRule.onNodeWithText(string(UiR.string.export_format_ris)).assertExists()
    }

    @Test
    fun theDetailAsksBeforeDeleting() {
        val events = showDetail(BookmarkDetailUiState.Loaded(bookmark = effi))

        composeTestRule.onNodeWithContentDescription(string(R.string.bookmark_delete)).performClick()

        assertEquals(1, events.deleteRequested)
    }

    @Test
    fun theDetailsConfirmationDeletesOrCancels() {
        val events = showDetail(BookmarkDetailUiState.Loaded(bookmark = effi, showsDeleteConfirmation = true))

        composeTestRule.onNodeWithText(string(R.string.bookmark_delete_confirmation_title)).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.cancel)).performClick()
        composeTestRule.onNodeWithText(string(R.string.bookmark_delete)).performClick()

        assertEquals(1, events.cancelled)
        assertEquals(1, events.confirmed)
    }

    @Test
    fun aBookmarkThatIsGoneSaysSo() {
        val events = showDetail(BookmarkDetailUiState.NotFound)

        composeTestRule.onNodeWithText(string(R.string.bookmark_not_found)).assertExists()
        composeTestRule.onNodeWithContentDescription(string(UiR.string.back)).performClick()

        assertEquals(1, events.back)
    }
}
