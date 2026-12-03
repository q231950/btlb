package dev.neoneon.btlb

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.neoneon.btlb.feature.accounts.AccountsRoot
import dev.neoneon.btlb.feature.loans.detail.LoanDetailRoute
import kotlinx.serialization.Serializable

/** The accounts: the sign-in form, or the account with its loans */
@Serializable
data object AccountsKey : NavKey

/** The loan with the given ID on this device, with its details and its renewal */
@Serializable
data class LoanKey(val loanId: Long) : NavKey

/**
 * The app's screens with Navigation 3 (ADR 0004): the back stack is a list of type-safe keys the
 * app owns and changes itself, and is saved across configuration changes and process death. Each
 * entry has its own view models, so every loan gets its own `LoanDetailViewModel`. Features don't
 * know the keys; they take callbacks.
 */
@Composable
fun BtlbNavigation(container: AppContainer, modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(AccountsKey)

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<AccountsKey> {
                AccountsRoot(
                    dependencies = container,
                    onLoanClick = { loanId -> backStack.add(LoanKey(loanId)) },
                )
            }
            entry<LoanKey> { key ->
                LoanDetailRoute(
                    loanId = key.loanId,
                    dependencies = container,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        },
    )
}
