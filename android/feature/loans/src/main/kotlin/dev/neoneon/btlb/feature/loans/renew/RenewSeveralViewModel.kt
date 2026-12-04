package dev.neoneon.btlb.feature.loans.renew

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.review.AppReviewStore
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.feature.loans.LoansDependencies
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** A loan that can be renewed, with the name of the account it is on */
data class RenewableItem(
    val loan: Loan,
    val accountTitle: String,
)

/** A loan that was renewed, with its new due date, `null` if it has none */
data class RenewedItem(val title: String, val newDueDate: LocalDate?)

/** A loan that wasn't renewed, and why */
data class FailedItem(val title: String, val error: LibraryError)

/**
 * How renewing the chosen loans went, as the iOS "Renew items" Shortcut tells it: all of them were
 * renewed, only some, or none.
 *
 * @property renewed the loans that were renewed, in the order they were listed
 * @property failed the loans that weren't, in the same order
 */
data class RenewalOutcome(
    val renewed: List<RenewedItem>,
    val failed: List<FailedItem>,
) {
    /** The number of loans that were chosen */
    val chosenCount: Int get() = renewed.size + failed.size

    val isAllRenewed: Boolean get() = failed.isEmpty()

    val isNoneRenewed: Boolean get() = renewed.isEmpty()
}

/** What "Renew items" shows. */
sealed interface RenewSeveralUiState {

    /** The accounts haven't been read yet. */
    data object Loading : RenewSeveralUiState

    /**
     * No loan of an active account can be renewed, for example because there is no account, or the
     * loans were renewed as often as the library allows: the screen says so, as iOS's Shortcut does.
     */
    data object NothingRenewable : RenewSeveralUiState

    /**
     * The renewable loans of all active accounts, the soonest due first, to choose from.
     *
     * @property selected the IDs of the chosen loans
     * @property today the day the due status is counted from
     * @property showsNoSelectionHint whether to say that nothing was chosen, after people asked to
     * renew without choosing, until they choose something
     */
    data class Choosing(
        val items: List<RenewableItem>,
        val selected: Set<Long>,
        val today: LocalDate,
        val showsNoSelectionHint: Boolean = false,
    ) : RenewSeveralUiState

    /** The library is renewing [count] loans. */
    data class Renewing(val count: Int) : RenewSeveralUiState

    /** All chosen loans were tried; [outcome] says how it went. */
    data class Done(val outcome: RenewalOutcome) : RenewSeveralUiState
}

/**
 * Renewing several loans of all active accounts at once, the counterpart of iOS's "Renew items"
 * App Intent (ADR 0017): choose from the renewable loans, renew them together through
 * [AccountRepository.renew], the renewal of Step 2, and see how each went. Renewing without choosing
 * anything renews nothing and says so, as the Shortcut does.
 *
 * The loans are renewed at the same time, one coroutine each; one that fails doesn't stop the
 * others. Successful renewals count towards the rating prompt, as iOS counts them for its Shortcut;
 * the prompt itself comes from the loan detail.
 */
