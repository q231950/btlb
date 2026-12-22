package dev.neoneon.btlb.feature.accounts.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkKey
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.ui.AvatarImage
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.feature.loans.LoanRow
import java.time.LocalDate
import dev.neoneon.btlb.core.ui.R as UiR

/** The test tag of the list of accounts, which is pulled down to refresh */
const val ACCOUNT_LIST_TEST_TAG = "accountList"

/** The size of the avatar in an account's header, iOS's small avatar */
private val HEADER_AVATAR_SIZE = 48.dp

/**
 * Every account on this device, the counterpart of `AccountsSectionView` on iOS: each active
 * account under a header with its avatar, name, library and number of loans, with its loans, the
 * soonest due first, and its charges; then the inactive accounts, which can be activated. Tapping
 * a header opens the account's settings, tapping a loan opens it.
 *
 * Pulling the list down, or "Refresh" in the menu for people who can't pull, updates all active
 * accounts. How it went is shown in a snackbar, which TalkBack reads; the accounts that failed are
 * listed in a dialog instead.
 *
 * A hint card above the first account, the counterpart of iOS's Siri tip, says that pressing and
 * holding the app icon offers "Search" and "Renew Items" (Step 10); it has a button that opens
 * "Renew Items" and one that dismisses it, which holds until the app is closed.
 *
 * @param onToggleBookmark bookmarks a loan from its row or removes its bookmark
 * @param onRenewItems opens "Renew Items"
 * @param deletedAccountName the name of an account that was just deleted, to say so once
 */
@Composable
fun AccountsScreen(
    state: AccountsUiState,
    onRefresh: () -> Unit,
    onRefreshFailuresShown: () -> Unit,
    onAnnouncementShown: () -> Unit,
    onActivate: (accountId: Long) -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (accountId: Long) -> Unit,
    onLoanClick: (loanId: Long) -> Unit,
    modifier: Modifier = Modifier,
    deletedAccountName: String? = null,
    onDeletedAccountShown: () -> Unit = {},
    onToggleBookmark: (accountId: Long, loanId: Long) -> Unit = { _, _ -> },
    onRenewItems: () -> Unit = {},
) {
    var isHintDismissed by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val accounts = state as? AccountsUiState.Accounts

    val announcement = accounts?.announcement?.text()
    LaunchedEffect(announcement) {
        if (announcement != null) {
            // Cleared once shown: clearing it first would end this effect and the snackbar with it.
            snackbarHostState.showSnackbar(announcement)
            onAnnouncementShown()
        }
    }
    val deletedMessage = deletedAccountName?.let { stringResource(R.string.account_deleted, it) }
    LaunchedEffect(deletedMessage) {
        if (deletedMessage != null) {
            snackbarHostState.showSnackbar(deletedMessage)
            onDeletedAccountShown()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.accounts_title)) },
                actions = {
                    IconButton(onClick = onAddAccount) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_person_add),
                            contentDescription = stringResource(R.string.add_account),
                        )
                    }
                    if (accounts != null) {
                        OverflowMenu(onRefresh = onRefresh)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val content = Modifier
            .fillMaxSize()
            .padding(padding)
        when (state) {
            // Reading the database takes a moment; an empty screen avoids flashing the empty state.
            AccountsUiState.Loading -> Box(content.background(MaterialTheme.colorScheme.surface))
            AccountsUiState.NoAccounts -> EmptyState(onAddAccount = onAddAccount, modifier = content)
            is AccountsUiState.Accounts -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = content,
            ) {
                AccountList(
                    state = state,
                    onActivate = onActivate,
                    onEditAccount = onEditAccount,
                    onLoanClick = onLoanClick,
                    onToggleBookmark = onToggleBookmark,
                    showsShortcutsHint = !isHintDismissed,
                    onDismissShortcutsHint = { isHintDismissed = true },
                    onRenewItems = onRenewItems,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (accounts != null && accounts.refreshFailures.isNotEmpty()) {
        RefreshFailuresDialog(failures = accounts.refreshFailures, onDismiss = onRefreshFailuresShown)
    }
}

@Composable
private fun OverflowMenu(onRefresh: () -> Unit) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    Box {
        IconButton(onClick = { isExpanded = true }) {
            Icon(
                painter = painterResource(UiR.drawable.ic_more_vert),
                contentDescription = stringResource(UiR.string.more_options),
            )
        }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.refresh)) },
                onClick = {
                    isExpanded = false
                    onRefresh()
                },
            )
        }
    }
}

