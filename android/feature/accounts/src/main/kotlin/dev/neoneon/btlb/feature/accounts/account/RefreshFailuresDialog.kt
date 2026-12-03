package dev.neoneon.btlb.feature.accounts.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.neoneon.btlb.core.data.AccountRefreshResult
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.feature.accounts.refreshText

/**
 * The accounts that couldn't be updated, each with why, the counterpart of `ErrorView` on iOS.
 * TalkBack reads the dialog when it opens.
 *
 * @param failures the results with an error
 */
@Composable
internal fun RefreshFailuresDialog(
    failures: List<AccountRefreshResult>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (failures.size == 1) {
                        R.string.refresh_failures_title_one
                    } else {
                        R.string.refresh_failures_title_many
                    },
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                failures.forEach { failure -> FailureItem(failure) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.refresh_failures_dismiss))
            }
        },
    )
}

/** An account's name and why it couldn't be updated, read by TalkBack as one item */
@Composable
private fun FailureItem(failure: AccountRefreshResult) {
    val error = failure.error ?: return
    val text = error.refreshText()
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        if (failure.title.isNotBlank()) {
            Text(failure.title, style = MaterialTheme.typography.titleSmall)
        }
        Text(
            text = stringResource(
                R.string.error_title_and_message,
                stringResource(text.title),
                stringResource(text.message),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** What to tell after the accounts were updated without errors */
@Composable
internal fun RefreshAnnouncement.text(): String = when (this) {
    RefreshAnnouncement.Updated -> stringResource(R.string.refresh_announcement_updated)
    is RefreshAnnouncement.UpdatedWithLoansDueSoon -> stringResource(
        R.string.refresh_announcement_due_soon,
        pluralStringResource(R.plurals.refresh_announcement_loans, count, count),
        pluralStringResource(R.plurals.refresh_announcement_days, days, days),
    )
}

@Preview
@Composable
private fun RefreshFailuresDialogPreview() {
    BtlbTheme(dynamicColor = false) {
        RefreshFailuresDialog(
            failures = listOf(
                AccountRefreshResult(1, "Reading Cat", LibraryError.LibraryUnavailable),
                AccountRefreshResult(2, "Reading Fox", LibraryError.IncorrectCredentials),
            ),
            onDismiss = {},
        )
    }
}
