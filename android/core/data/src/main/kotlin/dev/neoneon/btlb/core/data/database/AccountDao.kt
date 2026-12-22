package dev.neoneon.btlb.core.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/**
 * Accounts with their loans and charges. Screens observe the Flows; signing in and refreshing
 * write through the transactions below, so an account, its loans and its charges always change
 * together (ADR 0004).
 */
@Dao
abstract class AccountDao {

    /** Every account with its loans and charges, in the order they were added */
    @Transaction
    @Query("SELECT * FROM account ORDER BY id")
    abstract fun observeAccountsWithLoans(): Flow<List<AccountWithLoans>>

    /** The account with the given ID and its loans and charges, `null` while there is none */
    @Transaction
    @Query("SELECT * FROM account WHERE id = :id")
    abstract fun observeAccountWithLoans(id: Long): Flow<AccountWithLoans?>

    @Query("SELECT * FROM account WHERE id = :id")
    abstract suspend fun accountById(id: Long): AccountEntity?

    /** The active accounts, in the order they were added */
    @Query("SELECT * FROM account WHERE is_active = 1 ORDER BY id")
    abstract suspend fun activeAccounts(): List<AccountEntity>

    /**
     * Changes what the account is called and its avatar, and nothing else.
     *
     * @return the number of accounts changed, `0` if the account is gone
     */
    @Query("UPDATE account SET display_name = :displayName, avatar = :avatar WHERE id = :id")
    abstract suspend fun updateDecoration(id: Long, displayName: String, avatar: String): Int

    /**
     * Activates or deactivates the account, and changes nothing else.
     *
     * @return the number of accounts changed, `0` if the account is gone
     */
    @Query("UPDATE account SET is_active = :isActive WHERE id = :id")
    abstract suspend fun updateActive(id: Long, isActive: Boolean): Int

    @Query(
        "SELECT * FROM account WHERE library_identifier = :libraryIdentifier AND username = :username",
    )
    abstract suspend fun accountByUsername(
        libraryIdentifier: String,
        username: String,
    ): AccountEntity?

    /** The loan with the given ID, `null` while there is none */
    @Query("SELECT * FROM loan WHERE id = :id")
    abstract fun observeLoan(id: Long): Flow<LoanEntity?>

    @Query("SELECT * FROM loan WHERE id = :id")
    abstract suspend fun loanById(id: Long): LoanEntity?

    /**
     * The ID of the loan with the given barcode in an active account, `null` if there is none. A
     * loan keeps its barcode across updates, which give it a new ID.
     */
    @Query(
        "SELECT loan.id FROM loan INNER JOIN account ON loan.account_id = account.id " +
            "WHERE account.is_active = 1 AND loan.barcode = :barcode ORDER BY loan.id LIMIT 1",
    )
    abstract suspend fun activeLoanIdByBarcode(barcode: String): Long?

    /**
     * Stores what a renewal changed in the loan with the given ID, and nothing else.
     *
     * @return the number of loans changed, `0` if the loan is gone, for example because the account
     * was refreshed or signed out while it was being renewed
     */
    @Query(
        "UPDATE loan SET due_date = :dueDate, renewals_count = :renewalsCount, " +
            "can_renew = :canRenew WHERE id = :id",
    )
    abstract suspend fun updateRenewedLoan(
        id: Long,
        dueDate: Long?,
        renewalsCount: Int,
        canRenew: Boolean,
    ): Int

    /**
     * The identifier of the library of the account the loan with the given ID is on, `null` if
     * there is no such loan
     */
    @Query(
        "SELECT account.library_identifier FROM loan INNER JOIN account ON loan.account_id = account.id " +
            "WHERE loan.id = :loanId",
    )
    abstract suspend fun libraryIdentifierOfLoan(loanId: Long): String?

    /** The number of loans of all accounts */
    @Query("SELECT COUNT(*) FROM loan")
    abstract suspend fun loanCount(): Int

    @Insert
    abstract suspend fun insertAccount(account: AccountEntity): Long

    @Update
    abstract suspend fun updateAccount(account: AccountEntity)

    @Insert
    abstract suspend fun insertLoans(loans: List<LoanEntity>)

