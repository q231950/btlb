package dev.neoneon.btlb.feature.accounts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.feature.accounts.account.AccountsScreen
import dev.neoneon.btlb.feature.accounts.account.AccountsViewModel

/**
 * The list of accounts with its view model: every account with its loans and charges, or, while
 * there is none, a hint and a button to add one. It follows the stored accounts, so adding,
 * editing and deleting accounts elsewhere shows here.
 *
 * @param onAddAccount opens the sign-in form, which the app navigates to
 * @param onEditAccount opens the settings of the account with the given ID
 * @param onLoanClick opens the loan with the given ID
 * @param onRenewItems opens "Renew Items", which the hint about the launcher shortcuts offers
 * @param deletedAccountName the name of an account that was just deleted, to say so once
 */
@Composable
fun AccountsRoot(
    dependencies: AccountsDependencies,
    onAddAccount: () -> Unit,
    onEditAccount: (accountId: Long) -> Unit,
    onLoanClick: (loanId: Long) -> Unit,
    onRenewItems: () -> Unit,
    modifier: Modifier = Modifier,
    deletedAccountName: String? = null,
    onDeletedAccountShown: () -> Unit = {},
) {
    val viewModel: AccountsViewModel = viewModel(factory = AccountsViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AccountsScreen(
        state = state,
        onRefresh = viewModel::refresh,
        onRefreshFailuresShown = viewModel::onRefreshFailuresShown,
        onAnnouncementShown = viewModel::onAnnouncementShown,
        onActivate = viewModel::activate,
        onAddAccount = onAddAccount,
        onEditAccount = onEditAccount,
        onLoanClick = onLoanClick,
        onRenewItems = onRenewItems,
        onToggleBookmark = viewModel::onToggleBookmark,
        modifier = modifier,
        deletedAccountName = deletedAccountName,
        onDeletedAccountShown = onDeletedAccountShown,
    )
}
