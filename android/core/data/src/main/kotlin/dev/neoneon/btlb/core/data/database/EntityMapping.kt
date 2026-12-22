package dev.neoneon.btlb.core.data.database

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.SignedInAccount
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

// Maps between Room's entities and core/model.

/** The soonest due first, loans without a due date last, then by title */
internal val loanOrder: Comparator<Loan> =
    compareBy<Loan>({ it.dueDate == null }, { it.dueDate }, { it.title })

/**
 * The oldest charge first, as iOS sorts them, charges without a day last, then by reason
 */
internal val chargeOrder: Comparator<Charge> =
    compareBy<Charge>({ it.date == null }, { it.date }, { it.reason })

internal fun AccountWithLoans.toModel(): SignedInAccount = SignedInAccount(
    id = account.id,
    libraryIdentifier = account.libraryIdentifier,
    username = account.username,
    account = Account(
        accountId = account.libraryAccountId,
        name = account.name,
        loans = loans.map { it.toModel() }.sortedWith(loanOrder),
        balance = balance(),
    ),
    displayName = account.displayName,
    avatar = Avatar.fromId(account.avatar),
    isActive = account.isActive,
)

/**
 * The balance of the account: its stored total and its charges, `null` if there is neither, as for
 * an account whose library sent no balance.
 */
private fun AccountWithLoans.balance(): Balance? {
    if (account.balanceCents == null && charges.isEmpty()) return null

    return Balance(
        total = account.balanceCents?.let { Euros(it) },
        charges = charges.map { it.toModel() }.sortedWith(chargeOrder),
    )
}

internal fun ChargeEntity.toModel(): Charge = Charge(
    reason = reason,
    item = item,
    date = date?.let(LocalDate::ofEpochDay),
    amount = Euros(amountCents),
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
 * The account entity for an account signed in to at the given library, active, with the given name
 * and avatar.
 */
internal fun Account.toEntity(
    libraryIdentifier: String,
    username: String,
    displayName: String,
    avatar: Avatar,
): AccountEntity = AccountEntity(
    libraryIdentifier = libraryIdentifier,
    username = username,
    libraryAccountId = accountId,
    name = name,
    balanceCents = balance?.total?.cents,
    displayName = displayName,
    avatar = avatar.id,
    isActive = true,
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

/**
 * The entity of a charge of the account with the given ID; like loans, the DAO sets the account ID
 * when it stores the charge.
 */
internal fun Charge.toEntity(accountId: Long = 0): ChargeEntity = ChargeEntity(
    accountId = accountId,
    reason = reason,
    item = item,
    date = date?.toEpochDay(),
    amountCents = amount.cents,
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

// Bookmarks

internal fun BookmarkWithInfos.toModel(): Bookmark = Bookmark(
    id = bookmark.id,
    identifier = bookmark.identifier,
    libraryIdentifier = bookmark.libraryIdentifier,
    title = bookmark.title,
    author = bookmark.author,
    barcode = bookmark.barcode,
    isbn = bookmark.isbn,
    shelfMark = bookmark.shelfMark,
    imageUrl = bookmark.imageUrl,
    createdAt = Instant.ofEpochMilli(bookmark.createdAt),
    source = BookmarkSource.entries.firstOrNull { it.name == bookmark.source } ?: BookmarkSource.SEARCH_RESULT,
    infos = infos
        .sortedBy { it.position }
        .map { CatalogEntry(label = it.label, value = it.value) },
)

internal fun BookmarkDraft.toEntity(createdAt: Instant): BookmarkEntity = BookmarkEntity(
    identifier = identifier,
    libraryIdentifier = libraryIdentifier,
    title = title,
    author = author,
    barcode = barcode,
    isbn = isbn,
    shelfMark = shelfMark,
    imageUrl = imageUrl,
    createdAt = createdAt.toEpochMilli(),
    source = source.name,
)

/** The information of a bookmark in the library's order; the DAO sets the bookmark ID. */
internal fun BookmarkDraft.infoEntities(): List<BookmarkInfoEntity> =
    infos.mapIndexed { position, info ->
        BookmarkInfoEntity(
            bookmarkId = 0,
            position = position,
            label = info.label,
            value = info.value,
        )
    }
