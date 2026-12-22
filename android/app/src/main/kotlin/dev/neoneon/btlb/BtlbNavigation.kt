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
import androidx.compose.runtime.LaunchedEffect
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
import dev.neoneon.btlb.feature.bookmarks.detail.BookmarkDetailRoute
import dev.neoneon.btlb.feature.bookmarks.list.BookmarkListRoute
import dev.neoneon.btlb.feature.loans.detail.LoanDetailRoute
import dev.neoneon.btlb.feature.loans.renew.RenewSeveralRoute
import dev.neoneon.btlb.feature.more.MoreScreen
import dev.neoneon.btlb.feature.more.about.AboutRoute
import dev.neoneon.btlb.feature.more.opensource.OpenSourceRoute
import dev.neoneon.btlb.feature.more.opensource.ThirdPartyLicensesRoute
import dev.neoneon.btlb.feature.more.settings.SettingsRoute
import dev.neoneon.btlb.feature.search.detail.SearchResultDetailRoute
import dev.neoneon.btlb.feature.search.search.SearchLaunchQuery
import dev.neoneon.btlb.feature.search.search.SearchRoute
import dev.neoneon.btlb.core.model.SearchResult
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import dev.neoneon.btlb.core.ui.R as UiR

/** The list of accounts with their loans, or the hint to add one */
@Serializable
data object AccountsKey : NavKey

/** The sign-in form, which adds an account */
@Serializable
data object AddAccountKey : NavKey

/** "Renew Items": the renewable loans of all accounts, chosen and renewed together */
@Serializable
data object RenewItemsKey : NavKey

/** The settings of the account with the given ID on this device */
@Serializable
data class AccountEditKey(val accountId: Long) : NavKey

/** The loan with the given ID on this device, with its details and its renewal */
@Serializable
data class LoanKey(val loanId: Long) : NavKey

/**
 * The search tab. [query] is a search to start when it is shown (a `btlb://search?query=...`
 * link); [linkId] tells links apart, so the same text can be searched again.
 */
@Serializable
data class SearchKey(val query: String? = null, val linkId: Long = 0) : NavKey

/**
 * The details of a search result. Results aren't stored, so the key holds what the list knew of
 * the result and the library it was found in.
 */
@Serializable
data class SearchResultKey(
    val libraryIdentifier: String,
    val number: String,
    val title: String,
    val subtitle: String,
    val detailUrl: String?,
    val coverUrl: String?,
) : NavKey

/** The bookmarks tab: the list of bookmarks with its filter */
@Serializable
data object BookmarksKey : NavKey

/** The saved details of the bookmark with the given ID on this device */
@Serializable
data class BookmarkKey(val bookmarkId: Long) : NavKey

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
enum class TopLevel { ACCOUNTS, SEARCH, BOOKMARKS, MORE }

/** The navigation bar's destination a screen belongs to */
internal val NavKey.topLevel: TopLevel
    get() = when (this) {
        MoreKey, SettingsKey, AboutKey, OpenSourceKey, ThirdPartyLicensesKey -> TopLevel.MORE
        is SearchKey, is SearchResultKey -> TopLevel.SEARCH
        BookmarksKey, is BookmarkKey -> TopLevel.BOOKMARKS
        else -> TopLevel.ACCOUNTS
    }

/** The screens that show the navigation bar: the first screens of its destinations */
internal val NavKey.showsNavigationBar: Boolean
    get() = this == AccountsKey || this is SearchKey || this == BookmarksKey || this == MoreKey

/**
 * Goes to a destination of the navigation bar: the list of accounts is always at the bottom of the
 * back stack, so back from Search, Bookmarks or More leads there, as Material's navigation bar
 * does. Choosing the destination that is shown goes back to its first screen, which keeps what it
 * shows: a search's results, a bookmark list's filter.
 */
internal fun MutableList<NavKey>.goTo(destination: TopLevel) {
    if (lastOrNull()?.topLevel == destination) {
        val first = indexOfLast { it.isFirstScreenOf(destination) }
        if (first >= 0) {
            while (lastIndex > first) removeAt(lastIndex)
            return
        }
    }

    while (size > 1) removeAt(lastIndex)
    if (isEmpty()) add(AccountsKey)
    when (destination) {
        TopLevel.ACCOUNTS -> Unit
        TopLevel.SEARCH -> add(SearchKey())
        TopLevel.BOOKMARKS -> add(BookmarksKey)
        TopLevel.MORE -> add(MoreKey)
    }
}

private fun NavKey.isFirstScreenOf(destination: TopLevel): Boolean = when (destination) {
    TopLevel.ACCOUNTS -> this == AccountsKey
    TopLevel.SEARCH -> this is SearchKey
    TopLevel.BOOKMARKS -> this == BookmarksKey
    TopLevel.MORE -> this == MoreKey
}

/** Opens the search for the text of a `btlb://search?query=...` link, from wherever the app is. */
internal fun MutableList<NavKey>.openSearch(link: SearchLink) {
    while (size > 1) removeAt(lastIndex)
    if (isEmpty()) add(AccountsKey)
    add(SearchKey(query = link.query, linkId = link.id))
}

