package dev.neoneon.btlb.feature.accounts.launch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.feature.accounts.account.RefreshFailuresDialog

/**
 * Shows [content] once the update at launch is done or not needed (see [LaunchRefreshViewModel]),
 * the refreshing screen while it runs, and afterwards the accounts it couldn't update.
 *
 * The view model belongs to the caller's `ViewModelStoreOwner`, the activity in the app.
 */
@Composable
fun LaunchRefresh(
    dependencies: AccountsDependencies,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val viewModel: LaunchRefreshViewModel =
        viewModel(factory = LaunchRefreshViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (val current = state) {
        // Reading the last update's time takes a moment; an empty screen avoids a flash.
        LaunchRefreshUiState.Checking -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        )
        LaunchRefreshUiState.Refreshing -> RefreshingScreen(modifier = modifier)
        is LaunchRefreshUiState.Done -> {
            content()
            if (current.failures.isNotEmpty()) {
                RefreshFailuresDialog(
                    failures = current.failures,
                    onDismiss = viewModel::onFailuresShown,
                )
            }
        }
    }
}

/**
 * What the app shows while it updates the accounts at launch, as `AppRefreshingView` on iOS: the
 * app's name as it is said, a progress indicator and "refreshing accounts…", which TalkBack reads.
 */
@Composable
fun RefreshingScreen(modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "bɪtlɪb",
                style = MaterialTheme.typography.titleLarge,
                // The phonetic spelling would be read letter by letter
                modifier = Modifier.semantics { contentDescription = "BTLB" },
            )
            CircularProgressIndicator(modifier = Modifier.semantics { hideFromAccessibility() })
            Text(
                text = stringResource(R.string.refreshing_accounts),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Preview
@Composable
private fun RefreshingScreenPreview() {
    BtlbTheme(dynamicColor = false) {
        RefreshingScreen()
    }
}
