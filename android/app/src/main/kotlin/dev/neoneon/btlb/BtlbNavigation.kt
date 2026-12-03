package dev.neoneon.btlb

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import dev.neoneon.btlb.feature.more.MoreScreen
import dev.neoneon.btlb.feature.more.about.AboutRoute
import dev.neoneon.btlb.feature.more.opensource.OpenSourceRoute
import dev.neoneon.btlb.feature.more.opensource.ThirdPartyLicensesRoute
import dev.neoneon.btlb.feature.more.settings.SettingsRoute
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import dev.neoneon.btlb.core.ui.R as UiR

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

/** The More tab: Settings, About, Open Source */
@Serializable
data object MoreKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data object AboutKey : NavKey

@Serializable
data object OpenSourceKey : NavKey

/** The third-party libraries and their licences */
@Serializable
data object ThirdPartyLicensesKey : NavKey

/** The destinations of the navigation bar, like iOS's tabs */
enum class TopLevel { ACCOUNTS, MORE }

/** The navigation bar's destination a screen belongs to */
internal val NavKey.topLevel: TopLevel
    get() = when (this) {
        MoreKey, SettingsKey, AboutKey, OpenSourceKey, ThirdPartyLicensesKey -> TopLevel.MORE
        else -> TopLevel.ACCOUNTS
    }

/**
 * Goes to a destination of the navigation bar: the list of accounts is always at the bottom of the
 * back stack, so back from More leads there, as Material's navigation bar does; choosing the
 * destination that is shown goes back to its first screen.
 */
internal fun MutableList<NavKey>.goTo(destination: TopLevel) {
    while (size > 1) removeAt(lastIndex)
    if (isEmpty()) add(AccountsKey)
    if (destination == TopLevel.MORE) add(MoreKey)
}

/**
 * The app's screens with Navigation 3 (ADR 0004): the back stack is a list of type-safe keys the
 * app owns and changes itself, and is saved across configuration changes and process death. Each
 * entry has its own view models, so every loan and account gets its own. Features don't know the
 * keys; they take callbacks.
 *
 * A Material 3 navigation bar with Accounts and More shows on these two screens; the screens they
 * lead to cover it, as they have their own way back.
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
    val current = backStack.lastOrNull() ?: AccountsKey

    LaunchRefresh(dependencies = container, modifier = modifier) {
        Scaffold(
            // The screens inside have their own bars and insets.
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (current == AccountsKey || current == MoreKey) {
                    BtlbNavigationBar(selected = current.topLevel, onSelect = backStack::goTo)
                }
            },
        ) { padding ->
            NavDisplay(
                backStack = backStack,
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding),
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
                    entry<MoreKey> {
                        MoreScreen(
                            onSettings = { backStack.add(SettingsKey) },
                            onAbout = { backStack.add(AboutKey) },
                            onOpenSource = { backStack.add(OpenSourceKey) },
                        )
                    }
                    entry<SettingsKey> { key ->
                        SettingsRoute(dependencies = container, onBack = { backStack.leave(key) })
                    }
                    entry<AboutKey> { key ->
                        AboutRoute(dependencies = container, onBack = { backStack.leave(key) })
                    }
                    entry<OpenSourceKey> { key ->
                        OpenSourceRoute(
                            onBack = { backStack.leave(key) },
                            onThirdPartyLicenses = { backStack.add(ThirdPartyLicensesKey) },
                        )
                    }
                    entry<ThirdPartyLicensesKey> { key ->
                        ThirdPartyLicensesRoute(dependencies = container, onBack = { backStack.leave(key) })
                    }
                },
            )
        }
    }
}

/** The Material 3 navigation bar with Accounts and More, like iOS's tab bar */
@Composable
internal fun BtlbNavigationBar(selected: TopLevel, onSelect: (TopLevel) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier = modifier) {
        NavigationBarItem(
            selected = selected == TopLevel.ACCOUNTS,
            onClick = { onSelect(TopLevel.ACCOUNTS) },
            // The label says it; TalkBack would read both.
            icon = { Icon(painterResource(UiR.drawable.ic_book), contentDescription = null) },
            label = { Text(stringResource(R.string.navigation_accounts)) },
        )
        NavigationBarItem(
            selected = selected == TopLevel.MORE,
            onClick = { onSelect(TopLevel.MORE) },
            icon = { Icon(painterResource(UiR.drawable.ic_more_horiz), contentDescription = null) },
            label = { Text(stringResource(R.string.navigation_more)) },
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
