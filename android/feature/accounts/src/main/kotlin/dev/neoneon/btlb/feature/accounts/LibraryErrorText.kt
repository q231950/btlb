package dev.neoneon.btlb.feature.accounts

import androidx.annotation.StringRes
import dev.neoneon.btlb.core.model.LibraryError

/**
 * The title and message the screens show for a [LibraryError]; the error's details are for logs,
 * never shown.
 */
internal data class LibraryErrorText(@StringRes val title: Int, @StringRes val message: Int)

/** What the sign-in form says when signing in failed */
internal fun LibraryError.signInText(): LibraryErrorText = when (this) {
    LibraryError.IncorrectCredentials ->
        LibraryErrorText(R.string.error_sign_in_failed_title, R.string.error_incorrect_credentials)
    LibraryError.MissingCredentials ->
        LibraryErrorText(R.string.error_sign_in_failed_title, R.string.error_missing_credentials)
    LibraryError.NotSupported ->
        LibraryErrorText(R.string.error_sign_in_failed_title, R.string.error_not_supported)
    else -> commonText()
}

/** What the account screen says when updating the account failed */
internal fun LibraryError.refreshText(): LibraryErrorText = when (this) {
    LibraryError.IncorrectCredentials ->
        LibraryErrorText(R.string.error_refresh_failed_title, R.string.error_refresh_incorrect_credentials)
    LibraryError.MissingCredentials ->
        LibraryErrorText(R.string.error_refresh_failed_title, R.string.error_refresh_password_unreadable)
    LibraryError.NotSupported ->
        LibraryErrorText(R.string.error_refresh_failed_title, R.string.error_not_supported)
    else -> commonText()
}

private fun LibraryError.commonText(): LibraryErrorText = when (this) {
    LibraryError.LibraryUnavailable ->
        LibraryErrorText(R.string.error_library_unavailable_title, R.string.error_library_unavailable)
    is LibraryError.Network ->
        LibraryErrorText(R.string.error_no_network_title, R.string.error_no_network)
    else -> LibraryErrorText(R.string.error_unknown_title, R.string.error_unknown)
}