class RenewSeveralViewModel(
    private val accountRepository: AccountRepository,
    private val appReview: AppReviewStore,
    private val clock: Clock,
) : ViewModel() {

    /** What people did on the screen, which isn't stored */
    private sealed interface Phase {

        data class Choosing(val selected: Set<Long> = emptySet(), val showsNoSelectionHint: Boolean = false) : Phase

        data class Renewing(val count: Int) : Phase

        data class Done(val outcome: RenewalOutcome) : Phase
    }

    private val phase = MutableStateFlow<Phase>(Phase.Choosing())

    val uiState: StateFlow<RenewSeveralUiState> = combine(
        accountRepository.observeAccounts().map(::renewableItems),
        phase,
    ) { items, step ->
        when (step) {
            is Phase.Choosing ->
                if (items.isEmpty()) {
                    RenewSeveralUiState.NothingRenewable
                } else {
                    val ids = items.mapTo(mutableSetOf()) { it.loan.id }
                    RenewSeveralUiState.Choosing(
                        items = items,
                        // A loan that is gone meanwhile, for example after an update, isn't chosen any more
                        selected = step.selected.filterTo(mutableSetOf()) { it in ids },
                        today = LocalDate.now(clock),
                        showsNoSelectionHint = step.showsNoSelectionHint,
                    )
                }
            is Phase.Renewing -> RenewSeveralUiState.Renewing(step.count)
            is Phase.Done -> RenewSeveralUiState.Done(step.outcome)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = RenewSeveralUiState.Loading,
    )

    /** Chooses the loan with the given ID, or takes it back if it is chosen. */
    fun onToggle(loanId: Long) {
        phase.update { current ->
            if (current is Phase.Choosing) {
                val selected = if (loanId in current.selected) current.selected - loanId else current.selected + loanId
                current.copy(selected = selected, showsNoSelectionHint = false)
            } else {
                current
            }
        }
    }

    /** Chooses every renewable loan. */
    fun onSelectAll() {
        val items = (uiState.value as? RenewSeveralUiState.Choosing)?.items ?: return
        phase.update { current ->
            if (current is Phase.Choosing) {
                current.copy(selected = items.mapTo(mutableSetOf()) { it.loan.id }, showsNoSelectionHint = false)
            } else {
                current
            }
        }
    }

    /** Takes every choice back. */
    fun onClearSelection() {
        phase.update { current -> if (current is Phase.Choosing) current.copy(selected = emptySet()) else current }
    }

    /**
     * Renews the chosen loans. With none chosen nothing is renewed and the screen says so; while
     * renewing, or once it is done, this does nothing.
     */
    fun onRenew() {
        val current = phase.value as? Phase.Choosing ?: return
        val state = uiState.value as? RenewSeveralUiState.Choosing ?: return

        val chosen = state.items.filter { it.loan.id in state.selected }
        if (chosen.isEmpty()) {
            phase.update { if (it is Phase.Choosing) it.copy(showsNoSelectionHint = true) else it }
            return
        }
        if (!phase.compareAndSet(current, Phase.Renewing(chosen.size))) return

        viewModelScope.launch {
            val outcome = renew(chosen)
            phase.value = Phase.Done(outcome)
        }
    }

    /** After the result: back to the loans that can still be renewed, with nothing chosen. */
    fun onRenewMore() {
        phase.update { current -> if (current is Phase.Done) Phase.Choosing() else current }
    }

    private suspend fun renew(chosen: List<RenewableItem>): RenewalOutcome {
        val results = coroutineScope {
            chosen.map { item -> async { renewCatching(item) } }.awaitAll()
        }
        val renewed = results.filterIsInstance<Attempt.Renewed>()
        renewed.forEach { countRenewal() }

        return RenewalOutcome(
            renewed = renewed.map { RenewedItem(it.item.loan.title, it.newDueDate) },
            failed = results.filterIsInstance<Attempt.Failed>().map { FailedItem(it.item.loan.title, it.error) },
        )
    }

    private sealed interface Attempt {
        val item: RenewableItem

        data class Renewed(override val item: RenewableItem, val newDueDate: LocalDate?) : Attempt

        data class Failed(override val item: RenewableItem, val error: LibraryError) : Attempt
    }

    private suspend fun renewCatching(item: RenewableItem): Attempt =
        try {
            Attempt.Renewed(item, accountRepository.renew(item.loan.id).dueDate)
        } catch (e: CancellationException) {
            throw e
        } catch (e: LibraryException) {
            Attempt.Failed(item, e.error)
        } catch (e: Exception) {
            Attempt.Failed(item, LibraryError.Unknown(details = e.toString()))
        }

    /** Counts a renewal for the rating prompt, which is a nicety: the renewal worked all the same. */
    private suspend fun countRenewal() {
        try {
            appReview.recordRenewal()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not counted
        }
    }

    companion object {

        /**
         * The loans that can be renewed in the active accounts, the soonest due first, those without
         * a due date last. Inactive accounts are left out, as iOS's `renewableOnly` items are.
         */
        internal fun renewableItems(accounts: List<SignedInAccount>): List<RenewableItem> =
            accounts
                .filter { it.isActive }
                .flatMap { account ->
                    account.account.loans.filter { it.canRenew }.map { RenewableItem(it, account.title) }
                }
                .sortedWith(compareBy<RenewableItem> { it.loan.dueDate == null }.thenBy { it.loan.dueDate })

        /** Creates the view model with the app's dependencies. */
        fun factory(dependencies: LoansDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RenewSeveralViewModel(
                    accountRepository = dependencies.accountRepository,
                    appReview = dependencies.appReview,
                    clock = dependencies.clock,
                )
            }
        }
    }
}
