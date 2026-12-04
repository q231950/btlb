package dev.neoneon.btlb.core.data

import dev.neoneon.btlb.core.data.credentials.CredentialStore
import dev.neoneon.btlb.core.data.database.AccountDao
import dev.neoneon.btlb.core.data.database.AccountEntity
import dev.neoneon.btlb.core.data.database.toEntity
import dev.neoneon.btlb.core.data.database.toModel
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.data.updates.AccountUpdateDates
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.core.data.updates.lastSuccessfulUpdate
import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.paper.PaperGateway
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

/**
 * The library accounts on this device with their loans and charges (ADR 0004). Room is the single
 * source of truth: screens observe accounts, loans and charges here, and adding, editing,
 * refreshing and renewing write into Room.
 *
 * Libraries are reached only through [paperGateway]; the demo account is answered here before the
 * gateway is called, as on iOS (ADR 0016). Passwords go to [credentialStore], never into Room
 * (ADR 0008).
 *
 * @param updateDates where the times of the last successful updates of all accounts are kept
 * @param suggestedName the name a new account gets with its avatar, for example "Reading Cat" in
 * the app's language, as on iOS
 * @param random picks the avatar of new accounts
 */
class AccountRepository(
    private val accountDao: AccountDao,
    private val paperGateway: PaperGateway,
    private val credentialStore: CredentialStore,
    private val updateDates: AccountUpdateDates,
    private val suggestedName: (Avatar) -> String,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val random: Random = Random.Default,
) {

    /**
     * Every account on this device, active or not, in the order they were added, with its loans,
     * the soonest due first, and its charges, the oldest first
     */
    fun observeAccounts(): Flow<List<SignedInAccount>> =
        accountDao.observeAccountsWithLoans().map { accounts -> accounts.map { it.toModel() } }

    /** The account with the given ID with its loans and charges, `null` while there is none */
    fun observeAccount(id: Long): Flow<SignedInAccount?> =
        accountDao.observeAccountWithLoans(id).map { it?.toModel() }

    /**
     * Signs in to an account at a library and stores it, active, with its loans, its charges and
     * its password. A new account gets a random avatar and the name that goes with it, for example
     * "Reading Cat"; adding an account that is already stored updates it and activates it, and it
     * keeps its name and avatar.
     *
     * Signing in loads the account, so it counts as a manual update (see [AccountUpdateDates]).
     * Nothing is stored when signing in fails.
     *
     * @param libraryIdentifier paper's identifier of the library
     * @return the ID of the account
     * @throws LibraryException if the library refuses the credentials or can't be reached
     */
    suspend fun addAccount(libraryIdentifier: String, credentials: Credentials): Long {
        val account = loadForSignIn(libraryIdentifier, credentials)

        val avatar = Avatar.random(random)
        val wasStored =
            accountDao.accountByUsername(libraryIdentifier, credentials.username) != null
        val id = accountDao.insertOrReplace(
            account = account.toEntity(
                libraryIdentifier = libraryIdentifier,
                username = credentials.username,
                displayName = suggestedName(avatar),
                avatar = avatar,
            ),
            loans = account.loans.map { it.toEntity() },
            charges = account.balance?.charges.orEmpty().map { it.toEntity() },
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
        updateDates.setLastUpdate(UpdateTrigger.MANUAL, clock.instant())
        return id
    }

    /**
     * Stores what people changed in an account. A new name or avatar is just stored. A new library,
     * username or password is first signed in to through paper, as when adding an account; only
     * if the library accepts it is anything stored, and the account then becomes active with what
     * the library sent. Nothing changes if the account isn't stored (any more).
     *
     * @param password the new password, `null` to keep the stored one
     * @throws LibraryException if the library refuses the new credentials or can't be reached, or
     * with [LibraryError.MissingCredentials] if no password was given and the stored one can't be
     * read any more (ADR 0008)
     * @throws AccountExistsException if another account has the username at the library
     */
    suspend fun editAccount(
        id: Long,
        displayName: String,
        avatar: Avatar,
        libraryIdentifier: String,
        username: String,
        password: String?,
    ) {
        val stored = accountDao.accountById(id) ?: return
        val signInChanged = libraryIdentifier != stored.libraryIdentifier ||
            username != stored.username || password != null

        if (!signInChanged) {
            accountDao.updateDecoration(id, displayName, avatar.id)
            return
        }

        val other = accountDao.accountByUsername(libraryIdentifier, username)
        if (other != null && other.id != id) throw AccountExistsException()

        val newPassword = password
            ?: credentialStore.password(id)
            ?: throw LibraryException(LibraryError.MissingCredentials)
        val credentials = Credentials(username = username, password = newPassword)
        val account = loadForSignIn(libraryIdentifier, credentials)

        val updated = accountDao.updateSignIn(
            id = id,
            libraryIdentifier = libraryIdentifier,
            username = username,
            libraryAccountId = account.accountId,
            name = account.name,
            balanceCents = account.balance?.total?.cents,
            displayName = displayName,
            avatar = avatar.id,
            loans = account.loans.map { it.toEntity(accountId = id) },
            charges = account.balance?.charges.orEmpty().map { it.toEntity(accountId = id) },
        )
        if (updated && password != null) {
            credentialStore.savePassword(id, password)
        }
    }

    /**
     * Activates the account, so it is shown with its loans and updated again, after updating it
     * with its stored credentials, as iOS signs in to activate an account. Nothing changes if the
     * update fails.
     *
     * @throws LibraryException as [refresh] does
     */
    suspend fun activate(id: Long) {
        refresh(id)
        accountDao.updateActive(id, isActive = true)
    }

    /**
     * Deactivates the account: it is kept with its loans, charges and password, but not shown with
     * its loans nor updated until it is activated again.
     */
    suspend fun deactivate(id: Long) {
        accountDao.updateActive(id, isActive = false)
    }

    /**
     * Loads the account with the given ID again with its stored credentials and replaces its loans
     * and charges. An account whose library sends no balance any more has no charges afterwards.
     * Refreshing the demo account changes nothing, as on iOS.
     *
     * Does nothing if the account isn't stored, for example because it was deleted meanwhile.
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
            balanceCents = account.balance?.total?.cents,
            loans = account.loans.map { it.toEntity(accountId = id) },
            charges = account.balance?.charges.orEmpty().map { it.toEntity(accountId = id) },
        )
    }

    /**
     * Updates every active account at once, as `AccountUpdater` does on iOS. Each account is
     * updated in its own coroutine; one that fails doesn't stop or cancel the others, and its error
     * is in its result. Cancelling the call cancels them all.
     *
     * When at least one account was updated, the time is stored as the last update of [trigger].
     *
     * @return how each active account's update went, in the order the accounts were added; empty
     * when there is no active account
     */
    suspend fun refreshActiveAccounts(trigger: UpdateTrigger): List<AccountRefreshResult> {
        val accounts = accountDao.activeAccounts()
        if (accounts.isEmpty()) return emptyList()

        val results = coroutineScope {
            accounts.map { account -> async { refreshCatching(account) } }.awaitAll()
        }
        if (results.any { it.error == null }) {
            updateDates.setLastUpdate(trigger, clock.instant())
        }
        return results
    }

    /** The number of active accounts, which updating all accounts updates */
    suspend fun activeAccountCount(): Int = accountDao.activeAccounts().size

    /** When the accounts were last updated successfully, by people or by the app */
    suspend fun lastSuccessfulUpdate(): Instant? = updateDates.lastSuccessfulUpdate()

    /**
     * The ID of the loan with the given barcode in an active account, `null` if there is none, for
     * example to renew a loan from a reminder posted before the last update, which gave the loan
     * a new ID
     */
    suspend fun activeLoanId(barcode: String): Long? = accountDao.activeLoanIdByBarcode(barcode)

    /** The loan with the given ID, `null` while there is none, for example after a refresh */
    fun observeLoan(id: Long): Flow<Loan?> = accountDao.observeLoan(id).map { it?.toModel() }

    /**
     * The identifier of the library of the account the loan with the given ID is on, `null` while
     * there is no such loan, for example to bookmark the loan with its library
     */
    suspend fun libraryIdentifierOfLoan(loanId: Long): String? = accountDao.libraryIdentifierOfLoan(loanId)

    /**
     * Renews the loan with the given ID at its account's library with the stored credentials, and
     * stores the new due date, renewal count and renewability in that loan only; everything else
     * about the loan, and every other loan, stays as it was. A due date the library sent but that
     * can't be read keeps the old one.
     *
     * Renewing a loan of the demo account changes nothing, the loan keeps its due date, as on iOS
     * (`DatabaseConnection.renew`).
     *
     * @return the loan as it is stored after the renewal
     * @throws LibraryException if the library didn't renew the loan or can't be reached, with
     * [LibraryError.NotOnLoan] if the loan isn't stored (any more), or with
     * [LibraryError.MissingCredentials] if the password can't be read any more (ADR 0008)
     */
    suspend fun renew(id: Long): Loan {
        val entity = accountDao.loanById(id) ?: throw LibraryException(LibraryError.NotOnLoan)
        val stored = accountDao.accountById(entity.accountId)
            ?: throw LibraryException(LibraryError.NotOnLoan)
        val password = credentialStore.password(stored.id)
            ?: throw LibraryException(LibraryError.MissingCredentials)
        val credentials = Credentials(username = stored.username, password = password)
        val loan = entity.toModel()

        if (DemoAccount.matches(credentials)) return loan

        val renewed = paperGateway.renew(stored.libraryIdentifier, credentials, loan)
        val renewedLoan = loan.copy(
            dueDate = renewed.dueDate ?: loan.dueDate,
            renewalsCount = renewed.renewalsCount,
            canRenew = renewed.canRenew,
        )
        // Changes nothing if the account was refreshed or deleted meanwhile; the library renewed
        // the loan all the same.
        accountDao.updateRenewedLoan(
            id = id,
            dueDate = renewedLoan.dueDate?.toEpochDay(),
            renewalsCount = renewedLoan.renewalsCount,
            canRenew = renewedLoan.canRenew,
        )
        return renewedLoan
    }

    /**
     * Removes the account with the given ID from the device: the account, its loans, its charges
     * and its password.
     */
    suspend fun deleteAccount(id: Long) {
        // The password first, so it never stays behind without its account.
        credentialStore.deletePassword(id)
        accountDao.deleteAccount(id)
    }

    /** The account as the library sends it when signing in, the demo account without paper */
    private suspend fun loadForSignIn(
        libraryIdentifier: String,
        credentials: Credentials,
    ): Account =
        if (DemoAccount.matches(credentials)) {
            DemoAccount.account(today = LocalDate.now(clock))
        } else {
            paperGateway.signIn(libraryIdentifier, credentials)
        }

    private suspend fun refreshCatching(account: AccountEntity): AccountRefreshResult {
        val error = try {
            refresh(account.id)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: LibraryException) {
            e.error
        } catch (e: Exception) {
            LibraryError.Unknown(details = e.toString())
        }
        return AccountRefreshResult(
            accountId = account.id,
            title = account.displayName.ifBlank { account.name },
            error = error,
        )
    }
}
