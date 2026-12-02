package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.data.credentials.CredentialStore

/**
 * A [CredentialStore] in memory, for tests that aren't about encryption.
 */
class FakeCredentialStore : CredentialStore {

    /** When set, [savePassword] throws it, for example to act as a Keystore that fails */
    var saveError: Exception? = null

    /** The stored passwords by account ID */
    val passwords: Map<Long, String> get() = synchronized(this) { stored.toMap() }

    private val stored = mutableMapOf<Long, String>()

    override suspend fun savePassword(accountId: Long, password: String) {
        saveError?.let { throw it }
        synchronized(this) { stored[accountId] = password }
    }

    override suspend fun password(accountId: Long): String? =
        synchronized(this) { stored[accountId] }

    override suspend fun deletePassword(accountId: Long) {
        synchronized(this) { stored.remove(accountId) }
    }
}
