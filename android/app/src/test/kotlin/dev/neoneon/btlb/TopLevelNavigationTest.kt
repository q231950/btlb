package dev.neoneon.btlb

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The destinations of the navigation bar and how the back stack changes when one is chosen or a
 * search link is opened.
 */
class TopLevelNavigationTest {

    @Test
    fun theScreensOfMoreBelongToMoreAndTheOthersToAccounts() {
        listOf(MoreKey, SettingsKey, AboutKey, OpenSourceKey, ThirdPartyLicensesKey).forEach {
            assertEquals(TopLevel.MORE, it.topLevel)
        }
        listOf(AccountsKey, AddAccountKey, AccountEditKey(1), LoanKey(2)).forEach {
            assertEquals(TopLevel.ACCOUNTS, it.topLevel)
        }
    }

    @Test
    fun theSearchAndTheDetailsOfItsResultsBelongToSearch() {
        listOf(SearchKey(), SearchKey(query = "faust", linkId = 3), searchResult()).forEach {
            assertEquals(TopLevel.SEARCH, it.topLevel)
        }
    }

    @Test
    fun theBookmarksAndTheirDetailsBelongToBookmarks() {
        listOf(BookmarksKey, BookmarkKey(4)).forEach {
            assertEquals(TopLevel.BOOKMARKS, it.topLevel)
        }
    }

    @Test
    fun bookmarksIsOnTopOfTheAccountsSoBackLeadsThere() {
        val backStack = mutableListOf<NavKey>(AccountsKey, SearchKey(), searchResult())

        backStack.goTo(TopLevel.BOOKMARKS)

        assertEquals(listOf(AccountsKey, BookmarksKey), backStack)
    }

    @Test
    fun choosingBookmarksAgainLeavesTheDetailAndKeepsTheList() {
        val backStack = mutableListOf<NavKey>(AccountsKey, BookmarksKey, BookmarkKey(4))

        backStack.goTo(TopLevel.BOOKMARKS)

        assertEquals(listOf(AccountsKey, BookmarksKey), backStack)
    }

    @Test
    fun onlyTheFirstScreensOfTheDestinationsShowTheNavigationBar() {
        listOf(AccountsKey, SearchKey(), SearchKey(query = "faust", linkId = 3), BookmarksKey, MoreKey).forEach {
            assertTrue(it.showsNavigationBar)
        }
        listOf(AddAccountKey, LoanKey(2), searchResult(), BookmarkKey(4), SettingsKey).forEach {
            assertFalse(it.showsNavigationBar)
        }
    }

    @Test
    fun searchIsOnTopOfTheAccountsSoBackLeadsThere() {
        val backStack = mutableListOf<NavKey>(AccountsKey, MoreKey, SettingsKey)

        backStack.goTo(TopLevel.SEARCH)

        assertEquals(listOf(AccountsKey, SearchKey()), backStack)
    }

    @Test
    fun choosingSearchAgainKeepsTheSearchAndItsResults() {
        val backStack = mutableListOf<NavKey>(AccountsKey, SearchKey(query = "faust", linkId = 3))

        backStack.goTo(TopLevel.SEARCH)

        assertEquals(listOf(AccountsKey, SearchKey(query = "faust", linkId = 3)), backStack)
    }

    @Test
    fun choosingSearchWhileLookingAtAResultGoesBackToTheSearchWithItsResults() {
        val backStack = mutableListOf<NavKey>(AccountsKey, SearchKey(query = "faust", linkId = 3), searchResult())

        backStack.goTo(TopLevel.SEARCH)

        assertEquals(listOf(AccountsKey, SearchKey(query = "faust", linkId = 3)), backStack)
    }

    @Test
    fun aSearchLinkOpensTheSearchOnTopOfTheAccountsFromWhereverTheAppIs() {
        val backStack = mutableListOf<NavKey>(AccountsKey, MoreKey, SettingsKey)

        backStack.openSearch(SearchLink(query = "effi briest", id = 5))

        assertEquals(listOf(AccountsKey, SearchKey(query = "effi briest", linkId = 5)), backStack)
    }

    @Test
    fun aSecondSearchLinkReplacesTheFirst() {
        val backStack = mutableListOf<NavKey>(AccountsKey, SearchKey(query = "faust", linkId = 5), searchResult())

        backStack.openSearch(SearchLink(query = "effi briest", id = 6))

        assertEquals(listOf(AccountsKey, SearchKey(query = "effi briest", linkId = 6)), backStack)
    }

    private fun searchResult() = SearchResultKey(
        libraryIdentifier = "BERLIN",
        number = "T1",
        title = "Effi Briest",
        subtitle = "Fontane, Theodor",
        detailUrl = "detail/T1",
        coverUrl = null,
    )

    @Test
    fun moreIsOnTopOfTheAccountsSoBackLeadsThere() {
        val backStack = mutableListOf<NavKey>(AccountsKey, LoanKey(2))

        backStack.goTo(TopLevel.MORE)

        assertEquals(listOf(AccountsKey, MoreKey), backStack)
    }

    @Test
    fun choosingAccountsGoesBackToTheList() {
        val backStack = mutableListOf<NavKey>(AccountsKey, MoreKey, SettingsKey)

        backStack.goTo(TopLevel.ACCOUNTS)

        assertEquals(listOf<NavKey>(AccountsKey), backStack)
    }

    @Test
    fun choosingMoreAgainGoesBackToItsFirstScreen() {
        val backStack = mutableListOf<NavKey>(AccountsKey, MoreKey, OpenSourceKey, ThirdPartyLicensesKey)

        backStack.goTo(TopLevel.MORE)

        assertEquals(listOf(AccountsKey, MoreKey), backStack)
    }
}
