package dev.neoneon.btlb

import android.os.Build
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.and
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import dev.neoneon.btlb.core.ui.R as UiR
import dev.neoneon.btlb.feature.accounts.R as AccountsR
import dev.neoneon.btlb.feature.bookmarks.R as BookmarksR
import dev.neoneon.btlb.feature.more.R as MoreR
import dev.neoneon.btlb.feature.search.R as SearchR

/**
 * The navigation bar with Accounts, Search, Bookmarks and More and the screens of More, in the app
 * as people get it, without accounts.
 */
@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val application: BtlbApplication = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null

    private fun string(id: Int, vararg args: Any): String = application.getString(id, *args)

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }
        runBlocking {
            val repository = application.container.accountRepository
            repository.observeAccounts().first().forEach { repository.deleteAccount(it.id) }
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitUntilShown(hasText(string(R.string.navigation_more)))
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    @Test
    fun theNavigationBarSwitchesBetweenAccountsAndMore() {
        composeTestRule.onNodeWithText(string(R.string.navigation_accounts)).assertIsSelected()

        composeTestRule.onNodeWithText(string(R.string.navigation_more)).performClick()

        waitUntilShown(hasText(string(MoreR.string.open_source_title)))
        composeTestRule.onNodeWithText(string(R.string.navigation_more)).assertIsSelected()

        composeTestRule.onNodeWithText(string(R.string.navigation_accounts)).performClick()

        waitUntilShown(hasText(string(AccountsR.string.no_accounts_hint)))
    }

    @Test
    fun theSearchTabShowsTheSearchInBerlinAndBackLeadsToAccounts() {
        // The title of the screen has the label's text too, so the tab is found by being selectable
        val searchTab = hasText(string(R.string.navigation_search)) and isSelectable()

        composeTestRule.onNode(searchTab).performClick()

        waitUntilShown(hasText(string(SearchR.string.search_placeholder, "Berlin")))
        composeTestRule.onNode(searchTab).assertIsSelected()

        composeTestRule.onNode(hasText(string(R.string.navigation_accounts)) and isSelectable()).performClick()

        waitUntilShown(hasText(string(AccountsR.string.no_accounts_hint)))
    }

    @Test
    fun theBookmarksTabShowsTheHintWithoutBookmarks() {
        // The title of the screen has the label's text too, so the tab is found by being selectable
        val bookmarksTab = hasText(string(R.string.navigation_bookmarks)) and isSelectable()

        composeTestRule.onNode(bookmarksTab).performClick()

        waitUntilShown(hasText(string(BookmarksR.string.bookmarks_empty_hint)))
        composeTestRule.onNode(bookmarksTab).assertIsSelected()
    }

    @Test
    fun moreLeadsToSettingsAboutAndOpenSourceAndBack() {
        composeTestRule.onNodeWithText(string(R.string.navigation_more)).performClick()

        composeTestRule.onNodeWithText(string(MoreR.string.settings_title)).performClick()
        waitUntilShown(hasText(string(MoreR.string.settings_notifications_title)))
        // The navigation bar makes room for the screen; back leads to More.
        composeTestRule.onNodeWithText(string(R.string.navigation_more)).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(string(UiR.string.back)).performClick()

        composeTestRule.onNodeWithText(string(MoreR.string.about_title)).performClick()
        waitUntilShown(hasText(string(MoreR.string.about_rate)))
        composeTestRule.onNodeWithContentDescription(string(UiR.string.back)).performClick()

        composeTestRule.onNodeWithText(string(MoreR.string.open_source_title)).performClick()
        composeTestRule.onNodeWithText(string(MoreR.string.open_source_third_party_licenses)).performClick()
        waitUntilShown(hasText("paper"))
    }

    private fun waitUntilShown(matcher: SemanticsMatcher) =
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
}
