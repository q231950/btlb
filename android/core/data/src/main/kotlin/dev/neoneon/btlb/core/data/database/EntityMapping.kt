package dev.neoneon.btlb.core.data.database

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.SignedInAccount
import java.time.LocalDate

// Maps between Room's entities and core/model.

/** The soonest due first, loans without a due date last, then by title */
internal val loanOrder: Comparator<Loan> =
    compareBy<Loan>({ it.dueDate == null }, { it.dueDate }, { it.title })

internal fun AccountWithLoans.toModel(): SignedInAccount = SignedInAccount(
    id = account.id,
    libraryIdentifier = account.libraryIdentifier,
    username = account.username,
    account = Account(
        accountId = account.libraryAccountId,
        name = account.name,
        loans = loans.map { it.toModel() }.sortedWith(loanOrder),
    ),
)

internal fun LoanEntity.toModel(): Loan = Loan(
    title = title,
    author = author,
    barcode = barcode,
    dueDate = dueDate?.let(LocalDate::ofEpochDay),
    canRenew = canRenew,
    renewalsCount = renewalsCount,
    renewalToken = renewalToken,
    lockedByPreorder = lockedByPreorder,
)

/**
 * The account entity for an account signed in to at the given library.
 */
internal fun Account.toEntity(libraryIdentifier: String, username: String): AccountEntity =
    AccountEntity(
        libraryIdentifier = libraryIdentifier,
        username = username,
        libraryAccountId = accountId,
        name = name,
    )

/**
 * The entity of a loan of the account with the given ID. The DAO sets the account ID when it
 * stores the loan, so `0` is fine for a loan that is about to be stored with its account.
 */
internal fun Loan.toEntity(accountId: Long = 0): LoanEntity = LoanEntity(
    accountId = accountId,
    title = title,
    author = author,
    barcode = barcode,
    dueDate = dueDate?.toEpochDay(),
    canRenew = canRenew,
    renewalsCount = renewalsCount,
    renewalToken = renewalToken,
    lockedByPreorder = lockedByPreorder,
)