/**
 * Says that the app icon offers shortcuts, as iOS's Siri tip says that Siri can search: press and
 * hold it to search or to renew several items. TalkBack finds the title as a heading.
 */
@Composable
private fun ShortcutsHint(onRenewItems: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.shortcuts_hint_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.shortcuts_hint_message),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.shortcuts_hint_dismiss)) }
                TextButton(onClick = onRenewItems) { Text(stringResource(R.string.shortcuts_hint_renew)) }
            }
        }
    }
}

/** No account on this device yet, as iOS's placeholder with its "Add Account" button */
@Composable
private fun EmptyState(onAddAccount: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.no_accounts_hint),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(onClick = onAddAccount) {
            Text(stringResource(R.string.add_account))
        }
    }
}

@Composable
private fun AccountList(
    state: AccountsUiState.Accounts,
    onActivate: (accountId: Long) -> Unit,
    onEditAccount: (accountId: Long) -> Unit,
    onLoanClick: (loanId: Long) -> Unit,
    onToggleBookmark: (accountId: Long, loanId: Long) -> Unit,
    showsShortcutsHint: Boolean,
    onDismissShortcutsHint: () -> Unit,
    onRenewItems: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.testTag(ACCOUNT_LIST_TEST_TAG)) {
        if (showsShortcutsHint && state.active.isNotEmpty()) {
            item(key = "shortcuts-hint") {
                ShortcutsHint(onRenewItems = onRenewItems, onDismiss = onDismissShortcutsHint)
            }
        }
        state.active.forEach { item ->
            activeAccount(
                item,
                today = state.today,
                bookmarked = state.bookmarked,
                onEditAccount = onEditAccount,
                onLoanClick = onLoanClick,
                onToggleBookmark = onToggleBookmark,
            )
        }
        state.inactive.forEach { item ->
            inactiveAccount(item, state.activations[item.account.id], onActivate, onEditAccount)
        }
        item(key = "end") { Spacer(Modifier.height(16.dp)) }
    }
}

