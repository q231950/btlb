package dev.neoneon.btlb.widget

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import dev.neoneon.btlb.widget.WidgetState.NextReturn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * When the widgets are drawn again: [widgetStates] with a real repository on an in-memory database,
 * where the state changes after a refresh and a renewal, and doesn't for what widgets don't show.
 */
@RunWith(AndroidJUnit4::class)
class WidgetUpdatesTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 11, 3)
    private val clock: Clock = Clock.fixed(ZonedDateTime.of(today.atTime(12, 0), zone).toInstant(), zone)
    private val library = TestData.berlin.identifier
    private val credentials = TestData.credentials

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun loanDueIn(days: Long) =
        TestData.loan(title = "Effi Briest", barcode = "M1", dueDate = today.plusDays(days), renewalToken = "t1")

    @Test
    fun aRenewalChangesTheStateOfTheWidgets() = runTest {
        val repository = testAccountRepository(database.accountDao(), gateway, clock = clock)
        gateway.addAccount(library, credentials, TestData.account(loans = listOf(loanDueIn(2))))
        val accountId = repository.addAccount(library, credentials)
        val loanId = repository.observeAccount(accountId).first()!!.account.loans.single().id
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = today.plusDays(30), renewalsCount = 1, canRenew = true))

        val before = widgetStates(repository.observeAccounts(), clock).first() as WidgetState.Content
        repository.renew(loanId)
        val after = widgetStates(repository.observeAccounts(), clock).first() as WidgetState.Content

        assertEquals(NextReturn.InDays(2), before.nextReturn)
        assertEquals(NextReturn.InDays(30), after.nextReturn)
    }

    @Test
    fun aRefreshChangesTheStateOfTheWidgets() = runTest {
        val repository = testAccountRepository(database.accountDao(), gateway, clock = clock)
        gateway.addAccount(library, credentials, TestData.account(loans = listOf(loanDueIn(2))))
        val accountId = repository.addAccount(library, credentials)
        gateway.addAccount(library, credentials, TestData.account(loans = listOf(loanDueIn(2), loanDueIn(1).copy(title = "Der Process", barcode = "M2"))))

        repository.refresh(accountId)
        val state = widgetStates(repository.observeAccounts(), clock).first() as WidgetState.Content

        assertEquals(2, state.loanCount)
        assertEquals(listOf("Der Process", "Effi Briest"), state.items.map { it.title })
    }

    @Test
    fun deactivatingTheAccountChangesTheStateToTheHint() = runTest {
        val repository = testAccountRepository(database.accountDao(), gateway, clock = clock)
        gateway.addAccount(library, credentials, TestData.account(loans = listOf(loanDueIn(2))))
        val accountId = repository.addAccount(library, credentials)

        repository.deactivate(accountId)

        assertEquals(
            WidgetState.NoActiveAccount(accountCount = 1),
            widgetStates(repository.observeAccounts(), clock).first(),
        )
    }

    @Test
    fun equalStatesAreSentOnce() = runTest {
        val accounts = flowOf(emptyList(), emptyList(), emptyList())

        assertEquals(listOf<WidgetState>(WidgetState.NoAccount), widgetStates(accounts, clock).toList())
    }
}
