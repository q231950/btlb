package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.model.SearchResultDetail
import dev.neoneon.btlb.core.model.SearchResultPage

/**
 * Everything the app asks libraries, through paper (ADR 0005, ADR 0016).
 *
 * Calls that reach a library throw [LibraryException]. The demo account is not handled here: it
 * is checked before the gateway is called, as on iOS.
 */
interface PaperGateway {

    /** Every library in paper's list, for signing in and for searching. */
    suspend fun libraries(): List<Library>

    /**
     * Signs in to the account at the library with the given identifier and loads it.
     *
     * @throws LibraryException with [dev.neoneon.btlb.core.model.LibraryError.IncorrectCredentials]
     * if the library refuses the credentials
     */
    suspend fun signIn(libraryIdentifier: String, credentials: Credentials): Account

    /**
     * Loads an account that was signed in to before, for example to update its loans.
     *
     * @throws LibraryException if the account can't be loaded
     */
    suspend fun fetchAccount(libraryIdentifier: String, credentials: Credentials): Account

    /**
     * Renews a loan of the account with the given credentials at the library with the given
     * identifier, through paper's `RenewalService`, as `RenewUseCase.swift` does on iOS. The loan's
     * [Loan.barcode] and [Loan.renewalToken] (the item URI of a PAIA loan, the volume number at
     * OPAC libraries) tell the library which loan it is.
     *
     * @return the new due date, renewal count and renewability
     * @throws LibraryException with [dev.neoneon.btlb.core.model.LibraryError.RenewalRefused] if
     * the library didn't renew the loan, [dev.neoneon.btlb.core.model.LibraryError.NotOnLoan] if
     * the item isn't on loan any more, or another error if the library can't be reached
     */
    suspend fun renew(libraryIdentifier: String, credentials: Credentials, loan: Loan): RenewedLoan

    /**
     * Searches the catalogue of the library with the given identifier through paper's
     * `SearchScraper`, with the library's search API (`library_search_api`), which can differ
     * from the one used to sign in. No credentials are needed.
     *
     * @param nextPageUrl [SearchResultPage.nextPageUrl] of the page before, to load the page after
     * it; `null` for the first page
     * @throws LibraryException with [dev.neoneon.btlb.core.model.LibraryError.NotSupported] if the
     * library isn't in paper's list or paper can't search it, or another error if the catalogue
     * can't be reached or answers with something paper can't read
     */
    suspend fun search(
        libraryIdentifier: String,
        text: String,
        nextPageUrl: String? = null,
    ): SearchResultPage

    /**
     * Loads the details of a search result from its [dev.neoneon.btlb.core.model.SearchResult.detailUrl]
     * through paper's `SearchDetailScraper`, with the availability summed up by its `status`.
     *
     * @throws LibraryException like [search]
     */
    suspend fun searchResultDetail(libraryIdentifier: String, detailUrl: String): SearchResultDetail
}
