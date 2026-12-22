package dev.neoneon.btlb

import android.content.Intent
import android.net.Uri
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The links the home screen widgets open, `btlb://loan?id=...` and `btlb://accounts`, and the launcher
 * shortcuts, `btlb://search` and `btlb://renew`, next to the search links, and what they do to the
 * back stack.
 */
@RunWith(AndroidJUnit4::class)
class AppLinkTest {

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    @Test
    fun aLoanLinkHasTheIdOfTheLoan() {
        assertEquals(LoanLink(loanId = 42, id = 7), view("btlb://loan?id=42").appLink(id = 7))
    }

    @Test
    fun aLoanLinkWithoutAUsableIdOpensNothing() {
        assertNull(view("btlb://loan").appLink())
        assertNull(view("btlb://loan?id=").appLink())
        assertNull(view("btlb://loan?id=abc").appLink())
        assertNull(view("btlb://loan?id=0").appLink())
        assertNull(view("btlb://loan?id=-3").appLink())
    }

    @Test
    fun theAccountsLinkHasNoParameters() {
        assertEquals(AccountsLink(id = 3), view("btlb://accounts").appLink(id = 3))
    }

    @Test
    fun aSearchLinkIsStillASearchLink() {
        assertEquals(SearchLink(query = "faust", id = 5), view("btlb://search?query=faust").appLink(id = 5))
    }

    @Test
    fun theRenewLinkHasNoParameters() {
        assertEquals(RenewItemsLink(id = 4), view("btlb://renew").appLink(id = 4))
    }

    @Test
    fun theSearchLinkWithoutQueryOpensTheSearchWithoutSearching() {
        assertEquals(SearchLink(query = null, id = 6), view("btlb://search").appLink(id = 6))
        assertEquals(SearchLink(query = null, id = 6), view("btlb://search?query=%20").appLink(id = 6))
        assertEquals(SearchLink(query = null, id = 6), view("btlb://search?other=faust").appLink(id = 6))
    }

    @Test
    fun otherLinksAndIntentsOpenNothing() {
        assertNull(view("https://loan?id=42").appLink())
        assertNull(view("btlb://bookmarks").appLink())
        assertNull(view("https://renew").appLink())
        assertNull(Intent(Intent.ACTION_MAIN, Uri.parse("btlb://loan?id=42")).appLink())
        assertNull(Intent(Intent.ACTION_VIEW).appLink())
    }

    @Test
    fun aLoanLinkOpensTheLoanOnTopOfTheAccountsFromWhereverTheAppIs() {
        val backStack = mutableListOf<NavKey>(AccountsKey, SearchKey(), BookmarksKey)

        backStack.open(LoanLink(loanId = 42, id = 1))

        assertEquals(listOf(AccountsKey, LoanKey(42)), backStack)
    }

    @Test
    fun aSecondLoanLinkReplacesTheFirst() {
        val backStack = mutableListOf<NavKey>(AccountsKey)

        backStack.open(LoanLink(loanId = 42, id = 1))
        backStack.open(LoanLink(loanId = 43, id = 2))

        assertEquals(listOf(AccountsKey, LoanKey(43)), backStack)
    }

    @Test
    fun theAccountsLinkLeadsBackToTheAccounts() {
        val backStack = mutableListOf<NavKey>(AccountsKey, AccountEditKey(2), LoanKey(5))

        backStack.open(AccountsLink(id = 1))

        assertEquals(listOf<NavKey>(AccountsKey), backStack)
    }

    @Test
    fun theRenewLinkOpensRenewItemsOnTopOfTheAccountsFromWhereverTheAppIs() {
        val backStack = mutableListOf<NavKey>(AccountsKey, SearchKey(), BookmarksKey)

        backStack.open(RenewItemsLink(id = 1))

        assertEquals(listOf(AccountsKey, RenewItemsKey), backStack)
    }

    @Test
    fun aSearchLinkWithoutQueryOpensTheSearchWithoutText() {
        val backStack = mutableListOf<NavKey>(AccountsKey, MoreKey)

        backStack.open(SearchLink(query = null, id = 9))

        assertEquals(listOf(AccountsKey, SearchKey(query = null, linkId = 9)), backStack)
    }

    @Test
    fun aSearchLinkStillOpensTheSearch() {
        val backStack = mutableListOf<NavKey>(AccountsKey, MoreKey)

        backStack.open(SearchLink(query = "faust", id = 9))

        assertEquals(listOf(AccountsKey, SearchKey(query = "faust", linkId = 9)), backStack)
    }
}