    @Query("DELETE FROM loan WHERE account_id = :accountId")
    abstract suspend fun deleteLoans(accountId: Long)

    @Insert
    abstract suspend fun insertCharges(charges: List<ChargeEntity>)

    @Query("DELETE FROM charge WHERE account_id = :accountId")
    abstract suspend fun deleteCharges(accountId: Long)

    /** The number of charges of all accounts */
    @Query("SELECT COUNT(*) FROM charge")
    abstract suspend fun chargeCount(): Int

    /** Removes the account; its loans and charges go with it. */
    @Query("DELETE FROM account WHERE id = :id")
    abstract suspend fun deleteAccount(id: Long)

    /**
     * Stores an account someone signed in to with its loans and charges. If the same username at
     * the same library is already stored, it is updated and its loans and charges replaced, and it
     * keeps its ID, its name and its avatar, and becomes active.
     *
     * @param loans the loans, whose [LoanEntity.accountId] is set here
     * @param charges the charges, whose [ChargeEntity.accountId] is set here
     * @return the ID of the account
     */
    @Transaction
    open suspend fun insertOrReplace(
        account: AccountEntity,
        loans: List<LoanEntity>,
        charges: List<ChargeEntity>,
    ): Long {
        val existing = accountByUsername(account.libraryIdentifier, account.username)
        val id = if (existing == null) {
            insertAccount(account.copy(id = 0))
        } else {
            updateAccount(
                account.copy(
                    id = existing.id,
                    displayName = existing.displayName,
                    avatar = existing.avatar,
                    isActive = true,
                ),
            )
            deleteLoans(existing.id)
            deleteCharges(existing.id)
            existing.id
        }
        insertLoans(loans.map { it.copy(id = 0, accountId = id) })
        insertCharges(charges.map { it.copy(id = 0, accountId = id) })
        return id
    }

    /**
     * Updates a stored account with what the library sent and replaces its loans and charges.
     *
     * @param balanceCents the total of the account's fees, see [AccountEntity.balanceCents]
     * @param loans the new loans, whose [LoanEntity.accountId] is set here
     * @param charges the new charges, whose [ChargeEntity.accountId] is set here
     * @return `false` if the account isn't stored (any more), for example after signing out while
     * it was being refreshed; nothing is written then
     */
    @Transaction
    open suspend fun updateFromLibrary(
        id: Long,
        name: String,
        libraryAccountId: String,
        balanceCents: Long?,
        loans: List<LoanEntity>,
        charges: List<ChargeEntity>,
    ): Boolean {
        val existing = accountById(id) ?: return false
        updateAccount(
            existing.copy(
                name = name,
                libraryAccountId = libraryAccountId,
                balanceCents = balanceCents,
            ),
        )
        deleteLoans(id)
        deleteCharges(id)
        insertLoans(loans.map { it.copy(id = 0, accountId = id) })
        insertCharges(charges.map { it.copy(id = 0, accountId = id) })
        return true
    }

    /**
     * Moves a stored account to another library or username, as edited, with what the library
     * sent when it was signed in to there: the account is updated, made active, and its loans and
     * charges replaced. It keeps its ID, so its password stays where it is.
     *
     * @param loans the new loans, whose [LoanEntity.accountId] is set here
     * @param charges the new charges, whose [ChargeEntity.accountId] is set here
     * @return `false` if the account isn't stored (any more); nothing is written then
     */
    @Transaction
    open suspend fun updateSignIn(
        id: Long,
        libraryIdentifier: String,
        username: String,
        libraryAccountId: String,
        name: String,
        balanceCents: Long?,
        displayName: String,
        avatar: String,
        loans: List<LoanEntity>,
        charges: List<ChargeEntity>,
    ): Boolean {
        val existing = accountById(id) ?: return false
        updateAccount(
            existing.copy(
                libraryIdentifier = libraryIdentifier,
                username = username,
                libraryAccountId = libraryAccountId,
                name = name,
                balanceCents = balanceCents,
                displayName = displayName,
                avatar = avatar,
                isActive = true,
            ),
        )
        deleteLoans(id)
        deleteCharges(id)
        insertLoans(loans.map { it.copy(id = 0, accountId = id) })
        insertCharges(charges.map { it.copy(id = 0, accountId = id) })
        return true
    }
}
