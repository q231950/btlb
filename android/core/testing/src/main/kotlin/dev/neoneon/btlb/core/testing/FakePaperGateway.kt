package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.paper.PaperGateway
import kotlinx.coroutines.CompletableDeferred

/**
 * A [PaperGateway] for tests, which answers like paper would without reaching a library.
 *
 * Accounts added with [addAccount] can be signed in to with their credentials. Other credentials
 * at a known library are refused with [LibraryError.IncorrectCredentials]; libraries that aren't
 * in [knownLibraries] or can't be signed in to, with [LibraryError.NotSupported]. Setting [error]
 * makes every call that reaches a library fail with it, for example to act as a library that is
 * down or a phone without network.
 *
 * Renewals answer with what [addRenewal] set for the loan's barcode; [renewError] makes them fail.
 */
class FakePaperGateway(
    var knownLibraries: List<Library> = TestData.libraries,
) : PaperGateway {

    /** When set, [signIn] and [fetchAccount] throw it as a [LibraryException] */
    var error: LibraryError? = null

    /**
     * Errors of single libraries: [signIn] and [fetchAccount] at a library in here throw its error
     * as a [LibraryException], for example to have one of several accounts fail
     */
    val libraryErrors: MutableMap<String, LibraryError> = mutableMapOf()

    /**
     * Gates of single libraries: [fetchAccount] at a library in here waits for its gate before it
     * answers, so tests can see updates while they run
     */
    val fetchGates: MutableMap<String, CompletableDeferred<Unit>> = mutableMapOf()

    /** Called with the library's identifier when [fetchAccount] starts, before any gate */
    var onFetchAccount: ((libraryIdentifier: String) -> Unit)? = null

    /** When set, [libraries] throws it, for example to act as a library list that can't be read */
    var librariesError: Exception? = null

    /** The calls of [signIn], in order: the library's identifier and the credentials */
    val signInCalls: List<Pair<String, Credentials>> get() = _signInCalls.toList()

    /** The calls of [fetchAccount], in order: the library's identifier and the credentials */
    val fetchAccountCalls: List<Pair<String, Credentials>> get() = _fetchAccountCalls.toList()

    /** When set, [renew] throws it as a [LibraryException], after [error] */
    var renewError: LibraryError? = null

    /**
     * When set, [renew] waits for it before it answers, so tests can see a renewal while it runs
     */
    var renewGate: CompletableDeferred<Unit>? = null

    /** A call of [renew] */
    data class RenewCall(val libraryIdentifier: String, val credentials: Credentials, val loan: Loan)

    /** The calls of [renew], in order */
    val renewCalls: List<RenewCall> get() = synchronized(this) { _renewCalls.toList() }

    private val _signInCalls = mutableListOf<Pair<String, Credentials>>()
    private val _fetchAccountCalls = mutableListOf<Pair<String, Credentials>>()
    private val _renewCalls = mutableListOf<RenewCall>()
    private val accounts = mutableMapOf<Pair<String, Credentials>, Account>()
    private val renewals = mutableMapOf<Pair<String, String>, RenewedLoan>()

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
        onFetchAccount?.invoke(libraryIdentifier)
        synchronized(this) { fetchGates[libraryIdentifier] }?.await()
        return answer(libraryIdentifier, credentials)
    }

    /**
     * Makes the library renew the loan with the given barcode with the given result. Loans without
     * a result are refused with [LibraryError.RenewalRefused] without a reason.
     */
    fun addRenewal(libraryIdentifier: String, barcode: String, renewed: RenewedLoan) {
        synchronized(this) { renewals[libraryIdentifier to barcode] = renewed }
    }

    override suspend fun renew(
        libraryIdentifier: String,
        credentials: Credentials,
        loan: Loan,
    ): RenewedLoan {
        synchronized(this) { _renewCalls += RenewCall(libraryIdentifier, credentials, loan) }
        renewGate?.await()
        error?.let { throw LibraryException(it) }
        renewError?.let { throw LibraryException(it) }
        if (knownLibraries.none { it.identifier == libraryIdentifier && it.enabledForLogin }) {
            throw LibraryException(LibraryError.NotSupported)
        }
        return synchronized(this) { renewals[libraryIdentifier to loan.barcode] }
            ?: throw LibraryException(LibraryError.RenewalRefused(reason = null))
    }

    private fun answer(libraryIdentifier: String, credentials: Credentials): Account {
        error?.let { throw LibraryException(it) }
        synchronized(this) { libraryErrors[libraryIdentifier] }?.let { throw LibraryException(it) }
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
