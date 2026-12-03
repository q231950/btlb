package dev.neoneon.btlb.feature.accounts.account

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.feature.accounts.refreshText
import dev.neoneon.btlb.feature.loans.LoanRow
import java.time.LocalDate
import dev.neoneon.btlb.core.ui.R as UiR

/** The test tag of the list of loans, which is pulled down to refresh */
const val LOAN_LIST_TEST_TAG = "loanList"

/**
 * An account with its loans, the soonest due first, and below them its charges, if it has any.
 * Pulling the list down, or "Refresh" in the menu for people who can't pull, updates the account;
 * "Sign out" in the menu removes it after a confirmation. Errors are shown in a snackbar, which
 * TalkBack reads. Tapping a loan opens it.
 *
 * @param onLoanClick opens the loan with the given ID
 */
@Composable
fun AccountScreen(
    state: AccountUiState.SignedIn,
    onRefresh: () -> Unit,
    onRefreshErrorShown: () -> Unit,
    onSignOutRequested: () -> Unit,
    onSignOutCancelled: () -> Unit,
    onSignOutConfirmed: () -> Unit,
    onLoanClick: (loanId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val errorText = state.refreshError?.refreshText()
    val errorMessage = errorText?.let {
        stringResource(
            R.string.error_title_and_message,
            stringResource(it.title),
            stringResource(it.message),
        )
    }
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            // Cleared once shown: clearing it first would end this effect and the snackbar with it.
            snackbarHostState.showSnackbar(errorMessage)
            onRefreshErrorShown()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.account.account.name)
                        state.libraryName?.let { libraryName ->
                            Text(
                                text = libraryName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    OverflowMenu(onRefresh = onRefresh, onSignOut = onSignOutRequested)
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LoanList(
                loans = state.account.account.loans,
                charges = state.account.account.balance?.charges.orEmpty(),
                today = state.today,
                onLoanClick = onLoanClick,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (state.isConfirmingSignOut) {
        AlertDialog(
            onDismissRequest = onSignOutCancelled,
            title = { Text(stringResource(R.string.sign_out_confirmation_title)) },
            text = { Text(stringResource(R.string.sign_out_confirmation_message)) },
            confirmButton = {
                TextButton(onClick = onSignOutConfirmed) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = onSignOutCancelled) {
                    Text(stringResource(UiR.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun OverflowMenu(onRefresh: () -> Unit, onSignOut: () -> Unit) {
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
            DropdownMenuItem(
                text = { Text(stringResource(R.string.sign_out)) },
                onClick = {
                    isExpanded = false
                    onSignOut()
                },
            )
        }
    }
}

@Composable
private fun LoanList(
    loans: List<Loan>,
    charges: List<Charge>,
    today: LocalDate,
    onLoanClick: (loanId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.testTag(LOAN_LIST_TEST_TAG)) {
        item {
            Text(
                text = pluralStringResource(R.plurals.loans_count, loans.size, loans.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { heading() },
            )
        }
        if (loans.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.no_loans),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        itemsIndexed(loans, key = { _, loan -> loan.id }) { index, loan ->
            LoanRow(loan = loan, today = today, onClick = { onLoanClick(loan.id) })
            if (index < loans.lastIndex) {
                HorizontalDivider()
            }
        }
        chargesSection(charges)
    }
}

@Preview(showBackground = true)
@Composable
private fun AccountScreenPreview() {
    val today = LocalDate.of(2026, 11, 3)
    val loans = listOf(
        previewLoan("Kinder- und Hausmärchen", "Jacob Grimm, Wilhelm Grimm", today.minusDays(3)),
        previewLoan("Der Process", "Franz Kafka", today.plusDays(2)),
    )
    BtlbTheme(dynamicColor = false) {
        AccountScreen(
            state = AccountUiState.SignedIn(
                account = SignedInAccount(
                    id = 1,
                    libraryIdentifier = "BERLIN",
                    username = "demo",
                    account = Account(
                        accountId = "demo",
                        name = "Demo",
                        loans = loans,
                        balance = Balance(
                            total = Euros(150),
                            charges = listOf(
                                Charge(
                                    reason = "Säumnisgebühr",
                                    item = "Kinder- und Hausmärchen",
                                    date = today,
                                    amount = Euros(150),
                                ),
                            ),
                        ),
                    ),
                ),
                libraryName = "Berlin",
                today = today,
            ),
            onRefresh = {},
            onRefreshErrorShown = {},
            onSignOutRequested = {},
            onSignOutCancelled = {},
            onSignOutConfirmed = {},
            onLoanClick = {},
        )
    }
}

private fun previewLoan(title: String, author: String, dueDate: LocalDate) = Loan(
    title = title,
    author = author,
    barcode = title,
    dueDate = dueDate,
    canRenew = true,
    renewalsCount = 0,
    renewalToken = null,
    lockedByPreorder = false,
)
