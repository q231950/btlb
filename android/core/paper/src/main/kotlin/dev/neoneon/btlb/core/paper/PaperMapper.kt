package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Availability
import dev.neoneon.btlb.core.model.AvailabilityState
import dev.neoneon.btlb.core.model.AvailabilityStatus
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.DueDate
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultDetail
import dev.neoneon.btlb.core.model.SearchResultPage
import dev.neoneon.paper.PaperException
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import dev.neoneon.paper.Account as PaperAccount
import dev.neoneon.paper.Availability as PaperAvailability
import dev.neoneon.paper.AvailabilityStatus as PaperAvailabilityStatus
import dev.neoneon.paper.Balance as PaperBalance
import dev.neoneon.paper.Charge as PaperCharge
import dev.neoneon.paper.Library as PaperLibrary
import dev.neoneon.paper.Loan as PaperLoan
import dev.neoneon.paper.SearchResultDetail as PaperSearchResultDetail
import dev.neoneon.paper.SearchResultList as PaperSearchResultList
import dev.neoneon.paper.SearchResultListItem as PaperSearchResultListItem

// Maps paper's records and errors to core/model, like PaperMapper.swift does on iOS.

internal fun PaperLibrary.toModel(): Library = Library(
    identifier = identifier,
    name = name,
    subtitle = subtitle,
    enabledForLogin = enabledForLogin,
    enabledForSearch = enabledForSearch,
)

internal fun PaperAccount.toModel(): Account = Account(
    accountId = accountId,
    name = name,
    loans = loans.loans.map { it.toModel() },
    balance = balance?.toModel(),
)

/**
 * The fees of an account. The total is read like `String+CurrencyConversion.swift` reads it on
 * iOS, see [Euros.parse].
 */
internal fun PaperBalance.toModel(): Balance = Balance(
    total = Euros.parse(total),
    charges = charges.map { it.toModel() },
)

/**
 * A fee as `UpdateAccountUsecase.swift` stores it on iOS: the reason, the day and what is still
 * owed (paper's `amount_owed`), and also the item the fee is for. paper has no reason for some
 * fees: PAIA's reason falls back to the item there, Hamburg's stays empty.
 */
internal fun PaperCharge.toModel(): Charge = Charge(
    reason = reason.trim(),
    item = item.trim(),
    date = chargeDate(timestamp),
    amount = Euros.of(amountOwed),
)

/** The zone of the libraries, which are all in Germany */
private val libraryZone: ZoneId = ZoneId.of("Europe/Berlin")

/**
 * The day of a fee from paper's timestamp in seconds, in the libraries' zone, `null` for `0`, which
 * paper sends when the library gave no date. Hamburg's fees are at midnight UTC of their day, PAIA's
 * at the moment they were charged, which can be just after midnight in Germany and still the day
 * before in UTC. A timestamp too far off to be a day is no date either.
 */
internal fun chargeDate(timestamp: Long): LocalDate? {
    if (timestamp == 0L) return null

    return try {
        Instant.ofEpochSecond(timestamp).atZone(libraryZone).toLocalDate()
    } catch (e: DateTimeException) {
        null
    }
}

/**
 * The loan with its details, as `UpdateAccountUsecase.swift` stores them on iOS: the shelf mark
 * from the details' signature, the cover from their small image, their data entries as extra
 * information. paper's loans have no volume, so [Loan.volume] stays empty, as on iOS.
 */
internal fun PaperLoan.toModel(): Loan = Loan(
    title = title,
    author = author,
    barcode = itemNumber,
    dueDate = DueDate.parse(dateDue),
    canRenew = canRenew,
    renewalsCount = renewalsCount.toInt(),
    renewalToken = renewalToken,
    lockedByPreorder = lockedByPreorder,
    shelfMark = details.signature?.takeIf { it.isNotBlank() },
    volume = null,
    coverUrl = details.smallImageUrl?.takeIf { it.isNotBlank() },
    extraInfo = details.dataEntries.map { LoanInfo(label = it.label, value = it.value) },
)

/**
 * What a renewal changed, as `RenewUseCase.swift` takes it from paper's renewed loan: due date,
 * renewal count and whether the loan can be renewed again. paper's renewed loans have no details.
 */
internal fun PaperLoan.toRenewedLoan(): RenewedLoan = RenewedLoan(
    dueDate = DueDate.parse(dateDue),
    renewalsCount = renewalsCount.toInt(),
    canRenew = canRenew,
)

/**
 * A page of results as `SearchResultList.asSearchResultList` maps it on iOS. Missing texts become
 * empty ones; addresses that are empty are none.
 */
internal fun PaperSearchResultList.toModel(): SearchResultPage = SearchResultPage(
    text = text,
    nextPageUrl = nextPageUrl?.takeIf { it.isNotBlank() },
    resultCount = resultCount.toInt(),
    results = items.map { it.toModel() },
)

internal fun PaperSearchResultListItem.toModel(): SearchResult = SearchResult(
    identifier = identifier,
    title = title.orEmpty().trim(),
    subtitle = subtitle.orEmpty().trim(),
    number = itemNumber.orEmpty().trim(),
    detailUrl = detailUrl?.takeIf { it.isNotBlank() },
    coverUrl = coverImageUrl?.takeIf { it.isNotBlank() },
)

/**
 * The details of a search result as `SearchResultDetail.asSearchResultDetail` maps them on iOS,
 * with the availability summed up by paper ([status]). Entries without a value are left out.
 */
