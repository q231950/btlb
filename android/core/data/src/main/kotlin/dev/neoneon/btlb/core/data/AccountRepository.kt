package dev.neoneon.btlb.core.data

import dev.neoneon.btlb.core.data.credentials.CredentialStore
import dev.neoneon.btlb.core.data.database.AccountDao
import dev.neoneon.btlb.core.data.database.toEntity
import dev.neoneon.btlb.core.data.database.toModel
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.paper.PaperGateway
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate

/**
 * The library accounts on this device and their loans (ADR 0004). Room is the single source of
 * truth: screens observe accounts here, and signing in and refreshing write into Room.
 *
 * Libraries are reached only through [paperGateway]; the demo account is answered here before the
 * gateway is called, as on iOS (ADR 0016). Passwords go to [credentialStore], never into Room
 * (ADR 0008).
 *
 * Step 1 shows one account, but nothing here assumes there is only one.
 */
class AccountRepository(
    private val accountDao: AccountDao,
    private val paperGateway: PaperGateway,
    private val credentialStore: CredentialStore,
    private val clock: Clock = Clock.systemDefaultZone(),
) {

    /** Every account on this device with its loans, the soonest due first */
    fun observeAccounts(): Flow<List<SignedInAccount>> =
        accountDao.observeAccountsWithLoans().map { accounts -> accounts.map { it.toModel() } }

    /** The account with the given ID and its loans, `null` while there is none */
    fun observeAccount(id: Long): Flow<SignedInAccount?> =
        accountDao.observeAccountWithLoans(id).map { it?.toModel() }

    /**
     * Signs in to an account at a library and stores it with its loans and its password. Signing in
     * again to an account that is already stored updates it.
     *
     * Nothing is stored when signing in fails.
     *
     * @param libraryIdentifier paper's identifier of the library
     * @return the ID of the account
     * @throws LibraryException if the library refuses the credentials or can't be reached
     */
    suspend fun signIn(libraryIdentifier: String, credentials: Credentials): Long {
        val account = if (DemoAccount.matches(credentials)) {
            DemoAccount.account(today = LocalDate.now(clock))
        } else {
            paperGateway.signIn(libraryIdentifier, credentials)
        }

        val wasStored =
            accountDao.accountByUsername(libraryIdentifier, credentials.username) != null
        val id = accountDao.insertOrReplace(
            account = account.toEntity(libraryIdentifier, credentials.username),
            loans = account.loans.map { it.toEntity() },
        )
        try {
            credentialStore.savePassword(id, credentials.password)
        } catch (e: Throwable) {
            // An account without its password couldn't be refreshed.
            if (!wasStored) {
                withContext(NonCancellable) { runCatching { accountDao.deleteAccount(id) } }
            }
            throw e
        }
        return id
    }

    /**
     * Loads the account with the given ID again with its stored credentials and replaces its loans.
     * Refreshing the demo account changes nothing, as on iOS.
     *
     * Does nothing if the account isn't stored, for example because it was signed out meanwhile.
     *
     * @throws LibraryException if the library can't be reached or refuses the credentials, or with
     * [LibraryError.MissingCredentials] if the password can't be read any more and has to be
     * entered again (ADR 0008)
     */
    suspend fun refresh(id: Long) {
        val stored = accountDao.accountById(id) ?: return
        val password = credentialStore.password(id)
            ?: throw LibraryException(LibraryError.MissingCredentials)
        val credentials = Credentials(username = stored.username, password = password)

        if (DemoAccount.matches(credentials)) return

        val account: Account = paperGateway.fetchAccount(stored.libraryIdentifier, credentials)
        accountDao.updateFromLibrary(
            id = id,
            name = account.name,
            libraryAccountId = account.accountId,
            loans = account.loans.map { it.toEntity(accountId = id) },
        )
    }

    /**
     * Removes the account with the given ID from the device: the account, its loans and its
     * password.
     */
    suspend fun signOut(id: Long) {
        // The password first, so it never stays behind without its account.
        credentialStore.deletePassword(id)
        accountDao.deleteAccount(id)
    }
}
