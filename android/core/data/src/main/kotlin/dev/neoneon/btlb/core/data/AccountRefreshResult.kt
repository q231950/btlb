package dev.neoneon.btlb.core.data

import dev.neoneon.btlb.core.model.LibraryError

/**
 * How updating one account went, when all active accounts were updated together.
 *
 * @property accountId the ID of the account on this device
 * @property title what the account is called on screen, for listing failures
 * @property error why the update failed, `null` if it worked
 */
data class AccountRefreshResult(
    val accountId: Long,
    val title: String,
    val error: LibraryError?,
)

/** Thrown when an account is edited to the username and library of another stored account. */
class AccountExistsException : Exception("An account with this username at this library exists")
