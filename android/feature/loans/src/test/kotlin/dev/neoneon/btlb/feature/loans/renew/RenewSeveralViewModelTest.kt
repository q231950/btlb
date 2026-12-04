package dev.neoneon.btlb.feature.loans.renew

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.testing.FakeAppReviewStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * [RenewSeveralViewModel] with the fake gateway and an in-memory database (ADR 0013): what can be
 * chosen, and how renewing the chosen loans goes when all, some or none of them are renewed, when
 * none is chosen and when nothing can be renewed.
 */
@RunWith(AndroidJUnit4::class)
class RenewSeveralViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 11, 3)
    private val clock: Clock = Clock.fixed(ZonedDateTime.of(today.atTime(12, 0), zone).toInstant(), zone)

    private val library = TestData.berlin.identifier
    private val credentials = TestData.credentials
    private val newDueDate = today.plusDays(28)

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var repository: AccountRepository
    private val appReview = FakeAppReviewStore()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        repository = testAccountRepository(database.accountDao(), gateway, clock = clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun loan(barcode: String, dueIn: Long?, canRenew: Boolean = true) = TestData.loan(
        title = "Book $barcode",
        barcode = barcode,
        dueDate = dueIn?.let { today.plusDays(it) },
        canRenew = canRenew,
    )

    /** Signs in to an account with the given loans and returns the ID of the account */
    private suspend fun signIn(
        vararg loans: Loan,
        credentials: Credentials = this.credentials,
        library: String = this.library,
    ): Long {
        gateway.addAccount(library, credentials, TestData.account(loans = loans.toList()))
        return repository.addAccount(library, credentials)
    }

    private fun renewable(barcode: String) {
        gateway.addRenewal(library, barcode, RenewedLoan(dueDate = newDueDate, renewalsCount = 1, canRenew = true))
    }

    private fun TestScope.viewModel(): RenewSeveralViewModel {
        val viewModel = RenewSeveralViewModel(repository, appReview, clock)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun RenewSeveralViewModel.choosing(
        predicate: (RenewSeveralUiState.Choosing) -> Boolean = { true },
    ): RenewSeveralUiState.Choosing =
        uiState.first { it is RenewSeveralUiState.Choosing && predicate(it) } as RenewSeveralUiState.Choosing

    private suspend fun RenewSeveralViewModel.done(): RenewalOutcome =
        (uiState.first { it is RenewSeveralUiState.Done } as RenewSeveralUiState.Done).outcome

    private suspend fun idOf(barcode: String): Long = repository.activeLoanId(barcode)!!

    // What can be chosen

    @Test
    fun listsTheRenewableLoansOfAllActiveAccountsTheSoonestDueFirst() = runTest {
        signIn(loan("M1", dueIn = 9), loan("M2", dueIn = 2), loan("M3", dueIn = 5, canRenew = false))
        val second = Credentials("B987654321", "secret")
        signIn(loan("H1", dueIn = 4), credentials = second, library = TestData.hamburg.identifier)

        val state = viewModel().choosing()

        assertEquals(listOf("M2", "H1", "M1"), state.items.map { it.loan.barcode })
        assertEquals(today, state.today)
        assertEquals(emptySet<Long>(), state.selected)
        assertFalse(state.showsNoSelectionHint)
    }

    @Test
    fun loansWithoutDueDateComeLast() = runTest {
        signIn(loan("M1", dueIn = null), loan("M2", dueIn = 3))

        val state = viewModel().choosing()

        assertEquals(listOf("M2", "M1"), state.items.map { it.loan.barcode })
    }

    @Test
    fun leavesOutInactiveAccounts() = runTest {
        val accountId = signIn(loan("M1", dueIn = 2))
        signIn(loan("H1", dueIn = 4), credentials = Credentials("B987654321", "secret"), library = TestData.hamburg.identifier)
        repository.deactivate(accountId)

        val state = viewModel().choosing()

        assertEquals(listOf("H1"), state.items.map { it.loan.barcode })
    }

    @Test
    fun saysNothingIsRenewableWithoutAnAccount() = runTest {
        val viewModel = viewModel()

        assertEquals(RenewSeveralUiState.NothingRenewable, viewModel.uiState.first { it != RenewSeveralUiState.Loading })
    }

    @Test
    fun saysNothingIsRenewableWhenNoLoanCanBeRenewed() = runTest {
        signIn(loan("M1", dueIn = 2, canRenew = false))

        val viewModel = viewModel()

        assertEquals(RenewSeveralUiState.NothingRenewable, viewModel.uiState.first { it != RenewSeveralUiState.Loading })
    }

    // Choosing

    @Test
    fun choosesAndUnchoosesLoans() = runTest {
        signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5))
        val viewModel = viewModel()
        val m1 = idOf("M1")
        val m2 = idOf("M2")

        viewModel.onToggle(m1)
        viewModel.onToggle(m2)
        assertEquals(setOf(m1, m2), viewModel.choosing { it.selected.size == 2 }.selected)

        viewModel.onToggle(m1)
        assertEquals(setOf(m2), viewModel.choosing { it.selected.size == 1 }.selected)
    }

    @Test
    fun choosesAllAndNone() = runTest {
        signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5))
        val viewModel = viewModel()
        viewModel.choosing()

        viewModel.onSelectAll()
        assertEquals(2, viewModel.choosing { it.selected.size == 2 }.selected.size)

        viewModel.onClearSelection()
        assertTrue(viewModel.choosing { it.selected.isEmpty() }.selected.isEmpty())
    }

    @Test
    fun aLoanThatIsGoneIsNotChosenAnyMore() = runTest {
        val accountId = signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5))
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onSelectAll()
        viewModel.choosing { it.selected.size == 2 }

        // The library has returned M1 meanwhile; the update gives M2 a new ID, too
        gateway.addAccount(library, credentials, TestData.account(loans = listOf(loan("M2", dueIn = 5))))
        repository.refresh(accountId)

        val state = viewModel.choosing { it.items.size == 1 }
        assertEquals(emptySet<Long>(), state.selected)
    }

    // Renewing

    @Test
    fun renewsAllChosenLoansAndSaysSo() = runTest {
        signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5), loan("M3", dueIn = 7))
        renewable("M1")
        renewable("M2")
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onToggle(idOf("M1"))
        viewModel.onToggle(idOf("M2"))
        viewModel.choosing { it.selected.size == 2 }

        viewModel.onRenew()
        val outcome = viewModel.done()

        assertTrue(outcome.isAllRenewed)
        assertFalse(outcome.isNoneRenewed)
        assertEquals(2, outcome.chosenCount)
        assertEquals(listOf(RenewedItem("Book M1", newDueDate), RenewedItem("Book M2", newDueDate)), outcome.renewed)
        assertEquals(emptyList<FailedItem>(), outcome.failed)
        // Only the chosen loans were renewed, and stored with their new due date
        assertEquals(listOf("M1", "M2"), gateway.renewCalls.map { it.loan.barcode }.sorted())
        assertEquals(newDueDate, repository.observeLoan(idOf("M1")).first()!!.dueDate)
        assertEquals(today.plusDays(7), repository.observeLoan(idOf("M3")).first()!!.dueDate)
    }

    @Test
    fun saysWhichLoansWereNotRenewedWhenSomeFail() = runTest {
        signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5))
        renewable("M1")
        // M2 has no renewal result, so the fake library refuses it
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onSelectAll()
        viewModel.choosing { it.selected.isNotEmpty() }

        viewModel.onRenew()
        val outcome = viewModel.done()

        assertFalse(outcome.isAllRenewed)
        assertFalse(outcome.isNoneRenewed)
        assertEquals(2, outcome.chosenCount)
        assertEquals(listOf(RenewedItem("Book M1", newDueDate)), outcome.renewed)
        assertEquals(listOf(FailedItem("Book M2", LibraryError.RenewalRefused(reason = null))), outcome.failed)
    }

    @Test
    fun saysSoWhenNoLoanWasRenewed() = runTest {
        signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5))
        gateway.renewError = LibraryError.LibraryUnavailable
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onSelectAll()
        viewModel.choosing { it.selected.isNotEmpty() }

        viewModel.onRenew()
        val outcome = viewModel.done()

        assertTrue(outcome.isNoneRenewed)
        assertEquals(emptyList<RenewedItem>(), outcome.renewed)
        assertEquals(
            listOf(
                FailedItem("Book M1", LibraryError.LibraryUnavailable),
                FailedItem("Book M2", LibraryError.LibraryUnavailable),
            ),
            outcome.failed,
        )
    }

    @Test
    fun renewsNothingAndSaysSoWhenNothingIsChosen() = runTest {
        signIn(loan("M1", dueIn = 2))
        renewable("M1")
        val viewModel = viewModel()
        viewModel.choosing()

        viewModel.onRenew()

        assertTrue(viewModel.choosing { it.showsNoSelectionHint }.showsNoSelectionHint)
        assertEquals(emptyList<FakePaperGateway.RenewCall>(), gateway.renewCalls)
    }

    @Test
    fun choosingALoanTakesTheNoSelectionHintAway() = runTest {
        signIn(loan("M1", dueIn = 2))
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onRenew()
        viewModel.choosing { it.showsNoSelectionHint }

        viewModel.onToggle(idOf("M1"))

        assertFalse(viewModel.choosing { it.selected.isNotEmpty() }.showsNoSelectionHint)
    }

    @Test
    fun showsProgressWhileTheLibraryRenews() = runTest {
        signIn(loan("M1", dueIn = 2))
        renewable("M1")
        val gate = CompletableDeferred<Unit>()
        gateway.renewGate = gate
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onSelectAll()
        viewModel.choosing { it.selected.isNotEmpty() }

        viewModel.onRenew()
        assertEquals(RenewSeveralUiState.Renewing(count = 1), viewModel.uiState.first { it is RenewSeveralUiState.Renewing })

        // Pressing again while it renews does nothing
        viewModel.onRenew()
        gate.complete(Unit)
        viewModel.done()
        assertEquals(1, gateway.renewCalls.size)
    }

    @Test
    fun countsEachSuccessfulRenewalForTheRatingPrompt() = runTest {
        signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5), loan("M3", dueIn = 7))
        renewable("M1")
        renewable("M2")
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onSelectAll()
        viewModel.choosing { it.selected.isNotEmpty() }

        viewModel.onRenew()
        viewModel.done()

        // M3 failed and doesn't count
        assertEquals(2, appReview.counts().renewals)
    }

    @Test
    fun renewingMoreStartsOverWithTheLoansThatCanStillBeRenewed() = runTest {
        signIn(loan("M1", dueIn = 2), loan("M2", dueIn = 5))
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = newDueDate, renewalsCount = 2, canRenew = false))
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onToggle(idOf("M1"))
        viewModel.choosing { it.selected.isNotEmpty() }
        viewModel.onRenew()
        viewModel.done()

        viewModel.onRenewMore()

        val state = viewModel.choosing()
        // M1 was renewed as often as the library allows
        assertEquals(listOf("M2"), state.items.map { it.loan.barcode })
        assertEquals(emptySet<Long>(), state.selected)
    }

    @Test
    fun renewingTheLastRenewableLoansLeavesNothingToRenew() = runTest {
        signIn(loan("M1", dueIn = 2))
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = newDueDate, renewalsCount = 2, canRenew = false))
        val viewModel = viewModel()
        viewModel.choosing()
        viewModel.onSelectAll()
        viewModel.choosing { it.selected.isNotEmpty() }
        viewModel.onRenew()
        viewModel.done()

        viewModel.onRenewMore()

        assertEquals(RenewSeveralUiState.NothingRenewable, viewModel.uiState.first { it == RenewSeveralUiState.NothingRenewable })
    }
}
