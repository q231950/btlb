package dev.neoneon.btlb.feature.accounts.launch

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.updates.LaunchRefreshRule
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.testing.FakeAccountUpdateDates
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * [LaunchRefreshViewModel] with the fake gateway, fake update dates and an in-memory database.
 */
@RunWith(AndroidJUnit4::class)
class LaunchRefreshViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val now: Instant = Instant.parse("2026-11-03T11:00:00Z")
    private val clock: Clock = Clock.fixed(now, ZoneId.of("Europe/Berlin"))
    private val berlin = TestData.berlin.identifier
    private val hamburg = TestData.hamburg.identifier
    private val credentials = TestData.credentials

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var updateDates: FakeAccountUpdateDates
    private lateinit var repository: AccountRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        updateDates = FakeAccountUpdateDates()
        repository = testAccountRepository(
            accountDao = database.accountDao(),
            paperGateway = gateway,
            clock = clock,
            updateDates = updateDates,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun viewModel() = LaunchRefreshViewModel(repository, LaunchRefreshRule(clock))

    private suspend fun LaunchRefreshViewModel.done(): LaunchRefreshUiState.Done =
        uiState.first { it is LaunchRefreshUiState.Done } as LaunchRefreshUiState.Done

    /** Adds accounts at Berlin and Hamburg, then sets the last update to the given time. */
    private suspend fun addAccountsLastUpdated(lastUpdate: Instant) {
        gateway.addAccount(berlin, credentials, TestData.account())
        gateway.addAccount(hamburg, credentials, TestData.account())
        repository.addAccount(berlin, credentials)
        repository.addAccount(hamburg, credentials)
        // Adding counts as a manual update; this replaces it
        updateDates.setLastUpdate(UpdateTrigger.MANUAL, lastUpdate)
    }

    @Test
    fun accountsUpdatedMoreThan12HoursAgoAreUpdatedWhileTheRefreshingScreenShows() = runTest {
        addAccountsLastUpdated(now.minus(Duration.ofHours(13)))
        val gate = CompletableDeferred<Unit>()
        gateway.fetchGates[berlin] = gate

        val viewModel = viewModel()

        viewModel.uiState.first { it == LaunchRefreshUiState.Refreshing }
        gate.complete(Unit)
        assertEquals(LaunchRefreshUiState.Done(), viewModel.done())
        assertEquals(2, gateway.fetchAccountCalls.size)
        assertEquals(now, updateDates.automatic)
    }

    @Test
    fun accountsUpdatedWithinTheLast12HoursAreNotUpdated() = runTest {
        addAccountsLastUpdated(now.minus(Duration.ofHours(11)))

        val viewModel = viewModel()

        assertEquals(LaunchRefreshUiState.Done(), viewModel.done())
        assertTrue(gateway.fetchAccountCalls.isEmpty())
    }

    @Test
    fun withoutActiveAccountsNothingIsUpdated() = runTest {
        gateway.addAccount(berlin, credentials, TestData.account())
        val id = repository.addAccount(berlin, credentials)
        repository.deactivate(id)
        updateDates.setLastUpdate(
            UpdateTrigger.MANUAL,
            now.minus(Duration.ofDays(2)),
        )

        val viewModel = viewModel()

        assertEquals(LaunchRefreshUiState.Done(), viewModel.done())
        assertTrue(gateway.fetchAccountCalls.isEmpty())
    }

    @Test
    fun theAccountsThatFailedAreShownOnceAfterwards() = runTest {
        addAccountsLastUpdated(now.minus(Duration.ofDays(1)))
        gateway.libraryErrors[hamburg] = LibraryError.LibraryUnavailable

        val viewModel = viewModel()

        val done = viewModel.uiState.first {
            it is LaunchRefreshUiState.Done && it.failures.isNotEmpty()
        } as LaunchRefreshUiState.Done
        assertEquals(listOf(LibraryError.LibraryUnavailable), done.failures.map { it.error })

        viewModel.onFailuresShown()
        assertEquals(LaunchRefreshUiState.Done(), viewModel.uiState.value)
    }
}
