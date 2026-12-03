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
    /**
     * The name people gave the account on this device, for example "Reading Cat"; empty for an
     * account that has none, which then goes by [Account.name]
     */
    val displayName: String = "",
    /** The account's picture */
    val avatar: Avatar = Avatar.DEFAULT,
    /** Whether the account is shown with its loans and updated; inactive accounts are only kept */
    val isActive: Boolean = true,
) {
    /** What the account is called on screen: its [displayName], else the account holder's name */
    val title: String get() = displayName.ifBlank { account.name }
}
