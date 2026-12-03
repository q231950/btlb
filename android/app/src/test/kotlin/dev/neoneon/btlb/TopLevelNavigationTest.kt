package dev.neoneon.btlb

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The destinations of the navigation bar and how the back stack changes when one is chosen.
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
