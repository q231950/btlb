package dev.neoneon.btlb.feature.loans.detail

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.model.AppReviewCounts
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.NextReminder
import dev.neoneon.btlb.core.model.ReminderKind
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.testing.FakeAppReviewStore
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.FakeReminderSettings
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * [LoanDetailViewModel] with the fake gateway and an in-memory database (ADR 0013): every step of
 * the renewal and every way it can fail.
 */
@RunWith(AndroidJUnit4::class)
class LoanDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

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
    private lateinit var bookmarks: BookmarkRepository
    private val reminderSettings = FakeReminderSettings()
    private val appReview = FakeAppReviewStore()
    private var notificationsAllowed = true

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        repository = testAccountRepository(database.accountDao(), gateway, credentialStore, clock)
        bookmarks = BookmarkRepository(database.bookmarkDao(), clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** Signs in to an account with the given loan and returns the stored loan */
    private suspend fun storedLoan(
        loan: Loan = TestData.loan(barcode = "M1", dueDate = today.plusDays(2), renewalToken = "t1"),
        credentials: Credentials = this.credentials,
    ): Loan {
        gateway.addAccount(library, credentials, TestData.account(loans = listOf(loan)))
        val id = repository.addAccount(library, credentials)
        return repository.observeAccount(id).first()!!.account.loans.single()
    }

    /** The view model, with its state collected as a screen would */
    private fun TestScope.viewModel(loanId: Long): LoanDetailViewModel {
        val viewModel = LoanDetailViewModel(loanId, repository, clock, reminderSettings, appReview, bookmarks) { notificationsAllowed }
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun LoanDetailViewModel.loaded(
        predicate: (LoanDetailUiState.Loaded) -> Boolean = { true },
    ): LoanDetailUiState.Loaded =
        uiState.first { it is LoanDetailUiState.Loaded && predicate(it) } as LoanDetailUiState.Loaded

    // Showing the loan

    @Test
    fun showsTheStoredLoanWithNothingRenewedYet() = runTest {
        val loan = storedLoan()

        val state = viewModel(loan.id).loaded()

        assertEquals(loan, state.loan)
        assertEquals(today, state.today)
        assertEquals(RenewalState.Idle, state.renewal)
    }

    // The next reminder

    @Test
    fun saysWhenTheLoanIsRemindedOfNext() = runTest {
        val loan = storedLoan(TestData.loan(barcode = "M1", dueDate = today.plusDays(10)))

        val state = viewModel(loan.id).loaded()

        assertEquals(
            NextReminder(ZonedDateTime.of(today.plusDays(7), LocalTime.of(6, 0), zone), ReminderKind.DUE_SOON),
            state.nextReminder,
        )
    }

    @Test
    fun theNextReminderFollowsTheReminderDays() = runTest {
        val loan = storedLoan(TestData.loan(barcode = "M1", dueDate = today.plusDays(10)))
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        reminderSettings.value = ReminderSettings(reminderDays = 7)

        val state = viewModel.loaded { it.nextReminder?.at?.toLocalDate() == today.plusDays(3) }
        assertEquals(ReminderKind.DUE_SOON, state.nextReminder?.kind)
    }

    @Test
    fun withNotificationsOffThereIsNoReminder() = runTest {
        reminderSettings.value = ReminderSettings(notificationsEnabled = false)
        val loan = storedLoan()

        assertNull(viewModel(loan.id).loaded().nextReminder)
    }

    @Test
    fun whenAndroidDoesntAllowNotificationsThereIsNoReminder() = runTest {
        notificationsAllowed = false
        val loan = storedLoan()

        assertNull(viewModel(loan.id).loaded().nextReminder)
    }

    @Test
    fun aLoanThatIsGoneIsNotFound() = runTest {
        val viewModel = viewModel(loanId = 42)

        assertEquals(
            LoanDetailUiState.NotFound,
            viewModel.uiState.first { it != LoanDetailUiState.Loading },
        )
    }

    // Confirming

    @Test
    fun renewingAsksFirstAndCanBeCancelled() = runTest {
        val loan = storedLoan()
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewRequested()
        assertEquals(RenewalState.Confirming, viewModel.loaded().renewal)

        viewModel.onRenewCancelled()
        assertEquals(RenewalState.Idle, viewModel.loaded().renewal)
        assertTrue(gateway.renewCalls.isEmpty())
    }

    @Test
    fun aLoanThatCantBeRenewedDoesNotAsk() = runTest {
        val loan = storedLoan(TestData.loan(barcode = "M1", canRenew = false, lockedByPreorder = true))
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewRequested()

        assertEquals(RenewalState.Idle, viewModel.loaded().renewal)
    }

    @Test
    fun confirmingWithoutBeingAskedDoesNothing() = runTest {
        val loan = storedLoan()
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewConfirmed()

        assertEquals(RenewalState.Idle, viewModel.loaded().renewal)
        assertTrue(gateway.renewCalls.isEmpty())
    }

    // Renewing

    @Test
    fun aRenewalShowsProgressThenTheNewDueDateAndStoresIt() = runTest {
        val loan = storedLoan()
        val newDueDate = today.plusDays(30)
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = newDueDate, renewalsCount = 1, canRenew = true))
        val gate = CompletableDeferred<Unit>()
        gateway.renewGate = gate
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewRequested()
        viewModel.onRenewConfirmed()
        assertEquals(RenewalState.Renewing, viewModel.loaded().renewal)

        // Asking again while it runs changes nothing.
        viewModel.onRenewRequested()
        assertEquals(RenewalState.Renewing, viewModel.loaded().renewal)

        gate.complete(Unit)
        val state = viewModel.loaded { it.renewal is RenewalState.Renewed }
        assertEquals(RenewalState.Renewed(newDueDate = newDueDate), state.renewal)
        val renewed = viewModel.loaded { it.loan.dueDate == newDueDate }.loan
        assertEquals(loan.copy(dueDate = newDueDate, renewalsCount = 1), renewed)
        assertEquals(
            listOf(FakePaperGateway.RenewCall(library, credentials, loan)),
            gateway.renewCalls,
        )
    }

    // Asking for a rating

    /** Renews the stored loan through the confirmation and waits for the result */
    private suspend fun LoanDetailViewModel.renew(): LoanDetailUiState.Loaded {
        onRenewRequested()
        onRenewConfirmed()
        return loaded { it.renewal is RenewalState.Renewed || it.renewal is RenewalState.Failed }
    }

    @Test
    fun successfulRenewalsAreCounted() = runTest {
        val loan = storedLoan()
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = today.plusDays(30), renewalsCount = 1, canRenew = true))

        val state = viewModel(loan.id).renew()

        assertEquals(1, appReview.value.renewals)
        assertFalse(state.requestsReview)
    }

    @Test
    fun afterEnoughRenewalsAndLaunchesARatingIsAskedForOnce() = runTest {
        appReview.value = AppReviewCounts(renewals = 1, launches = 2)
        val loan = storedLoan()
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = today.plusDays(30), renewalsCount = 1, canRenew = true))
        val viewModel = viewModel(loan.id)
        viewModel.renew()

        assertTrue(viewModel.loaded { it.requestsReview }.requestsReview)

        viewModel.onReviewRequested()

        assertFalse(viewModel.loaded { !it.requestsReview }.requestsReview)
        assertEquals(AppReviewCounts(lastRequest = clock.instant()), appReview.value)
    }

    @Test
    fun aFailedRenewalCountsNothing() = runTest {
        appReview.value = AppReviewCounts(renewals = 1, launches = 2)
        val loan = storedLoan()
        gateway.renewError = LibraryError.RenewalRefused(reason = null)

        val state = viewModel(loan.id).renew()

        assertEquals(1, appReview.value.renewals)
        assertFalse(state.requestsReview)
    }

    @Test
    fun aLoanThatCantBeRenewedAgainSaysSoAfterItsRenewal() = runTest {
        val loan = storedLoan()
        val newDueDate = today.plusDays(30)
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = newDueDate, renewalsCount = 3, canRenew = false))
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewRequested()
        viewModel.onRenewConfirmed()

        val state = viewModel.loaded { !it.loan.canRenew }
        assertEquals(RenewalState.Renewed(newDueDate = newDueDate), state.renewal)
        viewModel.onRenewRequested()
        assertEquals(RenewalState.Renewed(newDueDate = newDueDate), viewModel.loaded().renewal)
    }

    @Test
    fun theFeedbackForARenewalIsGivenOnce() = runTest {
        val loan = storedLoan()
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = today.plusDays(30), renewalsCount = 1, canRenew = true))
        val viewModel = viewModel(loan.id)
        viewModel.loaded()
        viewModel.onRenewRequested()
        viewModel.onRenewConfirmed()
        viewModel.loaded { it.renewal is RenewalState.Renewed }

        viewModel.onRenewalFeedbackGiven()

        val renewal = viewModel.loaded().renewal as RenewalState.Renewed
        assertTrue(renewal.isFeedbackGiven)
    }

    @Test
    fun aDemoLoanRenewsWithoutChange() = runTest {
        val demo = Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD)
        val id = repository.addAccount(library, demo)
        val loan = repository.observeAccount(id).first()!!.account.loans.first { it.canRenew }
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewRequested()
        viewModel.onRenewConfirmed()

        val state = viewModel.loaded { it.renewal is RenewalState.Renewed }
        assertEquals(RenewalState.Renewed(newDueDate = loan.dueDate), state.renewal)
        assertEquals(loan, state.loan)
        assertTrue(gateway.renewCalls.isEmpty())
    }

    // Failing

    @Test
    fun everyLibraryErrorFailsTheRenewalAndKeepsTheLoan() = runTest {
        val errors = listOf(
            LibraryError.RenewalRefused(reason = "Vorgemerkt"),
            LibraryError.RenewalRefused(reason = null),
            LibraryError.NotOnLoan,
            LibraryError.IncorrectCredentials,
            LibraryError.MissingCredentials,
            LibraryError.LibraryUnavailable,
            LibraryError.NotSupported,
            LibraryError.Network(details = "offline"),
            LibraryError.Unknown(details = "FailedToParseRenewedLoan"),
        )
        val loan = storedLoan()

        for (error in errors) {
            gateway.renewError = error
            val viewModel = viewModel(loan.id)
            viewModel.loaded()

            viewModel.onRenewRequested()
            viewModel.onRenewConfirmed()

            val state = viewModel.loaded { it.renewal is RenewalState.Failed }
            assertEquals(error.toString(), RenewalState.Failed(error = error), state.renewal)
            assertEquals(error.toString(), loan, state.loan)
        }
    }

    @Test
    fun aRenewalTheLibraryRefusesWithoutAResultFails() = runTest {
        // No renewal set for the barcode: the fake library refuses it
        val loan = storedLoan()
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewRequested()
        viewModel.onRenewConfirmed()

        val state = viewModel.loaded { it.renewal is RenewalState.Failed }
        assertEquals(RenewalState.Failed(LibraryError.RenewalRefused(reason = null)), state.renewal)
    }

    @Test
    fun aPasswordThatCantBeReadFailsWithoutAskingTheLibrary() = runTest {
        val loan = storedLoan()
        credentialStore.deletePassword(repository.observeAccounts().first().single().id)
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onRenewRequested()
        viewModel.onRenewConfirmed()

        val state = viewModel.loaded { it.renewal is RenewalState.Failed }
        assertEquals(RenewalState.Failed(LibraryError.MissingCredentials), state.renewal)
        assertTrue(gateway.renewCalls.isEmpty())
    }

    @Test
    fun aFailedRenewalCanBeTriedAgain() = runTest {
        val loan = storedLoan()
        gateway.renewError = LibraryError.Network(details = "offline")
        val viewModel = viewModel(loan.id)
        viewModel.loaded()
        viewModel.onRenewRequested()
        viewModel.onRenewConfirmed()
        viewModel.loaded { it.renewal is RenewalState.Failed }

        gateway.renewError = null
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = today.plusDays(30), renewalsCount = 1, canRenew = true))
        viewModel.onRenewRequested()
        assertEquals(RenewalState.Confirming, viewModel.loaded().renewal)
        viewModel.onRenewConfirmed()

        val state = viewModel.loaded { it.renewal is RenewalState.Renewed }
        assertEquals(RenewalState.Renewed(newDueDate = today.plusDays(30)), state.renewal)
    }

    // Bookmarks

    @Test
    fun aLoanIsNotBookmarkedUntilItIs() = runTest {
        val loan = storedLoan()
        val viewModel = viewModel(loan.id)

        assertFalse(viewModel.loaded().isBookmarked)
    }

    @Test
    fun bookmarkingTheLoanKeepsItsDetailsAndTogglingAgainRemovesTheBookmark() = runTest {
        val loan = storedLoan(
            TestData.loan(
                barcode = "M1",
                shelfMark = "DE 5 FON",
                coverUrl = "https://example.com/cover.jpg",
                extraInfo = listOf(LoanInfo(label = "Standort", value = "Freihand")),
            ),
        )
        val viewModel = viewModel(loan.id)
        viewModel.loaded()

        viewModel.onToggleBookmark()

        assertTrue(viewModel.loaded { it.isBookmarked }.isBookmarked)
        val bookmark = bookmarks.observeBookmarks().first().single()
        assertEquals("Effi Briest", bookmark.title)
        assertEquals("Theodor Fontane", bookmark.author)
        assertEquals("M1", bookmark.identifier)
        assertEquals(library, bookmark.libraryIdentifier)
        assertEquals("DE 5 FON", bookmark.shelfMark)
        assertEquals("https://example.com/cover.jpg", bookmark.imageUrl)
        assertEquals(listOf(CatalogEntry("Standort", "Freihand")), bookmark.infos)
        assertEquals(BookmarkSource.LOAN, bookmark.source)

        viewModel.onToggleBookmark()

        assertFalse(viewModel.loaded { !it.isBookmarked }.isBookmarked)
        assertTrue(bookmarks.observeBookmarks().first().isEmpty())
    }

    @Test
    fun theBookmarkSurvivesAnUpdateOfTheAccountWhichGivesTheLoanANewId() = runTest {
        val loan = storedLoan()
        val viewModel = viewModel(loan.id)
        viewModel.loaded()
        viewModel.onToggleBookmark()
        viewModel.loaded { it.isBookmarked }

        repository.refresh(repository.observeAccounts().first().single().id)

        val refreshed = repository.observeAccounts().first().single().account.loans.single()
        val again = viewModel(refreshed.id)
        assertTrue(again.loaded { it.isBookmarked }.isBookmarked)
    }
}
