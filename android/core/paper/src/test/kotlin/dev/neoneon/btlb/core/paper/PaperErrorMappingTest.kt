package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.paper.PaperException
import org.junit.Assert.assertEquals
import org.junit.Test

/** Maps errors built in the test; no libpaper is loaded. */
class PaperErrorMappingTest {

    @Test
    fun wrongCredentialsAreIncorrectCredentials() {
        assertEquals(LibraryError.IncorrectCredentials, PaperException.IncorrectCredentials().toLibraryError())
        assertEquals(LibraryError.IncorrectCredentials, PaperException.IsInvalidBrwrNum().toLibraryError())
    }

    @Test
    fun badInputForCredentialsIsMissingCredentials() {
        assertEquals(LibraryError.MissingCredentials, PaperException.CredentialsBadInput().toLibraryError())
    }

    @Test
    fun librariesPaperCantSignInToAreNotSupported() {
        assertEquals(LibraryError.NotSupported, PaperException.NotImplementedException().toLibraryError())
        assertEquals(LibraryError.NotSupported, PaperException.LibraryNotSupportedException().toLibraryError())
    }

    @Test
    fun aLibraryThatDoesNotAnswerIsUnavailable() {
        assertEquals(LibraryError.LibraryUnavailable, PaperException.LoginCurrentlyNotPossible().toLibraryError())
        assertEquals(LibraryError.LibraryUnavailable, PaperException.FailedToGetSessionTokenResponse().toLibraryError())
        assertEquals(LibraryError.LibraryUnavailable, PaperException.ErrorGettingResourceResponse().toLibraryError())
    }

    @Test
    fun requestAndIoErrorsAreNetworkErrorsWithTheirMessage() {
        assertEquals(
            LibraryError.Network(details = "error sending request"),
            PaperException.ReqwestException("error sending request").toLibraryError(),
        )
        assertEquals(
            LibraryError.Network(details = "connection reset"),
            PaperException.IoException("connection reset").toLibraryError(),
        )
    }

    @Test
    fun errorsWithAMessageKeepTheMessage() {
        assertEquals(
            LibraryError.Unknown(details = "something"),
            PaperException.ErrorWithMessage("something").toLibraryError(),
        )
        assertEquals(
            LibraryError.Unknown(details = "unexpected tag"),
            PaperException.ParserException("unexpected tag").toLibraryError(),
        )
    }

    @Test
    fun otherPaperErrorsAreUnknownWithTheirName() {
        assertEquals(
            LibraryError.Unknown(details = "FailedToParseLoans"),
            PaperException.FailedToParseLoans().toLibraryError(),
        )
    }

    @Test
    fun errorsFromOutsidePaperAreUnknown() {
        assertEquals(
            LibraryError.Unknown(details = "boom"),
            IllegalStateException("boom").toLibraryError(),
        )
    }
}
