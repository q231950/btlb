package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.DueDate
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.paper.PaperException
import dev.neoneon.paper.Account as PaperAccount
import dev.neoneon.paper.Library as PaperLibrary
import dev.neoneon.paper.Loan as PaperLoan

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
)

internal fun PaperLoan.toModel(): Loan = Loan(
    title = title,
    author = author,
    barcode = itemNumber,
    dueDate = DueDate.parse(dateDue),
    canRenew = canRenew,
    renewalsCount = renewalsCount.toInt(),
    renewalToken = renewalToken,
    lockedByPreorder = lockedByPreorder,
)

/**
 * The [LibraryError] for an error of a call into paper. Every case of paper's `PaperError` is
 * listed, so a new one doesn't go unnoticed.
 */
internal fun Throwable.toLibraryError(): LibraryError = when (this) {
    is PaperException -> paperErrorToLibraryError()
    else -> LibraryError.Unknown(details = message ?: javaClass.name)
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
