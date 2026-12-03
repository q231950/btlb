package dev.neoneon.btlb.feature.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.feature.accounts.account.AccountScreen
import dev.neoneon.btlb.feature.accounts.account.AccountUiState
import dev.neoneon.btlb.feature.accounts.account.AccountViewModel
import dev.neoneon.btlb.feature.accounts.signin.SignInRoute

/**
 * The single screen of Step 1: the sign-in form while there is no account on the device, the
 * account with its loans once there is one. It follows the stored accounts, so signing in shows
 * the account and signing out shows the form again, without navigation.
 *
 * @param onLoanClick opens the loan with the given ID, which the app navigates to
 */
@Composable
fun AccountsRoot(
    dependencies: AccountsDependencies,
    onLoanClick: (loanId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: AccountViewModel = viewModel(factory = AccountViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (val current = state) {
        // Reading the database takes a moment; an empty screen avoids flashing the sign-in form.
        AccountUiState.Loading -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        )
        AccountUiState.NoAccount -> SignInRoute(dependencies = dependencies, modifier = modifier)
        is AccountUiState.SignedIn -> AccountScreen(
            state = current,
            onRefresh = viewModel::refresh,
            onRefreshErrorShown = viewModel::onRefreshErrorShown,
            onSignOutRequested = viewModel::onSignOutRequested,
            onSignOutCancelled = viewModel::onSignOutCancelled,
            onSignOutConfirmed = viewModel::onSignOutConfirmed,
            onLoanClick = onLoanClick,
            modifier = modifier,
        )
    }
}
