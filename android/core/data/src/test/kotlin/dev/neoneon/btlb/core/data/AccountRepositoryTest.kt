package dev.neoneon.btlb.core.data

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * [AccountRepository] with the fake gateway and an in-memory database (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class AccountRepositoryTest {

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 11, 3)
    private val clock: Clock =
        Clock.fixed(ZonedDateTime.of(today.atTime(12, 0), zone).toInstant(), zone)

    private val library = TestData.berlin.identifier
    private val credentials = TestData.credentials

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var credentialStore: FakeCredentialStore
    private lateinit var repository: AccountRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        repository = AccountRepository(database.accountDao(), gateway, credentialStore, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun accounts(): List<SignedInAccount> = repository.observeAccounts().first()

    // Signing in

    @Test
    fun signingInStoresTheAccountWithItsLoansAndPassword() = runTest {
        val account = TestData.account()
        gateway.addAccount(library, credentials, account)

        val id = repository.signIn(library, credentials)

        val stored = repository.observeAccount(id).first()
        assertEquals(id, stored?.id)
        assertEquals(library, stored?.libraryIdentifier)
        assertEquals(credentials.username, stored?.username)
        assertEquals(account.accountId, stored?.account?.accountId)
        assertEquals(account.name, stored?.account?.name)
        assertEquals(account.loans.toSet(), stored?.account?.loans?.toSet())
        assertEquals(mapOf(id to credentials.password), credentialStore.passwords)
        assertEquals(listOf(library to credentials), gateway.signInCalls)
    }

    @Test
    fun loansComeSoonestDueFirstAndThoseWithoutDueDateLast() = runTest {
        val loans = listOf(
            TestData.loan(title = "Without due date", barcode = "M1", dueDate = null),
            TestData.loan(title = "Later", barcode = "M2", dueDate = today.plusDays(10)),
            TestData.loan(title = "Overdue", barcode = "M3", dueDate = today.minusDays(2)),
            TestData.loan(title = "Soon", barcode = "M4", dueDate = today.plusDays(1)),
        )
        gateway.addAccount(library, credentials, TestData.account(loans = loans))

        val id = repository.signIn(library, credentials)

        val titles = repository.observeAccount(id).first()?.account?.loans?.map { it.title }
        assertEquals(listOf("Overdue", "Soon", "Later", "Without due date"), titles)
    }

    @Test
    fun signingInWithWrongCredentialsStoresNothing() = runTest {
        gateway.addAccount(library, credentials, TestData.account())

        assertLibraryError(LibraryError.IncorrectCredentials) {
            repository.signIn(library, credentials.copy(password = "wrong"))
        }

        assertNothingStored()
    }

    @Test
    fun aLibraryThatIsDownLeavesNothingStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        gateway.error = LibraryError.LibraryUnavailable

        assertLibraryError(LibraryError.LibraryUnavailable) {
            repository.signIn(library, credentials)
        }

        assertNothingStored()
    }

    @Test
    fun noNetworkLeavesNothingStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        gateway.error = LibraryError.Network(details = "offline")

        assertLibraryError(LibraryError.Network(details = "offline")) {
            repository.signIn(library, credentials)
        }

        assertNothingStored()
    }

    @Test
    fun aPasswordThatCantBeStoredLeavesNothingStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        credentialStore.saveError = IOException("disk full")

        try {
            repository.signIn(library, credentials)
            fail("Expected the error of the credential store")
        } catch (e: IOException) {
            assertEquals("disk full", e.message)
        }

        assertNothingStored()
    }

    @Test
    fun signingInAgainUpdatesTheAccountInsteadOfAddingIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.signIn(library, credentials)

        val newCredentials = credentials.copy(password = "new secret")
        val newLoans = listOf(TestData.loan(title = "Faust", barcode = "M9"))
        gateway.addAccount(library, newCredentials, TestData.account(loans = newLoans))
        val idAfterSigningInAgain = repository.signIn(library, newCredentials)

        assertEquals(id, idAfterSigningInAgain)
        assertEquals(listOf(newLoans), accounts().map { it.account.loans })
        assertEquals(mapOf(id to "new secret"), credentialStore.passwords)
    }

    @Test
    fun accountsAtSeveralLibrariesAreKeptApart() = runTest {
        val hamburg = TestData.hamburg.identifier
        val berlinLoans = listOf(TestData.loan(title = "Effi Briest", barcode = "B1"))
        val hamburgLoans = listOf(TestData.loan(title = "Faust", barcode = "H1"))
        gateway.addAccount(library, credentials, TestData.account(loans = berlinLoans))
        gateway.addAccount(hamburg, credentials, TestData.account(loans = hamburgLoans))

        val berlinId = repository.signIn(library, credentials)
        val hamburgId = repository.signIn(hamburg, credentials)

        assertNotEquals(berlinId, hamburgId)
        assertEquals(listOf(berlinLoans, hamburgLoans), accounts().map { it.account.loans })
    }

    // Demo account

    @Test
    fun theDemoAccountSignsInAtAnyLibraryWithoutPaper() = runTest {
        val demo = Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD)

        val id = repository.signIn(TestData.hamburg.identifier, demo)

        val stored = repository.observeAccount(id).first()
        assertEquals(TestData.hamburg.identifier, stored?.libraryIdentifier)
        assertEquals("Demo", stored?.account?.name)
        assertEquals(
            DemoAccount.account(today).loans.sortedBy { it.dueDate?.toEpochDay() },
            stored?.account?.loans,
        )
        assertEquals(mapOf(id to DemoAccount.PASSWORD), credentialStore.passwords)
        assertTrue(gateway.signInCalls.isEmpty())
    }

    @Test
    fun refreshingTheDemoAccountChangesNothing() = runTest {
        val demo = Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD)
        val id = repository.signIn(library, demo)
        val before = repository.observeAccount(id).first()

        repository.refresh(id)

        assertEquals(before, repository.observeAccount(id).first())
        assertTrue(gateway.fetchAccountCalls.isEmpty())
    }

    // Refreshing

    @Test
    fun refreshingReplacesTheLoansWithTheStoredCredentials() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.signIn(library, credentials)

        val newLoans = listOf(TestData.loan(title = "Der Schimmelreiter", barcode = "M7"))
        val refreshed = TestData.account(name = "Erika M.", loans = newLoans)
        gateway.addAccount(library, credentials, refreshed)
        repository.refresh(id)

        val stored = repository.observeAccount(id).first()
        assertEquals("Erika M.", stored?.account?.name)
        assertEquals(newLoans, stored?.account?.loans)
        assertEquals(listOf(library to credentials), gateway.fetchAccountCalls)
        assertEquals(newLoans.size, database.accountDao().loanCount())
    }

    @Test
    fun aFailedRefreshKeepsTheLoans() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.signIn(library, credentials)
        val before = repository.observeAccount(id).first()

        gateway.error = LibraryError.LibraryUnavailable
        assertLibraryError(LibraryError.LibraryUnavailable) { repository.refresh(id) }

        assertEquals(before, repository.observeAccount(id).first())
    }

    @Test
    fun refreshingWithoutAPasswordAsksForIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.signIn(library, credentials)
        credentialStore.deletePassword(id)

        assertLibraryError(LibraryError.MissingCredentials) { repository.refresh(id) }

        assertTrue(gateway.fetchAccountCalls.isEmpty())
    }

    @Test
    fun refreshingAnAccountThatIsGoneDoesNothing() = runTest {
        repository.refresh(id = 42)

        assertTrue(gateway.fetchAccountCalls.isEmpty())
        assertTrue(accounts().isEmpty())
    }

    // Signing out

    @Test
    fun signingOutRemovesTheAccountItsLoansAndItsPassword() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.signIn(library, credentials)

        repository.signOut(id)

        assertNull(repository.observeAccount(id).first())
        assertNothingStored()
    }

    @Test
    fun signingOutKeepsTheOtherAccounts() = runTest {
        val hamburg = TestData.hamburg.identifier
        gateway.addAccount(library, credentials, TestData.account())
        gateway.addAccount(hamburg, credentials, TestData.account())
        val berlinId = repository.signIn(library, credentials)
        val hamburgId = repository.signIn(hamburg, credentials)

        repository.signOut(berlinId)

        assertEquals(listOf(hamburgId), accounts().map { it.id })
        assertEquals(setOf(hamburgId), credentialStore.passwords.keys)
        assertEquals(TestData.account().loans.size, database.accountDao().loanCount())
    }

    private suspend fun assertNothingStored() {
        assertTrue(accounts().isEmpty())
        assertEquals(0, database.accountDao().loanCount())
        assertTrue(credentialStore.passwords.isEmpty())
    }

    private suspend fun assertLibraryError(expected: LibraryError, block: suspend () -> Unit) {
        try {
            block()
            fail("Expected $expected")
        } catch (e: LibraryException) {
            assertEquals(expected, e.error)
        }
    }
}
