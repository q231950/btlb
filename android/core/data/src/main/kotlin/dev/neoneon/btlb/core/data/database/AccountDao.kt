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
     * keeps its ID.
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
            updateAccount(account.copy(id = existing.id))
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
}
