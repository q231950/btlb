package dev.neoneon.btlb.feature.accounts.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.AccountRefreshResult
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkKey
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/**
 * An account in the list, with the name of its library, `null` while paper's library list isn't
 * read or the library isn't in it any more
 */
data class AccountItem(
    val account: SignedInAccount,
    val libraryName: String?,
)

/**
 * What TalkBack, and everyone, is told after the accounts were updated without errors, as
 * `RefreshAnnouncement` on iOS: for example "Accounts updated. 2 loans due within 3 days."
 */
sealed interface RefreshAnnouncement {

    /** No loan is due within the reminder days of the settings. */
    data object Updated : RefreshAnnouncement

    /** [count] loans are overdue or due within [days] days. */
    data class UpdatedWithLoansDueSoon(val count: Int, val days: Int) : RefreshAnnouncement
}

/** An inactive account that is being activated, or whose activation failed */
enum class Activation { ACTIVATING, FAILED }

/**
 * What the list of accounts shows.
 */
sealed interface AccountsUiState {

    /** The stored accounts haven't been read yet. */
    data object Loading : AccountsUiState

    /** There is no account on this device: the list says so and offers to add one. */
    data object NoAccounts : AccountsUiState

    /**
     * The accounts: the active ones with their loans and charges, then the inactive ones, which
     * can be activated or edited, each in the order they were added.
     *
     * @property today the day the due status of the loans is counted from
     * @property isRefreshing whether the active accounts are being updated
     * @property refreshFailures the accounts the last update failed for, until they were shown
     * @property announcement how the last update went when nothing failed, until it was shown
     * @property activations the inactive accounts being activated, or whose activation failed, by ID
     * @property bookmarked the keys of the bookmarks, to tell which loans are bookmarked
     * ([BookmarkDraft.key] of a loan's draft)
     */
    data class Accounts(
        val active: List<AccountItem>,
        val inactive: List<AccountItem>,
        val today: LocalDate,
        val isRefreshing: Boolean = false,
        val refreshFailures: List<AccountRefreshResult> = emptyList(),
        val announcement: RefreshAnnouncement? = null,
        val activations: Map<Long, Activation> = emptyMap(),
        val bookmarked: Set<BookmarkKey> = emptySet(),
    ) : AccountsUiState
}

/**
 * The accounts on this device with their loans (ADR 0004), the counterpart of
 * `AccountsSectionViewModel` on iOS: follows the stored accounts, updates all active accounts when
 * the list is pulled down and says how it went, and activates inactive accounts.
 *
 * Loans can be bookmarked from their rows (Step 7).
 *
 * @param reminderSettings for the reminder days, within which loans count as due soon
 */