private fun LazyListScope.activeAccount(
    item: AccountItem,
    today: LocalDate,
    bookmarked: Set<BookmarkKey>,
    onEditAccount: (accountId: Long) -> Unit,
    onLoanClick: (loanId: Long) -> Unit,
    onToggleBookmark: (accountId: Long, loanId: Long) -> Unit,
) {
    val account = item.account
    val loans = account.account.loans
    item(key = "account-${account.id}") {
        AccountHeader(item = item, showsLoanCount = true, onClick = { onEditAccount(account.id) })
    }
    if (loans.isEmpty()) {
        item(key = "account-${account.id}-no-loans") {
            Text(
                text = stringResource(R.string.no_loans),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
    itemsIndexed(loans, key = { _, loan -> "loan-${loan.id}" }) { index, loan ->
        LoanRow(
            loan = loan,
            today = today,
            onClick = { onLoanClick(loan.id) },
            isBookmarked = BookmarkKey(
                libraryIdentifier = account.libraryIdentifier,
                identifier = BookmarkDraft.identifierOf(loan.barcode, loan.title),
            ) in bookmarked,
            onToggleBookmark = { onToggleBookmark(account.id, loan.id) },
        )
        if (index < loans.lastIndex) {
            HorizontalDivider()
        }
    }
    chargesSection(account.account.balance?.charges.orEmpty(), keyPrefix = "account-${account.id}-")
}

private fun LazyListScope.inactiveAccount(
    item: AccountItem,
    activation: Activation?,
    onActivate: (accountId: Long) -> Unit,
    onEditAccount: (accountId: Long) -> Unit,
) {
    val id = item.account.id
    item(key = "account-$id") {
        AccountHeader(item = item, showsLoanCount = false, onClick = { onEditAccount(id) })
    }
    item(key = "account-$id-inactive") {
        InactiveAccountRow(activation = activation, onActivate = { onActivate(id) })
    }
}

/**
 * The header of an account: its avatar, name, number of loans and library. It is a heading, so
 * TalkBack can jump from account to account, and opens the account's settings, as on iOS.
 */
@Composable
private fun AccountHeader(item: AccountItem, showsLoanCount: Boolean, onClick: () -> Unit) {
    val loanCount = item.account.account.loans.size
    ListItem(
        modifier = Modifier
            .padding(top = 8.dp)
            .clickable(
                onClickLabel = stringResource(R.string.account_header_click_label),
                onClick = onClick,
            )
            .semantics { heading() },
        leadingContent = { AvatarImage(avatar = item.account.avatar, size = HEADER_AVATAR_SIZE) },
        headlineContent = {
            Text(item.account.title, style = MaterialTheme.typography.titleMedium)
        },
        supportingContent = {
            Column {
                if (showsLoanCount) {
                    Text(pluralStringResource(R.plurals.loans_count, loanCount, loanCount))
                }
                item.libraryName?.let { Text(it) }
            }
        },
    )
}

/** Says that the account isn't active, with a button to activate it, as `InactiveAccountView` */
@Composable
private fun InactiveAccountRow(activation: Activation?, onActivate: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(
                stringResource(
                    when (activation) {
                        Activation.ACTIVATING -> R.string.account_activating
                        Activation.FAILED -> R.string.account_activation_failed
                        null -> R.string.account_not_activated
                    },
                ),
            )
        },
        trailingContent = if (activation == Activation.ACTIVATING) {
            null
        } else {
            {
                OutlinedButton(onClick = onActivate) {
                    Text(
                        stringResource(
                            if (activation == Activation.FAILED) {
                                R.string.account_activate_retry
                            } else {
                                R.string.account_activate
                            },
                        ),
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview(showBackground = true)
@Composable
private fun AccountsScreenPreview() {
    val today = LocalDate.of(2026, 11, 3)
    val loans = listOf(
        previewLoan(1, "Kinder- und Hausmärchen", "Jacob Grimm, Wilhelm Grimm", today.minusDays(3)),
        previewLoan(2, "Der Process", "Franz Kafka", today.plusDays(2)),
    )
    val charge = Charge("Säumnisgebühr", "Kinder- und Hausmärchen", today, Euros(150))
    BtlbTheme(dynamicColor = false) {
        AccountsScreen(
            state = AccountsUiState.Accounts(
                active = listOf(
                    AccountItem(
                        account = previewAccount(1, "Reading Cat", Avatar.CAT, loans).let {
                            it.copy(
                                account = it.account.copy(
                                    balance = Balance(Euros(150), listOf(charge)),
                                ),
                            )
                        },
                        libraryName = "Berlin",
                    ),
                ),
                inactive = listOf(
                    AccountItem(
                        account = previewAccount(2, "Reading Fox", Avatar.FOX, emptyList())
                            .copy(isActive = false),
                        libraryName = "Hamburg",
                    ),
                ),
                today = today,
            ),
            onRefresh = {},
            onRefreshFailuresShown = {},
            onAnnouncementShown = {},
            onActivate = {},
            onAddAccount = {},
            onEditAccount = {},
            onLoanClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NoAccountsPreview() {
    BtlbTheme(dynamicColor = false) {
        AccountsScreen(
            state = AccountsUiState.NoAccounts,
            onRefresh = {},
            onRefreshFailuresShown = {},
            onAnnouncementShown = {},
            onActivate = {},
            onAddAccount = {},
            onEditAccount = {},
            onLoanClick = {},
        )
    }
}

private fun previewAccount(id: Long, name: String, avatar: Avatar, loans: List<Loan>) =
    SignedInAccount(
        id = id,
        libraryIdentifier = "BERLIN",
        username = "demo",
        account = Account(accountId = "demo", name = "Demo", loans = loans),
        displayName = name,
        avatar = avatar,
    )

private fun previewLoan(id: Long, title: String, author: String, dueDate: LocalDate) = Loan(
    title = title,
    author = author,
    barcode = title,
    dueDate = dueDate,
    canRenew = true,
    renewalsCount = 0,
    renewalToken = null,
    lockedByPreorder = false,
    id = id,
)
