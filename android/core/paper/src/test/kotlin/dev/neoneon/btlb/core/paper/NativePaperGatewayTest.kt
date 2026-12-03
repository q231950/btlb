package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Calls into the build machine's libpaper through JNA (the paperHostLibrary task builds it), with
 * calls that need no network (ADR 0013).
 */
class NativePaperGatewayTest {

    private val gateway = NativePaperGateway(ioDispatcher = Dispatchers.IO)

    @Test
    fun loadsTheLibrariesFromPaper() = runTest {
        val libraries = gateway.libraries()

        assertTrue(libraries.isNotEmpty())
        assertEquals(libraries.size, libraries.map { it.identifier }.toSet().size)

        val berlin = libraries.single { it.identifier == "BERLIN" }
        assertEquals("Berlin", berlin.name)
        assertEquals("Staatsbibliothek Preußischer Kulturbesitz", berlin.subtitle)
        assertTrue(berlin.enabledForLogin)
    }

    @Test
    fun signingInWithEmptyCredentialsIsMissingCredentials() = runTest {
        // paper refuses empty credentials for PAIA libraries before it reaches the library
        assertLibraryError(LibraryError.MissingCredentials) {
            gateway.signIn("BERLIN", Credentials(username = "", password = ""))
        }
    }

    @Test
    fun signingInToALibraryPaperDoesNotKnowIsNotSupported() = runTest {
        assertLibraryError(LibraryError.NotSupported) {
            gateway.signIn("NO-SUCH-LIBRARY", Credentials(username = "user", password = "password"))
        }
    }

    @Test
    fun renewingAPaiaLoanWithoutItsItemUriIsRefused() = runTest {
        // paper needs the item URI in the renewal token of a PAIA loan and refuses without it,
        // before it reaches the library
        assertLibraryError(LibraryError.RenewalRefused(reason = null)) {
            gateway.renew("BERLIN", Credentials(username = "user", password = "password"), loan())
        }
    }

    @Test
    fun renewingAtALibraryPaperDoesNotKnowIsNotSupported() = runTest {
        assertLibraryError(LibraryError.NotSupported) {
            gateway.renew("NO-SUCH-LIBRARY", Credentials(username = "user", password = "password"), loan())
        }
    }

    private fun loan() = Loan(
        title = "Effi Briest",
        author = "Theodor Fontane",
        barcode = "M12345",
        dueDate = null,
        canRenew = true,
        renewalsCount = 0,
        renewalToken = null,
        lockedByPreorder = false,
    )

    private suspend fun assertLibraryError(expected: LibraryError, block: suspend () -> Unit) {
        try {
            block()
            fail("Expected $expected")
        } catch (e: LibraryException) {
            assertEquals(expected, e.error)
        }
    }
}