internal fun PaperSearchResultDetail.toModel(status: PaperAvailabilityStatus): SearchResultDetail =
    SearchResultDetail(
        title = mediumTitle?.takeIf { it.isNotBlank() },
        author = mediumAuthor?.takeIf { it.isNotBlank() },
        fullTitle = fullTitle?.takeIf { it.isNotBlank() },
        coverUrl = smallImageUrl?.takeIf { it.isNotBlank() },
        shelfMark = signature?.takeIf { it.isNotBlank() },
        entries = dataEntries
            .filter { it.value.isNotBlank() }
            .map { CatalogEntry(label = it.label, value = it.value) },
        hint = hint?.takeIf { it.isNotBlank() },
        availabilities = availability.availabilities.map { it.toModel() },
        status = status.toModel(),
    )

internal fun PaperAvailability.toModel(): Availability = when (this) {
    is PaperAvailability.Available -> Availability(v1.name, AvailabilityState.AVAILABLE)
    is PaperAvailability.NotAvailable -> Availability(v1.name, AvailabilityState.NOT_AVAILABLE)
    is PaperAvailability.Unknown -> Availability(v1.name, AvailabilityState.UNKNOWN)
}

/**
 * paper's `AvailabilityStatus` has three variants without data. uniffi turns such an enum into a
 * Kotlin enum class or a sealed class depending on how it is declared in Rust, which can't be told
 * without the generated bindings, so the variant is read by name, whichever it is: `ALL_AVAILABLE`
 * or `AllAvailable`. Like iOS, anything else is no availability. `NativePaperGatewayTest`
 * checks it against the real bindings.
 */
internal fun PaperAvailabilityStatus.toModel(): AvailabilityStatus {
    val variant: Any = this
    val name = (if (variant is Enum<*>) variant.name else variant.javaClass.simpleName)
        .replace("_", "")
        .lowercase()

    return when (name) {
        "allavailable" -> AvailabilityStatus.ALL_AVAILABLE
        "someavailable" -> AvailabilityStatus.SOME_AVAILABLE
        else -> AvailabilityStatus.NONE_AVAILABLE
    }
}

/**
 * The [LibraryError] for an error of a call into paper. Every case of paper's `PaperError` is
 * listed, so a new one doesn't go unnoticed.
 */
internal fun Throwable.toLibraryError(): LibraryError = when (this) {
    is PaperException -> paperErrorToLibraryError()
    else -> LibraryError.Unknown(details = message ?: javaClass.name)
}

/**
 * The [LibraryError] for an error of paper's `RenewalService.renew`. The library's refusals become
 * [LibraryError.RenewalRefused], with the library's reason where it gives one (PAIA's `error` of
 * the renewed document arrives as `ErrorWithMessage`); everything else is mapped as for any call.
 */
internal fun Throwable.toRenewalError(): LibraryError = when (this) {
    is PaperException.FailedToRenew,
    is PaperException.MissingRenewalToken,
    -> LibraryError.RenewalRefused(reason = null)

    is PaperException.ErrorWithMessage ->
        LibraryError.RenewalRefused(reason = v1.takeIf { it.isNotBlank() })

    is PaperException.FailedToRenewLoanBecauseItIsNotLoaned -> LibraryError.NotOnLoan

    else -> toLibraryError()
}

private fun PaperException.paperErrorToLibraryError(): LibraryError = when (this) {
    is PaperException.IncorrectCredentials,
    is PaperException.IsInvalidBrwrNum,
    -> LibraryError.IncorrectCredentials

    is PaperException.CredentialsBadInput -> LibraryError.MissingCredentials

    is PaperException.NotImplementedException,
    is PaperException.LibraryNotSupportedException,
    -> LibraryError.NotSupported

    is PaperException.LoginCurrentlyNotPossible,
    is PaperException.FailedToReadSessionTokenResponseBody,
    is PaperException.FailedToGetSessionTokenResponse,
    is PaperException.FailedToGetRequestToken,
    is PaperException.FailedToGetResourceResponseContent,
    is PaperException.ErrorGettingResourceResponse,
    -> LibraryError.LibraryUnavailable

    is PaperException.ReqwestException -> LibraryError.Network(details = v1)
    is PaperException.IoException -> LibraryError.Network(details = v1)

    is PaperException.ParserException -> LibraryError.Unknown(details = v1)
    is PaperException.ErrorWithMessage -> LibraryError.Unknown(details = v1)

    is PaperException.GeneralException,
    is PaperException.SearchFailed,
    is PaperException.FailedToRenew,
    is PaperException.RenewalTokenParserFailedToParseToken,
    is PaperException.MissingRenewalToken,
    is PaperException.FailedToParseRenewedLoan,
    is PaperException.FailedToParseLoans,
    is PaperException.FailedToRenewLoanBecauseItIsNotLoaned,
    is PaperException.FailedToCreateAccountInfoFromXml,
    is PaperException.ParseErrorAccountInfoName,
    is PaperException.ParseErrorAccountInfoAccountId,
    is PaperException.ParseErrorAccountInfoAddress,
    is PaperException.ParseErrorAccountInfoEmail,
    is PaperException.ParseErrorAccountInfoPhone,
    is PaperException.ParseErrorAccountInfoServiceStatus,
    is PaperException.ParseErrorSearchResultDetail,
    is PaperException.ParseErrorAccountInfoServiceChargeInfo,
    is PaperException.ParseErrorAccountInfoServiceChargeAmount,
    is PaperException.ParseErrorAccountInfoBalance,
    is PaperException.ErrorParsingUrl,
    -> LibraryError.Unknown(details = javaClass.simpleName)
}
