package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.paper.Configuration
import dev.neoneon.paper.LibraryList
import dev.neoneon.paper.LibraryScraper
import dev.neoneon.paper.RenewalService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * [PaperGateway] on paper's uniffi bindings and libpaper. The counterpart of `PaperMapper.swift`
 * on iOS.
 *
 * Every paper object is closed after use. Calls run on [ioDispatcher], as creating paper objects
 * and the calls into libpaper block.
 */
class NativePaperGateway(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PaperGateway {

    override suspend fun libraries(): List<Library> = withContext(ioDispatcher) {
        LibraryList().use { list -> list.libraries().map { it.toModel() } }
    }

    /**
     * paper's `LibraryScraper.fetch_account` signs in and loads the account in one go, and tells
     * wrong credentials apart from other errors. `Authenticator.verify_credentials`, which the iOS
     * app calls first, would be a second round trip to the library and turns every error other
     * than wrong credentials into a text.
     */
    override suspend fun signIn(libraryIdentifier: String, credentials: Credentials): Account =
        fetchAccount(libraryIdentifier, credentials)

    override suspend fun fetchAccount(libraryIdentifier: String, credentials: Credentials): Account =
        withContext(ioDispatcher) {
            val configuration = configuration(libraryIdentifier, credentials)

            try {
                LibraryScraper(configuration).use { scraper -> scraper.fetchAccount().toModel() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw LibraryException(e.toLibraryError(), cause = e)
            }
        }

    override suspend fun renew(
        libraryIdentifier: String,
        credentials: Credentials,
        loan: Loan,
    ): RenewedLoan = withContext(ioDispatcher) {
        val configuration = configuration(libraryIdentifier, credentials)

        try {
            RenewalService().use { service ->
                service.renew(
                    itemNumber = loan.barcode,
                    renewalToken = loan.renewalToken,
                    configuration = configuration,
                ).toRenewedLoan()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw LibraryException(e.toRenewalError(), cause = e)
        }
    }

    /**
     * paper's configuration for the account at the library, as `RenewUseCase.swift` and
     * `PaperMapper.swift` build it.
     *
     * @throws LibraryException with [LibraryError.NotSupported] if the library isn't in paper's list
     */
    private fun configuration(libraryIdentifier: String, credentials: Credentials): Configuration {
        val library = LibraryList().use { it.libraryForIdentifier(libraryIdentifier) }
            ?: throw LibraryException(LibraryError.NotSupported)

        return Configuration(
            username = credentials.username,
            password = credentials.password,
            apiConfiguration = library.api,
        )
    }
}
