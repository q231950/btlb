package dev.neoneon.btlb.core.data.database

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.SignedInAccount
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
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
    shelfMark = shelfMark,
    volume = volume,
    coverUrl = coverUrl,
    extraInfo = loanInfosFromJson(extraInfo),
    id = id,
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
 * stores the loan, so `0` is fine for a loan that is about to be stored with its account. The
 * loan's own ID isn't taken: stored loans get a new one.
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
    shelfMark = shelfMark,
    volume = volume,
    coverUrl = coverUrl,
    extraInfo = extraInfo.toJson(),
)

/** The extra information as [LoanEntity.extraInfo] stores it, `null` if there is none */
internal fun List<LoanInfo>.toJson(): String? {
    if (isEmpty()) return null

    val array = JSONArray()
    forEach { info -> array.put(JSONObject().put("label", info.label).put("value", info.value)) }
    return array.toString()
}

/**
 * The extra information stored in [LoanEntity.extraInfo]. Something that can't be read is left
 * out rather than failing the whole loan.
 */
internal fun loanInfosFromJson(json: String?): List<LoanInfo> {
    if (json.isNullOrEmpty()) return emptyList()

    return try {
        val array = JSONArray(json)
        (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { info ->
                LoanInfo(label = info.optString("label"), value = info.optString("value"))
            }
        }
    } catch (e: JSONException) {
        emptyList()
    }
}
