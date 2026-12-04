package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultDetail
import dev.neoneon.btlb.core.model.SearchResultPage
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
 *
 * Searches answer with what [addSearchResults] set for the library and text, in pages;
 * [searchResultDetail] with what [addSearchResultDetail] set for the address. Libraries that
 * aren't in [knownLibraries] or aren't enabled for search are [LibraryError.NotSupported];
 * [searchError] makes searches and details fail.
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

    /** When set, [search] and [searchResultDetail] throw it as a [LibraryException], after [error] */
    var searchError: LibraryError? = null

    /**
     * Errors of single searches: [search] for a page whose `nextPageUrl` is in here throws its
     * error, for example to have loading the next page fail. Use [pageUrl] for the address.
     */
    val pageErrors: MutableMap<String, LibraryError> = mutableMapOf()

    /** When set, [search] waits for it before it answers, so tests can see a search while it runs */
    var searchGate: CompletableDeferred<Unit>? = null

    /** A call of [search] */
    data class SearchCall(val libraryIdentifier: String, val text: String, val nextPageUrl: String?)

    /** The calls of [search], in order */
    val searchCalls: List<SearchCall> get() = synchronized(this) { _searchCalls.toList() }

    /** The calls of [searchResultDetail], in order: the library's identifier and the address */
    val detailCalls: List<Pair<String, String>> get() = synchronized(this) { _detailCalls.toList() }

    private val _searchCalls = mutableListOf<SearchCall>()
    private val _detailCalls = mutableListOf<Pair<String, String>>()
    private val searches = mutableMapOf<Pair<String, String>, Pair<List<SearchResult>, Int>>()
    private val details = mutableMapOf<Pair<String, String>, SearchResultDetail>()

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

    /**
     * Makes searching the library for the text find the results, [pageSize] on each page; the
     * pages follow each other through their `nextPageUrl` (see [pageUrl]). Texts without results
     * find none.
     */
    fun addSearchResults(
        libraryIdentifier: String,
        text: String,
        results: List<SearchResult>,
        pageSize: Int = results.size.coerceAtLeast(1),
    ) {
        require(pageSize > 0)
        synchronized(this) { searches[libraryIdentifier to text] = results to pageSize }
    }

    /** Makes loading the address at the library give the detail. */
    fun addSearchResultDetail(libraryIdentifier: String, detailUrl: String, detail: SearchResultDetail) {
        synchronized(this) { details[libraryIdentifier to detailUrl] = detail }
    }

    override suspend fun search(
        libraryIdentifier: String,
        text: String,
        nextPageUrl: String?,
    ): SearchResultPage {
        synchronized(this) { _searchCalls += SearchCall(libraryIdentifier, text, nextPageUrl) }
        searchGate?.await()
        checkCanSearch(libraryIdentifier)
        nextPageUrl?.let { url -> synchronized(this) { pageErrors[url] }?.let { throw LibraryException(it) } }

        val (results, pageSize) = synchronized(this) { searches[libraryIdentifier to text] }
            ?: (emptyList<SearchResult>() to 1)
        val start = nextPageUrl?.removePrefix(PAGE_URL_PREFIX)?.toIntOrNull() ?: 0
        val end = (start + pageSize).coerceAtMost(results.size)

        return SearchResultPage(
            text = text,
            nextPageUrl = if (end < results.size) pageUrl(end) else null,
            resultCount = results.size,
            results = results.subList(start.coerceAtMost(end), end),
        )
    }

    override suspend fun searchResultDetail(libraryIdentifier: String, detailUrl: String): SearchResultDetail {
        synchronized(this) { _detailCalls += libraryIdentifier to detailUrl }
        checkCanSearch(libraryIdentifier)

        return synchronized(this) { details[libraryIdentifier to detailUrl] }
            ?: throw LibraryException(LibraryError.Unknown(details = "No detail at $detailUrl"))
    }

    private fun checkCanSearch(libraryIdentifier: String) {
        error?.let { throw LibraryException(it) }
        searchError?.let { throw LibraryException(it) }
        if (knownLibraries.none { it.identifier == libraryIdentifier && it.enabledForSearch }) {
            throw LibraryException(LibraryError.NotSupported)
        }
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

    companion object {

        private const val PAGE_URL_PREFIX = "page:"

        /** The `nextPageUrl` of the page that starts at the result with the given index */
        fun pageUrl(startIndex: Int): String = "$PAGE_URL_PREFIX$startIndex"
    }
}
