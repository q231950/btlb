package dev.neoneon.btlb.feature.accounts.account

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRefreshResult
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.BookmarkKey
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.FakeReminderSettings
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import dev.neoneon.btlb.core.testing.withoutIds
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
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * [AccountsViewModel] with the fake gateway and an in-memory database (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class AccountsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 11, 3)
    private val clock: Clock =
        Clock.fixed(ZonedDateTime.of(today.atTime(12, 0), zone).toInstant(), zone)

    private val berlin = TestData.berlin.identifier
    private val hamburg = TestData.hamburg.identifier
    private val credentials = TestData.credentials

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var credentialStore: FakeCredentialStore
    private lateinit var repository: AccountRepository
    private lateinit var bookmarks: BookmarkRepository
    private val reminderSettings = FakeReminderSettings()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        bookmarks = BookmarkRepository(database.bookmarkDao(), clock)
        repository = testAccountRepository(
            database.accountDao(),
            gateway,
            credentialStore,
            clock,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** The view model, with its state collected as a screen would */
    private fun TestScope.viewModel(): AccountsViewModel {
        val viewModel = AccountsViewModel(repository, gateway, clock, reminderSettings, bookmarks)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun AccountsViewModel.accounts(
        predicate: (AccountsUiState.Accounts) -> Boolean = { true },
    ): AccountsUiState.Accounts =
        uiState.first { it is AccountsUiState.Accounts && predicate(it) } as AccountsUiState.Accounts

    /** Adds an account at the library with the test credentials, or the given ones */
    private suspend fun add(
        library: String = berlin,
        credentials: Credentials = this.credentials,
        account: Account = TestData.account(),
    ): Long {
        gateway.addAccount(library, credentials, account)
        return repository.addAccount(library, credentials)
    }

    // The list

    @Test
    fun withoutAccountsTheListSaysSo() = runTest {
        val viewModel = viewModel()

        assertEquals(
            AccountsUiState.NoAccounts,
            viewModel.uiState.first { it != AccountsUiState.Loading },
        )
    }

    @Test
    fun everyActiveAccountIsShownWithItsLibraryAndItsLoansSoonestDueFirst() = runTest {
        val berlinId = add(berlin)
        val hamburgLoans = listOf(TestData.loan(title = "Faust", barcode = "H1"))
        val hamburgId = add(hamburg, account = TestData.account(loans = hamburgLoans))
        val viewModel = viewModel()

        val state = viewModel.accounts { it.active.all { item -> item.libraryName != null } }

        assertEquals(listOf(berlinId, hamburgId), state.active.map { it.account.id })
        assertEquals(listOf("Berlin", "Hamburg"), state.active.map { it.libraryName })
        assertEquals(
            listOf("Der Process", "Effi Briest"),
            state.active.first().account.account.loans.map { it.title },
        )
        assertEquals(hamburgLoans, state.active.last().account.account.loans.withoutIds())
        assertTrue(state.inactive.isEmpty())
        assertEquals(today, state.today)
    }

    @Test
    fun inactiveAccountsAreListedApart() = runTest {
        val berlinId = add(berlin)
        val hamburgId = add(hamburg)
        repository.deactivate(berlinId)
        val viewModel = viewModel()

        val state = viewModel.accounts { it.inactive.isNotEmpty() }

        assertEquals(listOf(hamburgId), state.active.map { it.account.id })
        assertEquals(listOf(berlinId), state.inactive.map { it.account.id })
    }

    @Test
    fun accountsAreShownWithoutLibraryNamesWhenTheListCantBeRead() = runTest {
        gateway.librariesError = IllegalStateException("no list")
        add()
        val viewModel = viewModel()

        assertNull(viewModel.accounts().active.single().libraryName)
    }

    // Refreshing

    @Test
    fun refreshingUpdatesEveryActiveAccountAndSaysHowManyLoansAreDueSoon() = runTest {
        add(berlin)
        add(hamburg)
        val viewModel = viewModel()
        viewModel.accounts()
        // Due today and in 3 days count, in 4 days doesn't
        val berlinLoans = listOf(
            TestData.loan(title = "Today", barcode = "M1", dueDate = today),
            TestData.loan(title = "In 3 days", barcode = "M2", dueDate = today.plusDays(3)),
            TestData.loan(title = "In 4 days", barcode = "M3", dueDate = today.plusDays(4)),
        )
        val hamburgLoans = listOf(TestData.loan(title = "Overdue", dueDate = today.minusDays(1)))
        gateway.addAccount(berlin, credentials, TestData.account(loans = berlinLoans))
        gateway.addAccount(hamburg, credentials, TestData.account(loans = hamburgLoans))

        viewModel.refresh()

        val state = viewModel.accounts { !it.isRefreshing && it.announcement != null }
        assertEquals(
            RefreshAnnouncement.UpdatedWithLoansDueSoon(count = 3, days = 3),
            state.announcement,
        )
        assertTrue(state.refreshFailures.isEmpty())
        assertEquals(berlinLoans, state.active.first().account.account.loans.withoutIds())
        assertEquals(hamburgLoans, state.active.last().account.account.loans.withoutIds())

        viewModel.onAnnouncementShown()
        assertNull(viewModel.accounts().announcement)
    }

    @Test
    fun loansCountAsDueSoonWithinTheReminderDaysOfTheSettings() = runTest {
        reminderSettings.value = ReminderSettings(reminderDays = 7)
        add(account = TestData.account(loans = listOf(TestData.loan(dueDate = today.plusDays(7)))))
        val viewModel = viewModel()
        viewModel.accounts()

        viewModel.refresh()

        val state = viewModel.accounts { it.announcement != null }
        assertEquals(RefreshAnnouncement.UpdatedWithLoansDueSoon(count = 1, days = 7), state.announcement)
    }

    @Test
    fun withoutLoansDueSoonTheUpdateIsJustAnnounced() = runTest {
        add(account = TestData.account(loans = listOf(TestData.loan(dueDate = today.plusDays(20)))))
        val viewModel = viewModel()
        viewModel.accounts()

        viewModel.refresh()

        val state = viewModel.accounts { it.announcement != null }
        assertEquals(RefreshAnnouncement.Updated, state.announcement)
    }

    @Test
    fun theAccountsThatFailedAreListedAndTheOthersUpdated() = runTest {
        val berlinId = add(berlin)
        val hamburgId = add(hamburg)
        val viewModel = viewModel()
        val before = viewModel.accounts()
        val newLoans = listOf(TestData.loan(title = "Der Schimmelreiter", barcode = "M7"))
        gateway.addAccount(berlin, credentials, TestData.account(loans = newLoans))
        gateway.libraryErrors[hamburg] = LibraryError.Network(details = "offline")

        viewModel.refresh()

        val state = viewModel.accounts { !it.isRefreshing && it.refreshFailures.isNotEmpty() }
        val hamburgTitle = before.active.single { it.account.id == hamburgId }.account.title
        assertEquals(
            listOf(AccountRefreshResult(hamburgId, hamburgTitle, LibraryError.Network("offline"))),
            state.refreshFailures,
        )
        assertNull(state.announcement)
        val berlinLoans = state.active.single { it.account.id == berlinId }.account.account.loans
        assertEquals(newLoans, berlinLoans.withoutIds())

        viewModel.onRefreshFailuresShown()
        assertTrue(viewModel.accounts().refreshFailures.isEmpty())
    }

    @Test
    fun anUpdateWhileOneRunsIsIgnored() = runTest {
        add()
        val viewModel = viewModel()
        viewModel.accounts()
        val gate = CompletableDeferred<Unit>()
        gateway.fetchGates[berlin] = gate

        viewModel.refresh()
        viewModel.accounts { it.isRefreshing }
        viewModel.refresh()
        gate.complete(Unit)

        viewModel.accounts { !it.isRefreshing }
        assertEquals(1, gateway.fetchAccountCalls.size)
    }

    // Activating

    @Test
    fun anInactiveAccountCanBeActivatedAgain() = runTest {
        val id = add()
        repository.deactivate(id)
        val viewModel = viewModel()
        viewModel.accounts { it.inactive.isNotEmpty() }

        viewModel.activate(id)

        val state = viewModel.accounts { it.active.isNotEmpty() }
        assertEquals(listOf(id), state.active.map { it.account.id })
        assertTrue(state.inactive.isEmpty())
        assertTrue(state.activations.isEmpty())
    }

    @Test
    fun anActivationThatFailsSaysSoAndKeepsTheAccountInactive() = runTest {
        val id = add()
        repository.deactivate(id)
        val viewModel = viewModel()
        viewModel.accounts { it.inactive.isNotEmpty() }
        gateway.error = LibraryError.LibraryUnavailable

        viewModel.activate(id)

        val state = viewModel.accounts { it.activations[id] == Activation.FAILED }
        assertEquals(listOf(id), state.inactive.map { it.account.id })
        assertFalse(repository.observeAccount(id).first()!!.isActive)
    }

    // Bookmarks

    @Test
    fun aLoanCanBeBookmarkedFromItsRowAndTheBookmarkRemovedAgain() = runTest {
        val loans = listOf(TestData.loan(title = "Effi Briest", barcode = "M1"), TestData.loan(title = "Faust", barcode = "M2"))
        val id = add(account = TestData.account(loans = loans))
        val viewModel = viewModel()
        val state = viewModel.accounts { it.active.isNotEmpty() }
        assertTrue(state.bookmarked.isEmpty())
        val effi = state.active.single().account.account.loans.first { it.title == "Effi Briest" }

        viewModel.onToggleBookmark(accountId = id, loanId = effi.id)

        val bookmarked = viewModel.accounts { it.bookmarked.isNotEmpty() }
        assertEquals(setOf(BookmarkKey(berlin, "M1")), bookmarked.bookmarked)
        assertEquals(listOf("Effi Briest"), bookmarks.observeBookmarks().first().map { it.title })

        viewModel.onToggleBookmark(accountId = id, loanId = effi.id)

        viewModel.accounts { it.bookmarked.isEmpty() }
        assertTrue(bookmarks.observeBookmarks().first().isEmpty())
    }

    @Test
    fun aLoanThatIsntThereIsNotBookmarked() = runTest {
        val id = add()
        val viewModel = viewModel()
        viewModel.accounts { it.active.isNotEmpty() }

        viewModel.onToggleBookmark(accountId = id, loanId = 12345)
        viewModel.onToggleBookmark(accountId = 12345, loanId = 1)

        assertTrue(bookmarks.observeBookmarks().first().isEmpty())
    }
}