class AccountsViewModel(
    private val accountRepository: AccountRepository,
    private val paperGateway: PaperGateway,
    private val clock: Clock,
    private val reminderSettings: ReminderSettingsStore,
    private val bookmarks: BookmarkRepository,
) : ViewModel() {

    /** What happens on the screen that isn't stored */
    private data class ScreenState(
        val isRefreshing: Boolean = false,
        val refreshFailures: List<AccountRefreshResult> = emptyList(),
        val announcement: RefreshAnnouncement? = null,
        val activations: Map<Long, Activation> = emptyMap(),
    )

    private val screenState = MutableStateFlow(ScreenState())
    private val libraries = MutableStateFlow<List<Library>>(emptyList())

    val uiState: StateFlow<AccountsUiState> = combine(
        accountRepository.observeAccounts(),
        libraries,
        screenState,
        bookmarks.observeKeys(),
    ) { accounts, libraries, screen, bookmarked ->
        if (accounts.isEmpty()) {
            AccountsUiState.NoAccounts
        } else {
            val items = accounts.map { account ->
                AccountItem(
                    account = account,
                    libraryName = libraries
                        .firstOrNull { it.identifier == account.libraryIdentifier }
                        ?.name,
                )
            }
            AccountsUiState.Accounts(
                active = items.filter { it.account.isActive },
                inactive = items.filterNot { it.account.isActive },
                today = LocalDate.now(clock),
                isRefreshing = screen.isRefreshing,
                refreshFailures = screen.refreshFailures,
                announcement = screen.announcement,
                // Only for accounts that are still inactive
                activations = screen.activations.filterKeys { id ->
                    accounts.any { it.id == id && !it.isActive }
                },
                bookmarked = bookmarked,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = AccountsUiState.Loading,
    )

    init {
        viewModelScope.launch {
            // Only for the libraries' names; without them the headers show none.
            try {
                libraries.value = paperGateway.libraries()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                libraries.value = emptyList()
            }
        }
    }

    /**
     * Updates all active accounts at once, for example when the list is pulled down. Afterwards
     * the screen lists the accounts that failed, or, when none did, says how many loans are due
     * soon.
     */
    fun refresh() {
        if (screenState.value.isRefreshing) return

        screenState.update {
            it.copy(isRefreshing = true, refreshFailures = emptyList(), announcement = null)
        }
        viewModelScope.launch {
            val results = try {
                accountRepository.refreshActiveAccounts(UpdateTrigger.MANUAL)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not an account's failure, for example the database: listed without a name
                val error = LibraryError.Unknown(details = e.toString())
                listOf(AccountRefreshResult(accountId = 0, title = "", error = error))
            }
            val failures = results.filter { it.error != null }
            val announcement = if (failures.isEmpty() && results.isNotEmpty()) {
                announcement()
            } else {
                null
            }
            screenState.update {
                it.copy(
                    isRefreshing = false,
                    refreshFailures = failures,
                    announcement = announcement,
                )
            }
        }
    }

    /**
     * Bookmarks the loan with the given ID of the account with the given ID, or removes its
     * bookmark if it has one.
     */
    fun onToggleBookmark(accountId: Long, loanId: Long) {
        val state = uiState.value as? AccountsUiState.Accounts ?: return
        val account = (state.active + state.inactive).firstOrNull { it.account.id == accountId }?.account ?: return
        val loan = account.account.loans.firstOrNull { it.id == loanId } ?: return

        viewModelScope.launch {
            try {
                bookmarks.toggle(BookmarkDraft.fromLoan(loan, account.libraryIdentifier))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The rows show what is stored, so they show that nothing changed.
            }
        }
    }

    /** The screen showed [AccountsUiState.Accounts.refreshFailures]. */
    fun onRefreshFailuresShown() {
        screenState.update { it.copy(refreshFailures = emptyList()) }
    }

    /** The screen showed [AccountsUiState.Accounts.announcement]. */
    fun onAnnouncementShown() {
        screenState.update { it.copy(announcement = null) }
    }

    /**
     * Activates an inactive account, which updates it first, as iOS signs in to activate it. If
     * that fails, the account stays inactive and says so.
     */
    fun activate(accountId: Long) {
        if (screenState.value.activations[accountId] == Activation.ACTIVATING) return

        setActivation(accountId, Activation.ACTIVATING)
        viewModelScope.launch {
            try {
                accountRepository.activate(accountId)
                setActivation(accountId, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setActivation(accountId, Activation.FAILED)
            }
        }
    }

    private fun setActivation(accountId: Long, activation: Activation?) {
        screenState.update { state ->
            val activations = if (activation == null) {
                state.activations - accountId
            } else {
                state.activations + (accountId to activation)
            }
            state.copy(activations = activations)
        }
    }

    /** What to announce after an update without errors, with the loans as they are stored now */
    private suspend fun announcement(): RefreshAnnouncement {
        val days = reminderSettings.settings.first().reminderDays
        val lastDueSoonDay = LocalDate.now(clock).plusDays(days.toLong())
        val dueSoon = accountRepository.observeAccounts().first()
            .filter { it.isActive }
            .flatMap { it.account.loans }
            .count { loan -> loan.dueDate?.let { !it.isAfter(lastDueSoonDay) } == true }
        return if (dueSoon > 0) {
            RefreshAnnouncement.UpdatedWithLoansDueSoon(count = dueSoon, days = days)
        } else {
            RefreshAnnouncement.Updated
        }
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: AccountsDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    AccountsViewModel(
                        accountRepository = dependencies.accountRepository,
                        paperGateway = dependencies.paperGateway,
                        clock = dependencies.clock,
                        reminderSettings = dependencies.reminderSettings,
                        bookmarks = dependencies.bookmarkRepository,
                    )
                }
            }
    }
}
