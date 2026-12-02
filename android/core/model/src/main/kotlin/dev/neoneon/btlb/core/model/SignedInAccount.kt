package dev.neoneon.btlb.core.model

/**
 * A library account someone signed in to on this device, with what the library sent the last time
 * it was loaded. Its password is kept apart from it, in the credential store (ADR 0008).
 */
data class SignedInAccount(
    /** The ID of the account on this device, which the account keeps until it is removed */
    val id: Long,
    /** paper's identifier of the account's library, for example `BERLIN` (ADR 0007) */
    val libraryIdentifier: String,
    /** The username the account was signed in with */
    val username: String,
    /** The account as the library knows it, with its loans, the soonest due first */
    val account: Account,
)
