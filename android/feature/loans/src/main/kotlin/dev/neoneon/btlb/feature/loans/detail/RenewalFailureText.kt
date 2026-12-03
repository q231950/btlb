package dev.neoneon.btlb.feature.loans.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.feature.loans.R

/**
 * Why a renewal failed, as the loan detail says it below "Renewal failed.". The error's details are
 * for logs, never shown; the library's own reason for refusing is.
 */
@Composable
internal fun renewalFailureMessage(error: LibraryError): String = when (error) {
    is LibraryError.RenewalRefused ->
        error.reason?.let { stringResource(R.string.renewal_failed_library_reason, it) }
            ?: stringResource(R.string.renewal_failed_refused)
    LibraryError.NotOnLoan -> stringResource(R.string.renewal_failed_not_on_loan)
    LibraryError.IncorrectCredentials -> stringResource(R.string.renewal_failed_incorrect_credentials)
    LibraryError.MissingCredentials -> stringResource(R.string.renewal_failed_password_unreadable)
    LibraryError.NotSupported -> stringResource(R.string.renewal_failed_not_supported)
    LibraryError.LibraryUnavailable -> stringResource(R.string.renewal_failed_library_unavailable)
    is LibraryError.Network -> stringResource(R.string.renewal_failed_no_network)
    is LibraryError.Unknown -> stringResource(R.string.renewal_failed_unknown)
}
