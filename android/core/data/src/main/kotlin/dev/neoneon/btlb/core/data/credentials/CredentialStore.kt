package dev.neoneon.btlb.core.data.credentials

/**
 * Keeps the password of each account, encrypted and apart from the database (ADR 0008). The
 * counterpart of `AccountCredentialStore.swift` on iOS, which keeps them in the keychain.
 *
 * Passwords are never logged and are only handed to paper.
 */
interface CredentialStore {

    /** Stores the password of the account with the given ID, replacing the one stored before. */
    suspend fun savePassword(accountId: Long, password: String)

    /**
     * The password of the account with the given ID, or `null` if there is none or it can't be
     * decrypted any more, for example after the system dropped the device key. The account then
     * asks for the password again.
     */
    suspend fun password(accountId: Long): String?

    /** Removes the password of the account with the given ID, if there is one. */
    suspend fun deletePassword(accountId: Long)
}
