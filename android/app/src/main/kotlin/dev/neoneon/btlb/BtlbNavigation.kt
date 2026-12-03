package dev.neoneon.btlb

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.neoneon.btlb.feature.accounts.AccountsRoot
import dev.neoneon.btlb.feature.accounts.edit.AccountEditRoute
import dev.neoneon.btlb.feature.accounts.launch.LaunchRefresh
import dev.neoneon.btlb.feature.accounts.signin.SignInRoute
import dev.neoneon.btlb.feature.loans.detail.LoanDetailRoute
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** The list of accounts with their loans, or the hint to add one */
@Serializable
data object AccountsKey : NavKey

/** The sign-in form, which adds an account */
@Serializable
data object AddAccountKey : NavKey

/** The settings of the account with the given ID on this device */
@Serializable
data class AccountEditKey(val accountId: Long) : NavKey

/** The loan with the given ID on this device, with its details and its renewal */
@Serializable
data class LoanKey(val loanId: Long) : NavKey

/**
 * The app's screens with Navigation 3 (ADR 0004): the back stack is a list of type-safe keys the
 * app owns and changes itself, and is saved across configuration changes and process death. Each
 * entry has its own view models, so every loan and account gets its own. Features don't know the
 * keys; they take callbacks.
 *
 * Before the screens, the accounts are updated if the last update is older than 12 hours
 * ([LaunchRefresh]).
 */
@Composable
fun BtlbNavigation(container: AppContainer, modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(AccountsKey)
    // The account just deleted in its settings, which the list says once it shows again
    var deletedAccountName by rememberSaveable { mutableStateOf<String?>(null) }
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()

    LaunchRefresh(dependencies = container, modifier = modifier) {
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
                        onAddAccount = { backStack.add(AddAccountKey) },
                        onEditAccount = { accountId -> backStack.add(AccountEditKey(accountId)) },
                        onLoanClick = { loanId -> backStack.add(LoanKey(loanId)) },
                        deletedAccountName = deletedAccountName,
                        onDeletedAccountShown = { deletedAccountName = null },
                    )
                }
                entry<AddAccountKey> { key ->
                    SignInRoute(
                        dependencies = container,
                        onBack = { backStack.leave(key) },
                        onAccountAdded = { backStack.leave(key) },
                    )
                }
                entry<AccountEditKey> { key ->
                    AccountEditRoute(
                        accountId = key.accountId,
                        dependencies = container,
                        onBack = { backStack.leave(key) },
                        onDeleted = { accountName ->
                            deletedAccountName = accountName
                            backStack.leave(key)
                        },
                    )
                }
                entry<LoanKey> { key ->
                    LoanDetailRoute(
                        loanId = key.loanId,
                        dependencies = container,
                        onBack = { backStack.removeLastOrNull() },
                        onRequestReview = { activity?.let { scope.launch { it.requestPlayReview() } } },
                    )
                }
            },
        )
    }
}

/**
 * Leaves the screen of [key] if it is the one on top. Screens leave by themselves, for example
 * once an account was saved, and may ask again while they animate out; this never leaves the
 * screen below.
 */
private fun MutableList<NavKey>.leave(key: NavKey) {
    if (lastOrNull() == key) removeAt(lastIndex)
}
