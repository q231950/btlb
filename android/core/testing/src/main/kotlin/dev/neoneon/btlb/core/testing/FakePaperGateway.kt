package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.paper.PaperGateway

/**
 * A [PaperGateway] for tests, which answers like paper would without reaching a library.
 *
 * Accounts added with [addAccount] can be signed in to with their credentials. Other credentials
 * at a known library are refused with [LibraryError.IncorrectCredentials]; libraries that aren't
 * in [knownLibraries] or can't be signed in to, with [LibraryError.NotSupported]. Setting [error]
 * makes every call that reaches a library fail with it, for example to act as a library that is
 * down or a phone without network.
 */
class FakePaperGateway(
    var knownLibraries: List<Library> = TestData.libraries,
) : PaperGateway {

    /** When set, [signIn] and [fetchAccount] throw it as a [LibraryException] */
    var error: LibraryError? = null

    /** When set, [libraries] throws it, for example to act as a library list that can't be read */
    var librariesError: Exception? = null

    /** The calls of [signIn], in order: the library's identifier and the credentials */
    val signInCalls: List<Pair<String, Credentials>> get() = _signInCalls.toList()

    /** The calls of [fetchAccount], in order: the library's identifier and the credentials */
    val fetchAccountCalls: List<Pair<String, Credentials>> get() = _fetchAccountCalls.toList()

    private val _signInCalls = mutableListOf<Pair<String, Credentials>>()
    private val _fetchAccountCalls = mutableListOf<Pair<String, Credentials>>()
    private val accounts = mutableMapOf<Pair<String, Credentials>, Account>()

    /**
     * Makes the account known at the library, so signing in with the credentials loads it.
     * Adding it again replaces it, for example to change its loans before a refresh.
     */
    fun addAccount(libraryIdentifier: String, credentials: Credentials, account: Account) {
        synchronized(this) { accounts[libraryIdentifier to credentials] = account }
    }

    override suspend fun libraries(): List<Library> {
        librariesError?.let { throw it }
        return knownLibraries
    }

    override suspend fun signIn(libraryIdentifier: String, credentials: Credentials): Account {
        synchronized(this) { _signInCalls += libraryIdentifier to credentials }
        return answer(libraryIdentifier, credentials)
    }

    override suspend fun fetchAccount(
        libraryIdentifier: String,
        credentials: Credentials,
    ): Account {
        synchronized(this) { _fetchAccountCalls += libraryIdentifier to credentials }
        return answer(libraryIdentifier, credentials)
    }

    private fun answer(libraryIdentifier: String, credentials: Credentials): Account {
        error?.let { throw LibraryException(it) }
        if (knownLibraries.none { it.identifier == libraryIdentifier && it.enabledForLogin }) {
            throw LibraryException(LibraryError.NotSupported)
        }
        if (credentials.username.isEmpty() || credentials.password.isEmpty()) {
            throw LibraryException(LibraryError.MissingCredentials)
        }
        return synchronized(this) { accounts[libraryIdentifier to credentials] }
            ?: throw LibraryException(LibraryError.IncorrectCredentials)
    }
}