/** Opens the loan of a `btlb://loan?id=...` link, from wherever the app is: back leads to the accounts. */
internal fun MutableList<NavKey>.openLoan(link: LoanLink) {
    while (size > 1) removeAt(lastIndex)
    if (isEmpty()) add(AccountsKey)
    add(LoanKey(link.loanId))
}

/** Opens the list of accounts, from wherever the app is. */
internal fun MutableList<NavKey>.openAccounts() {
    while (size > 1) removeAt(lastIndex)
    if (isEmpty()) add(AccountsKey)
}

/** Opens "Renew Items" from wherever the app is: back leads to the accounts. */
internal fun MutableList<NavKey>.openRenewItems() {
    while (size > 1) removeAt(lastIndex)
    if (isEmpty()) add(AccountsKey)
    add(RenewItemsKey)
}

/** Follows a link that was opened. */
internal fun MutableList<NavKey>.open(link: AppLink) {
    when (link) {
        is SearchLink -> openSearch(link)
        is LoanLink -> openLoan(link)
        is AccountsLink -> openAccounts()
        is RenewItemsLink -> openRenewItems()
    }
}

/**
 * The app's screens with Navigation 3 (ADR 0004): the back stack is a list of type-safe keys the
 * app owns and changes itself, and is saved across configuration changes and process death. Each
 * entry has its own view models, so every loan and account gets its own. Features don't know the
 * keys; they take callbacks.
 *
 * A Material 3 navigation bar with Accounts, Search, Bookmarks and More shows on these four
 * screens; the screens they lead to cover it, as they have their own way back.
 *
 * Before the screens, the accounts are updated if the last update is older than 12 hours
 * ([LaunchRefresh]).
 */
@Composable
fun BtlbNavigation(
    container: AppContainer,
    modifier: Modifier = Modifier,
    link: AppLink? = null,
    onLinkOpened: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(AccountsKey)
    // The account just deleted in its settings, which the list says once it shows again
    var deletedAccountName by rememberSaveable { mutableStateOf<String?>(null) }
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val current = backStack.lastOrNull() ?: AccountsKey

    // A btlb:// link opens what it names: a search with its text, a loan, the accounts
    LaunchedEffect(link) {
        if (link != null) {
            backStack.open(link)
            onLinkOpened()
        }
    }

    LaunchRefresh(dependencies = container, modifier = modifier) {
        Scaffold(
            // The screens inside have their own bars and insets.
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (current.showsNavigationBar) {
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
                            onRenewItems = { backStack.add(RenewItemsKey) },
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
                    entry<RenewItemsKey> { key ->
                        RenewSeveralRoute(dependencies = container, onBack = { backStack.leave(key) })
                    }
                    entry<SearchKey> { key ->
                        SearchRoute(
                            dependencies = container,
                            launchQuery = key.query?.let { SearchLaunchQuery(text = it, id = key.linkId) },
                            onResultClick = { result, libraryIdentifier ->
                                backStack.add(
                                    SearchResultKey(
                                        libraryIdentifier = libraryIdentifier,
                                        number = result.number,
                                        title = result.title,
                                        subtitle = result.subtitle,
                                        detailUrl = result.detailUrl,
                                        coverUrl = result.coverUrl,
                                    ),
                                )
                            },
                        )
                    }
                    entry<SearchResultKey> { key ->
                        SearchResultDetailRoute(
                            result = SearchResult(
                                identifier = key.number,
                                title = key.title,
                                subtitle = key.subtitle,
                                number = key.number,
                                detailUrl = key.detailUrl,
                                coverUrl = key.coverUrl,
                            ),
                            libraryIdentifier = key.libraryIdentifier,
                            dependencies = container,
                            onBack = { backStack.leave(key) },
                        )
                    }
                    entry<BookmarksKey> {
                        BookmarkListRoute(
                            dependencies = container,
                            onBookmarkClick = { bookmarkId -> backStack.add(BookmarkKey(bookmarkId)) },
                        )
                    }
                    entry<BookmarkKey> { key ->
                        BookmarkDetailRoute(
                            bookmarkId = key.bookmarkId,
                            dependencies = container,
                            onBack = { backStack.leave(key) },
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

/** The Material 3 navigation bar with Accounts, Search, Bookmarks and More, like iOS's tab bar */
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
            selected = selected == TopLevel.SEARCH,
            onClick = { onSelect(TopLevel.SEARCH) },
            icon = { Icon(painterResource(UiR.drawable.ic_search), contentDescription = null) },
            label = { Text(stringResource(R.string.navigation_search)) },
        )
        NavigationBarItem(
            selected = selected == TopLevel.BOOKMARKS,
            onClick = { onSelect(TopLevel.BOOKMARKS) },
            icon = { Icon(painterResource(UiR.drawable.ic_bookmark), contentDescription = null) },
            label = { Text(stringResource(R.string.navigation_bookmarks)) },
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
