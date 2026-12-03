package dev.neoneon.btlb.core.data

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.withoutIds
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
        assertEquals(account.loans.toSet(), stored?.account?.loans?.withoutIds()?.toSet())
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
        assertEquals(listOf(newLoans), accounts().map { it.account.loans.withoutIds() })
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
        assertEquals(
            listOf(berlinLoans, hamburgLoans),
            accounts().map { it.account.loans.withoutIds() },
        )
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
            stored?.account?.loans?.withoutIds(),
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
        assertEquals(newLoans, stored?.account?.loans?.withoutIds())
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

    // Loan details

    @Test
    fun loansAreStoredWithTheirDetails() = runTest {
        val loan = TestData.loan(
            barcode = "M1",
            shelfMark = "DE 5 FON",
            volume = "2",
            coverUrl = "https://example.org/cover.jpg",
            extraInfo = listOf(
                LoanInfo(label = "Standort", value = "Erwachsenenbibliothek"),
                LoanInfo(label = "Hinweis", value = "Mit \"Beilage\", 2 CDs"),
            ),
        )
        gateway.addAccount(library, credentials, TestData.account(loans = listOf(loan)))

        val id = repository.signIn(library, credentials)

        val stored = repository.observeAccount(id).first()?.account?.loans?.single()
        assertEquals(loan, stored?.copy(id = 0))
        assertEquals(stored, stored?.id?.let { repository.observeLoan(it).first() })
    }

    @Test
    fun aLoanThatIsGoneIsNull() = runTest {
        assertNull(repository.observeLoan(id = 42).first())
    }

    // Charges

    @Test
    fun signingInStoresTheBalanceWithItsCharges() = runTest {
        val balance = TestData.balance(
            listOf(
                TestData.charge(reason = "Säumnisgebühr", item = "Effi Briest", amount = Euros(150)),
                TestData.charge(reason = "Vormerkgebühr", item = "", date = null, amount = Euros.ZERO),
            ),
        )
        gateway.addAccount(library, credentials, TestData.account(balance = balance))

        val id = repository.signIn(library, credentials)

        assertEquals(balance, repository.observeAccount(id).first()?.account?.balance)
        assertEquals(2, database.accountDao().chargeCount())
    }

    @Test
    fun chargesComeOldestFirstAndThoseWithoutADayLast() = runTest {
        val charges = listOf(
            TestData.charge(reason = "Without day", date = null),
            TestData.charge(reason = "Newer", date = today),
            TestData.charge(reason = "Older", date = today.minusDays(30)),
        )
        val balance = TestData.balance(charges)
        gateway.addAccount(library, credentials, TestData.account(balance = balance))

        val id = repository.signIn(library, credentials)

        val stored = repository.observeAccount(id).first()?.account?.balance
        val reasons = stored?.charges?.map { it.reason }
        assertEquals(listOf("Older", "Newer", "Without day"), reasons)
    }

    @Test
    fun anAccountWithoutBalanceHasNone() = runTest {
        gateway.addAccount(library, credentials, TestData.account(balance = null))

        val id = repository.signIn(library, credentials)

        assertNull(repository.observeAccount(id).first()?.account?.balance)
    }

    @Test
    fun aTotalThatCantBeReadKeepsTheCharges() = runTest {
        val balance = Balance(total = null, charges = listOf(TestData.charge()))
        gateway.addAccount(library, credentials, TestData.account(balance = balance))

        val id = repository.signIn(library, credentials)

        assertEquals(balance, repository.observeAccount(id).first()?.account?.balance)
    }

    @Test
    fun aBalanceWithoutChargesKeepsItsTotal() = runTest {
        val balance = Balance(total = Euros.ZERO, charges = emptyList())
        gateway.addAccount(library, credentials, TestData.account(balance = balance))

        val id = repository.signIn(library, credentials)

        assertEquals(balance, repository.observeAccount(id).first()?.account?.balance)
    }

    @Test
    fun signingInAgainReplacesTheCharges() = runTest {
        val oldBalance = TestData.balance(
            listOf(TestData.charge(reason = "Säumnisgebühr"), TestData.charge(reason = "Mahngebühr")),
        )
        gateway.addAccount(library, credentials, TestData.account(balance = oldBalance))
        val id = repository.signIn(library, credentials)

        val newBalance = TestData.balance(listOf(TestData.charge(reason = "Vormerkgebühr")))
        gateway.addAccount(library, credentials, TestData.account(balance = newBalance))
        repository.signIn(library, credentials)

        assertEquals(newBalance, repository.observeAccount(id).first()?.account?.balance)
        assertEquals(1, database.accountDao().chargeCount())
    }

    @Test
    fun refreshingReplacesTheCharges() = runTest {
        val oldBalance = TestData.balance(
            listOf(TestData.charge(reason = "Säumnisgebühr"), TestData.charge(reason = "Mahngebühr")),
        )
        gateway.addAccount(library, credentials, TestData.account(balance = oldBalance))
        val id = repository.signIn(library, credentials)

        val newBalance = TestData.balance(
            listOf(TestData.charge(reason = "Vormerkgebühr", amount = Euros(300))),
        )
        gateway.addAccount(library, credentials, TestData.account(balance = newBalance))
        repository.refresh(id)

        assertEquals(newBalance, repository.observeAccount(id).first()?.account?.balance)
        assertEquals(1, database.accountDao().chargeCount())
    }

    @Test
    fun aRefreshWithoutBalanceRemovesTheCharges() = runTest {
        gateway.addAccount(library, credentials, TestData.account(balance = TestData.balance()))
        val id = repository.signIn(library, credentials)

        gateway.addAccount(library, credentials, TestData.account(balance = null))
        repository.refresh(id)

        assertNull(repository.observeAccount(id).first()?.account?.balance)
        assertEquals(0, database.accountDao().chargeCount())
    }

    @Test
    fun aFailedRefreshKeepsTheCharges() = runTest {
        gateway.addAccount(library, credentials, TestData.account(balance = TestData.balance()))
        val id = repository.signIn(library, credentials)

        gateway.error = LibraryError.LibraryUnavailable
        assertLibraryError(LibraryError.LibraryUnavailable) { repository.refresh(id) }

        assertEquals(TestData.balance(), repository.observeAccount(id).first()?.account?.balance)
    }

    @Test
    fun chargesOfSeveralAccountsAreKeptApart() = runTest {
        val hamburg = TestData.hamburg.identifier
        val berlinBalance = TestData.balance(listOf(TestData.charge(reason = "Mahngebühr")))
        gateway.addAccount(library, credentials, TestData.account(balance = berlinBalance))
        gateway.addAccount(hamburg, credentials, TestData.account(balance = null))
        val berlinId = repository.signIn(library, credentials)
        val hamburgId = repository.signIn(hamburg, credentials)

        repository.refresh(hamburgId)

        assertEquals(berlinBalance, repository.observeAccount(berlinId).first()?.account?.balance)
        assertNull(repository.observeAccount(hamburgId).first()?.account?.balance)
    }

    @Test
    fun theDemoAccountHasItsCharge() = runTest {
        val demo = Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD)

        val id = repository.signIn(library, demo)

        val balance = repository.observeAccount(id).first()?.account?.balance
        assertEquals(DemoAccount.account(today).balance, balance)
        assertEquals("Säumnisgebühr", balance?.charges?.single()?.reason)
    }

    // Renewing

    @Test
    fun renewingUpdatesOnlyThatLoan() = runTest {
        // The same loans in two accounts, so only the loan's ID tells them apart
        val loans = listOf(
            TestData.loan(
                title = "Effi Briest",
                barcode = "M1",
                dueDate = today,
                renewalToken = "t1",
                shelfMark = "DE 5 FON",
                extraInfo = listOf(LoanInfo(label = "Standort", value = "Erwachsenenbibliothek")),
            ),
            TestData.loan(title = "Der Process", barcode = "M2", dueDate = today, renewalToken = "t2"),
        )
        val hamburg = TestData.hamburg.identifier
        gateway.addAccount(library, credentials, TestData.account(loans = loans))
        gateway.addAccount(hamburg, credentials, TestData.account(loans = loans))
        val berlinId = repository.signIn(library, credentials)
        repository.signIn(hamburg, credentials)
        val before = accounts()
        val effi = before.single { it.id == berlinId }.account.loans.single { it.barcode == "M1" }
        val newDueDate = today.plusDays(28)
        val renewal = RenewedLoan(dueDate = newDueDate, renewalsCount = 1, canRenew = false)
        gateway.addRenewal(library, "M1", renewal)

        val renewed = repository.renew(effi.id)

        val expected = effi.copy(dueDate = newDueDate, renewalsCount = 1, canRenew = false)
        assertEquals(expected, renewed)
        assertEquals(expected, repository.observeLoan(effi.id).first())
        val expectedAccounts = before.map { account ->
            account.account.loans.map { if (it.id == effi.id) expected else it }
        }
        assertEquals(expectedAccounts, accounts().map { it.account.loans })
        assertEquals(
            listOf(FakePaperGateway.RenewCall(library, credentials, effi)),
            gateway.renewCalls,
        )
    }

    @Test
    fun aRenewedDueDateThatCantBeReadKeepsTheOldOne() = runTest {
        val loans = listOf(TestData.loan(barcode = "M1"))
        gateway.addAccount(library, credentials, TestData.account(loans = loans))
        val id = repository.signIn(library, credentials)
        val loan = repository.observeAccount(id).first()!!.account.loans.single()
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = null, renewalsCount = 1, canRenew = true))

        val renewed = repository.renew(loan.id)

        assertEquals(loan.copy(renewalsCount = 1), renewed)
        assertEquals(loan.copy(renewalsCount = 1), repository.observeLoan(loan.id).first())
    }

    @Test
    fun aRenewalTheLibraryRefusesKeepsTheLoan() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.signIn(library, credentials)
        val before = repository.observeAccount(id).first()
        val loan = before!!.account.loans.first()
        gateway.renewError = LibraryError.RenewalRefused(reason = "vorgemerkt")

        assertLibraryError(LibraryError.RenewalRefused(reason = "vorgemerkt")) { repository.renew(loan.id) }

        assertEquals(before, repository.observeAccount(id).first())
    }

    @Test
    fun renewingWithoutAPasswordAsksForIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.signIn(library, credentials)
        val loan = repository.observeAccount(id).first()!!.account.loans.first()
        credentialStore.deletePassword(id)

        assertLibraryError(LibraryError.MissingCredentials) { repository.renew(loan.id) }

        assertTrue(gateway.renewCalls.isEmpty())
    }

    @Test
    fun renewingALoanThatIsGoneIsNotOnLoan() = runTest {
        assertLibraryError(LibraryError.NotOnLoan) { repository.renew(id = 42) }

        assertTrue(gateway.renewCalls.isEmpty())
    }

    @Test
    fun renewingADemoLoanChangesNothing() = runTest {
        val demo = Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD)
        val id = repository.signIn(library, demo)
        val before = repository.observeAccount(id).first()
        val loan = before!!.account.loans.first { it.canRenew }

        val renewed = repository.renew(loan.id)

        assertEquals(loan, renewed)
        assertEquals(before, repository.observeAccount(id).first())
        assertTrue(gateway.renewCalls.isEmpty())
    }

    // Signing out

    @Test
    fun signingOutRemovesTheAccountItsLoansItsChargesAndItsPassword() = runTest {
        gateway.addAccount(library, credentials, TestData.account(balance = TestData.balance()))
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
        assertEquals(0, database.accountDao().chargeCount())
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
