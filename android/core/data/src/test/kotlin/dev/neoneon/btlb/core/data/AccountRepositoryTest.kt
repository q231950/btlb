package dev.neoneon.btlb.core.data

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.testing.FakeAccountUpdateDates
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import dev.neoneon.btlb.core.testing.withoutIds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import kotlin.random.Random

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
    private lateinit var updateDates: FakeAccountUpdateDates
    private lateinit var repository: AccountRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        updateDates = FakeAccountUpdateDates()
        repository = testAccountRepository(
            database.accountDao(),
            gateway,
            credentialStore,
            clock,
            updateDates,
        )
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

        val id = repository.addAccount(library, credentials)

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

        val id = repository.addAccount(library, credentials)

        val titles = repository.observeAccount(id).first()?.account?.loans?.map { it.title }
        assertEquals(listOf("Overdue", "Soon", "Later", "Without due date"), titles)
    }

    @Test
    fun signingInWithWrongCredentialsStoresNothing() = runTest {
        gateway.addAccount(library, credentials, TestData.account())

        assertLibraryError(LibraryError.IncorrectCredentials) {
            repository.addAccount(library, credentials.copy(password = "wrong"))
        }

        assertNothingStored()
    }

    @Test
    fun aLibraryThatIsDownLeavesNothingStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        gateway.error = LibraryError.LibraryUnavailable

        assertLibraryError(LibraryError.LibraryUnavailable) {
            repository.addAccount(library, credentials)
        }

        assertNothingStored()
    }

    @Test
    fun noNetworkLeavesNothingStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        gateway.error = LibraryError.Network(details = "offline")

        assertLibraryError(LibraryError.Network(details = "offline")) {
            repository.addAccount(library, credentials)
        }

        assertNothingStored()
    }

    @Test
    fun aPasswordThatCantBeStoredLeavesNothingStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        credentialStore.saveError = IOException("disk full")

        try {
            repository.addAccount(library, credentials)
            fail("Expected the error of the credential store")
        } catch (e: IOException) {
            assertEquals("disk full", e.message)
        }

        assertNothingStored()
    }

    @Test
    fun signingInAgainUpdatesTheAccountInsteadOfAddingIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)

        val newCredentials = credentials.copy(password = "new secret")
        val newLoans = listOf(TestData.loan(title = "Faust", barcode = "M9"))
        gateway.addAccount(library, newCredentials, TestData.account(loans = newLoans))
        val idAfterSigningInAgain = repository.addAccount(library, newCredentials)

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

        val berlinId = repository.addAccount(library, credentials)
        val hamburgId = repository.addAccount(hamburg, credentials)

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

        val id = repository.addAccount(TestData.hamburg.identifier, demo)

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
        val id = repository.addAccount(library, demo)
        val before = repository.observeAccount(id).first()

        repository.refresh(id)

        assertEquals(before, repository.observeAccount(id).first())
        assertTrue(gateway.fetchAccountCalls.isEmpty())
    }

    // Refreshing

    @Test
    fun refreshingReplacesTheLoansWithTheStoredCredentials() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)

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
        val id = repository.addAccount(library, credentials)
        val before = repository.observeAccount(id).first()

        gateway.error = LibraryError.LibraryUnavailable
        assertLibraryError(LibraryError.LibraryUnavailable) { repository.refresh(id) }

        assertEquals(before, repository.observeAccount(id).first())
    }

    @Test
    fun refreshingWithoutAPasswordAsksForIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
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

        val id = repository.addAccount(library, credentials)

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

        val id = repository.addAccount(library, credentials)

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

        val id = repository.addAccount(library, credentials)

        val stored = repository.observeAccount(id).first()?.account?.balance
        val reasons = stored?.charges?.map { it.reason }
        assertEquals(listOf("Older", "Newer", "Without day"), reasons)
    }

    @Test
    fun anAccountWithoutBalanceHasNone() = runTest {
        gateway.addAccount(library, credentials, TestData.account(balance = null))

        val id = repository.addAccount(library, credentials)

        assertNull(repository.observeAccount(id).first()?.account?.balance)
    }

    @Test
    fun aTotalThatCantBeReadKeepsTheCharges() = runTest {
        val balance = Balance(total = null, charges = listOf(TestData.charge()))
        gateway.addAccount(library, credentials, TestData.account(balance = balance))

        val id = repository.addAccount(library, credentials)

        assertEquals(balance, repository.observeAccount(id).first()?.account?.balance)
    }

    @Test
    fun aBalanceWithoutChargesKeepsItsTotal() = runTest {
        val balance = Balance(total = Euros.ZERO, charges = emptyList())
        gateway.addAccount(library, credentials, TestData.account(balance = balance))

        val id = repository.addAccount(library, credentials)

        assertEquals(balance, repository.observeAccount(id).first()?.account?.balance)
    }

    @Test
    fun signingInAgainReplacesTheCharges() = runTest {
        val oldBalance = TestData.balance(
            listOf(TestData.charge(reason = "Säumnisgebühr"), TestData.charge(reason = "Mahngebühr")),
        )
        gateway.addAccount(library, credentials, TestData.account(balance = oldBalance))
        val id = repository.addAccount(library, credentials)

        val newBalance = TestData.balance(listOf(TestData.charge(reason = "Vormerkgebühr")))
        gateway.addAccount(library, credentials, TestData.account(balance = newBalance))
        repository.addAccount(library, credentials)

        assertEquals(newBalance, repository.observeAccount(id).first()?.account?.balance)
        assertEquals(1, database.accountDao().chargeCount())
    }

    @Test
    fun refreshingReplacesTheCharges() = runTest {
        val oldBalance = TestData.balance(
            listOf(TestData.charge(reason = "Säumnisgebühr"), TestData.charge(reason = "Mahngebühr")),
        )
        gateway.addAccount(library, credentials, TestData.account(balance = oldBalance))
        val id = repository.addAccount(library, credentials)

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
        val id = repository.addAccount(library, credentials)

        gateway.addAccount(library, credentials, TestData.account(balance = null))
        repository.refresh(id)

        assertNull(repository.observeAccount(id).first()?.account?.balance)
        assertEquals(0, database.accountDao().chargeCount())
    }

    @Test
    fun aFailedRefreshKeepsTheCharges() = runTest {
        gateway.addAccount(library, credentials, TestData.account(balance = TestData.balance()))
        val id = repository.addAccount(library, credentials)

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
        val berlinId = repository.addAccount(library, credentials)
        val hamburgId = repository.addAccount(hamburg, credentials)

        repository.refresh(hamburgId)

        assertEquals(berlinBalance, repository.observeAccount(berlinId).first()?.account?.balance)
        assertNull(repository.observeAccount(hamburgId).first()?.account?.balance)
    }

    @Test
    fun theDemoAccountHasItsCharge() = runTest {
        val demo = Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD)

        val id = repository.addAccount(library, demo)

        val balance = repository.observeAccount(id).first()?.account?.balance
        assertEquals(DemoAccount.account(today).balance, balance)
        assertEquals("Säumnisgebühr", balance?.charges?.single()?.reason)
    }

    // Finding a loan by its barcode, for renewing from a reminder

    @Test
    fun aLoanIsFoundByItsBarcodeAfterAnUpdateGaveItANewId() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        val before = accounts().single().account.loans.single { it.barcode == "M1" }.id

        repository.refresh(id)

        val after = accounts().single().account.loans.single { it.barcode == "M1" }.id
        assertNotEquals(before, after)
        assertEquals(after, repository.activeLoanId(barcode = "M1"))
    }

    @Test
    fun loansOfInactiveAccountsAndUnknownBarcodesAreNotFound() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)

        assertNull(repository.activeLoanId(barcode = "M9"))

        repository.deactivate(id)
        assertNull(repository.activeLoanId(barcode = "M1"))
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
        val berlinId = repository.addAccount(library, credentials)
        repository.addAccount(hamburg, credentials)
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
        val id = repository.addAccount(library, credentials)
        val loan = repository.observeAccount(id).first()!!.account.loans.single()
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = null, renewalsCount = 1, canRenew = true))

        val renewed = repository.renew(loan.id)

        assertEquals(loan.copy(renewalsCount = 1), renewed)
        assertEquals(loan.copy(renewalsCount = 1), repository.observeLoan(loan.id).first())
    }

    @Test
    fun aRenewalTheLibraryRefusesKeepsTheLoan() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        val before = repository.observeAccount(id).first()
        val loan = before!!.account.loans.first()
        gateway.renewError = LibraryError.RenewalRefused(reason = "vorgemerkt")

        assertLibraryError(LibraryError.RenewalRefused(reason = "vorgemerkt")) { repository.renew(loan.id) }

        assertEquals(before, repository.observeAccount(id).first())
    }

    @Test
    fun renewingWithoutAPasswordAsksForIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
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
        val id = repository.addAccount(library, demo)
        val before = repository.observeAccount(id).first()
        val loan = before!!.account.loans.first { it.canRenew }

        val renewed = repository.renew(loan.id)

        assertEquals(loan, renewed)
        assertEquals(before, repository.observeAccount(id).first())
        assertTrue(gateway.renewCalls.isEmpty())
    }

    // Deleting

    @Test
    fun deletingRemovesTheAccountItsLoansItsChargesAndItsPassword() = runTest {
        gateway.addAccount(library, credentials, TestData.account(balance = TestData.balance()))
        val id = repository.addAccount(library, credentials)

        repository.deleteAccount(id)

        assertNull(repository.observeAccount(id).first())
        assertNothingStored()
    }

    @Test
    fun deletingKeepsTheOtherAccounts() = runTest {
        val hamburg = TestData.hamburg.identifier
        gateway.addAccount(library, credentials, TestData.account())
        gateway.addAccount(hamburg, credentials, TestData.account())
        val berlinId = repository.addAccount(library, credentials)
        val hamburgId = repository.addAccount(hamburg, credentials)

        repository.deleteAccount(berlinId)

        assertEquals(listOf(hamburgId), accounts().map { it.id })
        assertEquals(setOf(hamburgId), credentialStore.passwords.keys)
        assertEquals(TestData.account().loans.size, database.accountDao().loanCount())
    }

    // Several accounts: adding

    @Test
    fun aNewAccountGetsARandomAvatarWithItsNameAndIsActive() = runTest {
        gateway.addAccount(library, credentials, TestData.account())

        val id = repository.addAccount(library, credentials)

        val stored = repository.observeAccount(id).first()!!
        assertEquals(TestData.suggestedName(stored.avatar), stored.displayName)
        assertEquals(stored.displayName, stored.title)
        assertTrue(stored.isActive)
    }

    @Test
    fun theAvatarOfANewAccountComesFromTheRandomNumbers() = runTest {
        // Random numbers that are always 0 pick the first avatar
        val zeros = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
        }
        val repository = testAccountRepository(
            database.accountDao(),
            gateway,
            credentialStore,
            clock,
            random = zeros,
        )
        gateway.addAccount(library, credentials, TestData.account())

        val id = repository.addAccount(library, credentials)

        val stored = repository.observeAccount(id).first()!!
        assertEquals(Avatar.entries.first(), stored.avatar)
        assertEquals("Reading cat", stored.displayName)
    }

    @Test
    fun addingAnAccountAgainKeepsItsNameAndAvatarAndActivatesIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        repository.editAccount(
            id = id,
            displayName = "Bücherhallen",
            avatar = Avatar.WOLF,
            libraryIdentifier = library,
            username = credentials.username,
            password = null,
        )
        repository.deactivate(id)

        assertEquals(id, repository.addAccount(library, credentials))

        val stored = repository.observeAccount(id).first()!!
        assertEquals("Bücherhallen", stored.displayName)
        assertEquals(Avatar.WOLF, stored.avatar)
        assertTrue(stored.isActive)
    }

    @Test
    fun addingAnAccountCountsAsAManualUpdate() = runTest {
        gateway.addAccount(library, credentials, TestData.account())

        repository.addAccount(library, credentials)

        assertEquals(clock.instant(), updateDates.manual)
        assertNull(updateDates.automatic)
        assertEquals(clock.instant(), repository.lastSuccessfulUpdate())
    }

    // Several accounts: editing

    @Test
    fun editingTheNameAndAvatarDoesntSignInAgain() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        val before = repository.observeAccount(id).first()!!

        repository.editAccount(
            id = id,
            displayName = "Stabi",
            avatar = Avatar.PANDA,
            libraryIdentifier = library,
            username = credentials.username,
            password = null,
        )

        val after = repository.observeAccount(id).first()!!
        assertEquals(before.copy(displayName = "Stabi", avatar = Avatar.PANDA), after)
        assertEquals(1, gateway.signInCalls.size)
        assertEquals(mapOf(id to credentials.password), credentialStore.passwords)
    }

    @Test
    fun aNewPasswordIsSignedInWithAndStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        val newCredentials = credentials.copy(password = "new secret")
        val newLoans = listOf(TestData.loan(title = "Faust", barcode = "M9"))
        gateway.addAccount(library, newCredentials, TestData.account(loans = newLoans))

        repository.editAccount(
            id = id,
            displayName = "Stabi",
            avatar = Avatar.FOX,
            libraryIdentifier = library,
            username = credentials.username,
            password = "new secret",
        )

        assertEquals(library to newCredentials, gateway.signInCalls.last())
        assertEquals(mapOf(id to "new secret"), credentialStore.passwords)
        val stored = repository.observeAccount(id).first()!!
        assertEquals(newLoans, stored.account.loans.withoutIds())
        assertEquals("Stabi", stored.displayName)
        assertEquals(Avatar.FOX, stored.avatar)
    }

    @Test
    fun anotherLibraryIsSignedInToWithTheStoredPassword() = runTest {
        val hamburg = TestData.hamburg.identifier
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        val hamburgLoans = listOf(TestData.loan(title = "Faust", barcode = "H1"))
        val hamburgBalance = TestData.balance()
        gateway.addAccount(
            hamburg,
            credentials,
            TestData.account(name = "E. Mustermann", loans = hamburgLoans, balance = hamburgBalance),
        )

        repository.editAccount(
            id = id,
            displayName = "Bücherhallen",
            avatar = Avatar.DUCK,
            libraryIdentifier = hamburg,
            username = credentials.username,
            password = null,
        )

        assertEquals(hamburg to credentials, gateway.signInCalls.last())
        val stored = repository.observeAccount(id).first()!!
        assertEquals(hamburg, stored.libraryIdentifier)
        assertEquals("E. Mustermann", stored.account.name)
        assertEquals(hamburgLoans, stored.account.loans.withoutIds())
        assertEquals(hamburgBalance, stored.account.balance)
        assertEquals(mapOf(id to credentials.password), credentialStore.passwords)
    }

    @Test
    fun editingTheSignInOfAnInactiveAccountActivatesIt() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        repository.deactivate(id)

        repository.editAccount(
            id = id,
            displayName = "Stabi",
            avatar = Avatar.CAT,
            libraryIdentifier = library,
            username = credentials.username,
            password = credentials.password,
        )

        assertTrue(repository.observeAccount(id).first()!!.isActive)
    }

    @Test
    fun aSignInTheLibraryRefusesChangesNothing() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        val before = repository.observeAccount(id).first()

        assertLibraryError(LibraryError.IncorrectCredentials) {
            repository.editAccount(
                id = id,
                displayName = "Stabi",
                avatar = Avatar.LION,
                libraryIdentifier = library,
                username = "B987654321",
                password = "wrong",
            )
        }

        assertEquals(before, repository.observeAccount(id).first())
        assertEquals(mapOf(id to credentials.password), credentialStore.passwords)
    }

    @Test
    fun editingAnAccountIntoAnotherStoredOneIsRefused() = runTest {
        val hamburg = TestData.hamburg.identifier
        gateway.addAccount(library, credentials, TestData.account())
        gateway.addAccount(hamburg, credentials, TestData.account())
        val berlinId = repository.addAccount(library, credentials)
        repository.addAccount(hamburg, credentials)
        val before = accounts()

        try {
            repository.editAccount(
                id = berlinId,
                displayName = "Stabi",
                avatar = Avatar.CAT,
                libraryIdentifier = hamburg,
                username = credentials.username,
                password = null,
            )
            fail("Expected AccountExistsException")
        } catch (e: AccountExistsException) {
            // expected
        }

        assertEquals(before, accounts())
        assertEquals(2, gateway.signInCalls.size)
    }

    @Test
    fun anUnreadablePasswordIsAskedForWhenTheLibraryChanges() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        credentialStore.deletePassword(id)

        assertLibraryError(LibraryError.MissingCredentials) {
            repository.editAccount(
                id = id,
                displayName = "Stabi",
                avatar = Avatar.CAT,
                libraryIdentifier = TestData.hamburg.identifier,
                username = credentials.username,
                password = null,
            )
        }
    }

    // Several accounts: activating and deactivating

    @Test
    fun aDeactivatedAccountIsKeptWithItsLoansAndPassword() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        val before = repository.observeAccount(id).first()!!

        repository.deactivate(id)

        assertEquals(before.copy(isActive = false), repository.observeAccount(id).first())
        assertEquals(mapOf(id to credentials.password), credentialStore.passwords)
        assertEquals(0, repository.activeAccountCount())
    }

    @Test
    fun activatingUpdatesTheAccountFirst() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        repository.deactivate(id)
        val newLoans = listOf(TestData.loan(title = "Der Schimmelreiter", barcode = "M7"))
        gateway.addAccount(library, credentials, TestData.account(loans = newLoans))

        repository.activate(id)

        val stored = repository.observeAccount(id).first()!!
        assertTrue(stored.isActive)
        assertEquals(newLoans, stored.account.loans.withoutIds())
        assertEquals(1, repository.activeAccountCount())
    }

    @Test
    fun anActivationThatFailsKeepsTheAccountInactive() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        repository.deactivate(id)
        gateway.error = LibraryError.LibraryUnavailable

        assertLibraryError(LibraryError.LibraryUnavailable) { repository.activate(id) }

        assertFalse(repository.observeAccount(id).first()!!.isActive)
    }

    // Several accounts: updating them all

    @Test
    fun allActiveAccountsAreUpdatedAndEachFailureIsReportedWithoutStoppingTheOthers() = runTest {
        val hamburg = TestData.hamburg.identifier
        val other = Credentials(username = "B987654321", password = "geheim")
        gateway.addAccount(library, credentials, TestData.account())
        gateway.addAccount(hamburg, credentials, TestData.account())
        gateway.addAccount(library, other, TestData.account(name = "Max Mustermann"))
        val berlinId = repository.addAccount(library, credentials)
        val hamburgId = repository.addAccount(hamburg, credentials)
        val otherId = repository.addAccount(library, other)
        val hamburgBefore = repository.observeAccount(hamburgId).first()
        val inactiveCredentials = Credentials(username = "C1", password = "c")
        gateway.addAccount(library, inactiveCredentials, TestData.account())
        val inactiveId = repository.addAccount(library, inactiveCredentials)
        repository.deactivate(inactiveId)

        val newLoans = listOf(TestData.loan(title = "Der Schimmelreiter", barcode = "M7"))
        gateway.addAccount(library, credentials, TestData.account(loans = newLoans))
        gateway.libraryErrors[hamburg] = LibraryError.LibraryUnavailable
        // The stored password isn't the one the library knows any more
        credentialStore.savePassword(otherId, "alt")
        val fetchesBefore = gateway.fetchAccountCalls.size

        val results = repository.refreshActiveAccounts(UpdateTrigger.MANUAL)

        val titles = accounts().associate { it.id to it.title }
        assertEquals(
            listOf(
                AccountRefreshResult(berlinId, titles.getValue(berlinId), error = null),
                AccountRefreshResult(
                    hamburgId,
                    titles.getValue(hamburgId),
                    LibraryError.LibraryUnavailable,
                ),
                AccountRefreshResult(
                    otherId,
                    titles.getValue(otherId),
                    LibraryError.IncorrectCredentials,
                ),
            ),
            results,
        )
        assertEquals(newLoans, repository.observeAccount(berlinId).first()?.account?.loans?.withoutIds())
        assertEquals(hamburgBefore, repository.observeAccount(hamburgId).first())
        // The inactive account isn't updated
        assertEquals(3, gateway.fetchAccountCalls.size - fetchesBefore)
        assertTrue(gateway.fetchAccountCalls.none { it.second == inactiveCredentials })
    }

    @Test
    fun theAccountsAreUpdatedAtTheSameTime() = runTest {
        val hamburg = TestData.hamburg.identifier
        gateway.addAccount(library, credentials, TestData.account())
        gateway.addAccount(hamburg, credentials, TestData.account())
        repository.addAccount(library, credentials)
        repository.addAccount(hamburg, credentials)
        // Berlin answers only once Hamburg's update has started, which it never would if the
        // accounts were updated one after the other
        val berlinGate = CompletableDeferred<Unit>()
        gateway.fetchGates[library] = berlinGate
        gateway.onFetchAccount = { if (it == hamburg) berlinGate.complete(Unit) }

        val results = repository.refreshActiveAccounts(UpdateTrigger.AUTOMATIC)

        assertEquals(listOf(null, null), results.map { it.error })
    }

    @Test
    fun aSuccessfulUpdateIsStoredAsManualOrAutomatic() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        repository.addAccount(library, credentials)
        val later = clock.instant().plusSeconds(3600)
        val laterRepository = testAccountRepository(
            database.accountDao(),
            gateway,
            credentialStore,
            Clock.fixed(later, zone),
            updateDates,
        )

        laterRepository.refreshActiveAccounts(UpdateTrigger.AUTOMATIC)

        assertEquals(clock.instant(), updateDates.manual)
        assertEquals(later, updateDates.automatic)
        assertEquals(later, repository.lastSuccessfulUpdate())
    }

    @Test
    fun anUpdateWhereEveryAccountFailedIsntStored() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        repository.addAccount(library, credentials)
        gateway.error = LibraryError.Network(details = "offline")

        val results = repository.refreshActiveAccounts(UpdateTrigger.AUTOMATIC)

        assertEquals(listOf(LibraryError.Network(details = "offline")), results.map { it.error })
        assertNull(updateDates.automatic)
    }

    @Test
    fun withoutActiveAccountsNothingIsUpdated() = runTest {
        gateway.addAccount(library, credentials, TestData.account())
        val id = repository.addAccount(library, credentials)
        repository.deactivate(id)

        val results = repository.refreshActiveAccounts(UpdateTrigger.MANUAL)

        assertTrue(results.isEmpty())
        assertTrue(gateway.fetchAccountCalls.isEmpty())
    }

    @Test
    fun theDemoAccountIsUpdatedWithoutPaper() = runTest {
        val demo = Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD)
        repository.addAccount(library, demo)

        val results = repository.refreshActiveAccounts(UpdateTrigger.MANUAL)

        assertEquals(listOf(null), results.map { it.error })
        assertTrue(gateway.fetchAccountCalls.isEmpty())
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
