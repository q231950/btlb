package dev.neoneon.btlb.feature.accounts.account

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.withoutIds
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
 * [AccountViewModel] with the fake gateway and an in-memory database (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class AccountViewModelTest {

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

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        repository = testAccountRepository(database.accountDao(), gateway, credentialStore, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** The view model, with its state collected as a screen would */
    private fun TestScope.viewModel(): AccountViewModel {
        val viewModel = AccountViewModel(repository, gateway, clock)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun AccountViewModel.signedIn(
        predicate: (AccountUiState.SignedIn) -> Boolean = { true },
    ): AccountUiState.SignedIn =
        uiState.first { it is AccountUiState.SignedIn && predicate(it) } as AccountUiState.SignedIn

    private suspend fun signIn(): Long {
        gateway.addAccount(library, credentials, TestData.account())
        return repository.addAccount(library, credentials)
    }

    @Test
    fun withoutAnAccountTheSignInFormIsShown() = runTest {
        val viewModel = viewModel()

        assertEquals(AccountUiState.NoAccount, viewModel.uiState.first { it != AccountUiState.Loading })
    }

    @Test
    fun anAccountIsShownWithItsLibraryAndItsLoansSoonestDueFirst() = runTest {
        val viewModel = viewModel()

        signIn()

        val state = viewModel.signedIn { it.libraryName != null }
        assertEquals(TestData.account().name, state.account.account.name)
        assertEquals(TestData.berlin.name, state.libraryName)
        assertEquals(today, state.today)
        assertEquals(listOf("Der Process", "Effi Briest"), state.account.account.loans.map { it.title })
        assertFalse(state.isRefreshing)
    }

    @Test
    fun anAccountIsShownWithoutItsLibraryWhenTheListCantBeRead() = runTest {
        gateway.librariesError = IllegalStateException("no list")
        signIn()
        val viewModel = viewModel()

        assertNull(viewModel.signedIn().libraryName)
    }

    // Refreshing

    @Test
    fun refreshingLoadsTheNewLoans() = runTest {
        signIn()
        val viewModel = viewModel()
        viewModel.signedIn()
        val newLoans = listOf(TestData.loan(title = "Der Schimmelreiter", barcode = "M7"))
        gateway.addAccount(library, credentials, TestData.account(loans = newLoans))

        viewModel.refresh()

        val state = viewModel.signedIn {
            !it.isRefreshing && it.account.account.loans.withoutIds() == newLoans
        }
        assertNull(state.refreshError)
        assertEquals(listOf(library to credentials), gateway.fetchAccountCalls)
    }

    @Test
    fun aFailedRefreshSaysWhyOnceAndKeepsTheLoans() = runTest {
        signIn()
        val viewModel = viewModel()
        val before = viewModel.signedIn().account
        gateway.error = LibraryError.Network(details = "offline")

        viewModel.refresh()

        val state = viewModel.signedIn { !it.isRefreshing && it.refreshError != null }
        assertEquals(LibraryError.Network(details = "offline"), state.refreshError)
        assertEquals(before, state.account)

        viewModel.onRefreshErrorShown()
        assertNull(viewModel.signedIn().refreshError)
    }

    @Test
    fun aLibraryThatIsDownWhenRefreshingSaysSo() = runTest {
        signIn()
        val viewModel = viewModel()
        viewModel.signedIn()
        gateway.error = LibraryError.LibraryUnavailable

        viewModel.refresh()

        val state = viewModel.signedIn { it.refreshError != null }
        assertEquals(LibraryError.LibraryUnavailable, state.refreshError)
    }

    // Signing out

    @Test
    fun signingOutAsksFirstAndCanBeCancelled() = runTest {
        signIn()
        val viewModel = viewModel()
        viewModel.signedIn()

        viewModel.onSignOutRequested()
        assertTrue(viewModel.signedIn().isConfirmingSignOut)

        viewModel.onSignOutCancelled()
        assertFalse(viewModel.signedIn().isConfirmingSignOut)
        assertEquals(1, repository.observeAccounts().first().size)
    }

    @Test
    fun signingOutRemovesTheAccountAndItsPasswordAndShowsTheSignInForm() = runTest {
        signIn()
        val viewModel = viewModel()
        viewModel.signedIn()

        viewModel.onSignOutRequested()
        viewModel.onSignOutConfirmed()

        assertEquals(AccountUiState.NoAccount, viewModel.uiState.first { it == AccountUiState.NoAccount })
        assertTrue(repository.observeAccounts().first().isEmpty())
        assertTrue(credentialStore.passwords.isEmpty())
    }
}
