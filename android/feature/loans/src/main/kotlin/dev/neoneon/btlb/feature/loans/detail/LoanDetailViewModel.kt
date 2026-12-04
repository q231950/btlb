package dev.neoneon.btlb.feature.loans.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.review.AppReviewStore
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.model.AppReviewRule
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.NextReminder
import dev.neoneon.btlb.core.model.ReminderPlanner
import dev.neoneon.btlb.feature.loans.LoansDependencies
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/**
 * Where a renewal from the loan detail stands, the counterpart of the iOS `LoanViewModel`'s
 * `showsRenewalConfirmation` and `progressButtonState`.
 *
 * Idle → (Renew) → Confirming → (Cancel) → Idle, or (Renew) → Renewing → Renewed or Failed; from
 * Renewed or Failed, Renew asks again.
 */
sealed interface RenewalState {

    /** Nothing happened yet, or the confirmation was cancelled. */
    data object Idle : RenewalState

    /** The confirmation is open. */
    data object Confirming : RenewalState

    /** The library is renewing the loan. */
    data object Renewing : RenewalState

    /**
     * The library renewed the loan.
     *
     * @property newDueDate the loan's due date after the renewal, `null` if it has none
     * @property isFeedbackGiven whether the screen gave the haptic feedback for it, which it gives
     * once
     */
    data class Renewed(
        val newDueDate: LocalDate?,
        val isFeedbackGiven: Boolean = false,
    ) : RenewalState

    /**
     * The renewal failed.
     *
     * @property error why
     * @property isFeedbackGiven see [Renewed.isFeedbackGiven]
     */
    data class Failed(
        val error: LibraryError,
        val isFeedbackGiven: Boolean = false,
    ) : RenewalState
}

/** What the loan detail shows. */
sealed interface LoanDetailUiState {

    /** The loan hasn't been read yet. */
    data object Loading : LoanDetailUiState

    /** The loan isn't stored any more, for example because a refresh found it returned. */
    data object NotFound : LoanDetailUiState

    /**
     * The loan with its details.
     *
     * @property today the day the due status is counted from
     * @property renewal where a renewal stands
     * @property nextReminder when the loan is reminded of next, `null` if it isn't: it has no due
     * date, notifications are off, or Android doesn't allow them
     * @property isBookmarked whether the loan is bookmarked
     * @property requestsReview whether to ask for a rating now, after a successful renewal
     * ([AppReviewRule]), until the screen asked
     */
    data class Loaded(
        val loan: Loan,
        val today: LocalDate,
        val renewal: RenewalState = RenewalState.Idle,
        val nextReminder: NextReminder? = null,
        val isBookmarked: Boolean = false,
        val requestsReview: Boolean = false,
    ) : LoanDetailUiState
}

/**
 * A loan with its details, and its renewal (ADR 0004): follows the stored loan, so a renewal shows
 * the new due date as soon as it is stored, and walks through [RenewalState]. It says when the
 * loan is reminded of next, as `ExpirationNotificationView` does on iOS. Successful renewals are
 * counted, and after enough of them the screen asks for a rating, as `LoanViewModel` does on iOS.
 * The loan can be bookmarked and the bookmark removed again (Step 7).
 *
 * @param loanId the ID of the loan on this device
 * @param notificationsAllowed whether Android lets BTLB post notifications now
 */
class LoanDetailViewModel(
    private val loanId: Long,
    private val accountRepository: AccountRepository,
    private val clock: Clock,
    private val reminderSettings: ReminderSettingsStore,
    private val appReview: AppReviewStore,
    private val bookmarks: BookmarkRepository,
    private val notificationsAllowed: () -> Boolean,
) : ViewModel() {

    private val renewal = MutableStateFlow<RenewalState>(RenewalState.Idle)
    private val requestsReview = MutableStateFlow(false)

    /** The library of the loan's account, `null` until it is read or if the loan is gone */
    private val libraryIdentifier = MutableStateFlow<String?>(null)

    /** Whether the loan is bookmarked at its library; a loan keeps its barcode across updates */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val isBookmarked: Flow<Boolean> = combine(
        accountRepository.observeLoan(loanId).map { it?.let { loan -> BookmarkDraft.identifierOf(loan.barcode, loan.title) } },
        libraryIdentifier,
    ) { identifier, library -> identifier to library }
        .distinctUntilChanged()
        .flatMapLatest { (identifier, library) ->
            if (identifier == null || library == null) {
                flowOf(false)
            } else {
                bookmarks.observeIsBookmarked(library, identifier)
            }
        }

    val uiState: StateFlow<LoanDetailUiState> = combine(
        accountRepository.observeLoan(loanId),
        renewal,
        reminderSettings.settings,
        requestsReview,
        isBookmarked,
    ) { loan, renewal, settings, requestsReview, isBookmarked ->
        if (loan == null) {
            LoanDetailUiState.NotFound
        } else {
            val nextReminder = if (notificationsAllowed()) {
                ReminderPlanner.nextReminder(loan, settings, clock.instant(), clock.zone)
            } else {
                null
            }
            LoanDetailUiState.Loaded(
                loan = loan,
                today = LocalDate.now(clock),
                renewal = renewal,
                nextReminder = nextReminder,
                isBookmarked = isBookmarked,
                requestsReview = requestsReview,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = LoanDetailUiState.Loading,
    )

    init {
        viewModelScope.launch {
            // Without its library (the loan is gone) the loan can't be bookmarked.
            libraryIdentifier.value = try {
                accountRepository.libraryIdentifierOfLoan(loanId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }

    /** Bookmarks the loan, or removes its bookmark if it has one. */
    fun onToggleBookmark() {
        val loan = (uiState.value as? LoanDetailUiState.Loaded)?.loan ?: return
        val library = libraryIdentifier.value ?: return

        viewModelScope.launch {
            try {
                bookmarks.toggle(BookmarkDraft.fromLoan(loan, library))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The bookmark button shows what is stored, so it shows that nothing changed.
            }
        }
    }

    /**
     * Asks whether to renew the loan. Does nothing for a loan that can't be renewed or while a
     * renewal is running.
     */
    fun onRenewRequested() {
        val loan = (uiState.value as? LoanDetailUiState.Loaded)?.loan ?: return
        if (!loan.canRenew) return

        renewal.update { current ->
            when (current) {
                RenewalState.Renewing, RenewalState.Confirming -> current
                else -> RenewalState.Confirming
            }
        }
    }

    /** Closes the confirmation without renewing. */
    fun onRenewCancelled() {
        renewal.update { current -> if (current == RenewalState.Confirming) RenewalState.Idle else current }
    }

    /** Renews the loan after the confirmation. */
    fun onRenewConfirmed() {
        if (!renewal.compareAndSet(RenewalState.Confirming, RenewalState.Renewing)) return

        viewModelScope.launch {
            renewal.value = try {
                val renewed = accountRepository.renew(loanId)
                countRenewal()
                RenewalState.Renewed(newDueDate = renewed.dueDate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: LibraryException) {
                RenewalState.Failed(error = e.error)
            } catch (e: Exception) {
                RenewalState.Failed(error = LibraryError.Unknown(details = e.toString()))
            }
        }
    }

    /** The screen asked for a rating; the counts start again. */
    fun onReviewRequested() {
        if (!requestsReview.compareAndSet(true, false)) return
        viewModelScope.launch { appReview.recordRequest(clock.instant()) }
    }

    /** Counts the renewal, and asks for a rating if the counts say so */
    private suspend fun countRenewal() {
        try {
            appReview.recordRenewal()
            if (AppReviewRule.shouldRequestReview(appReview.counts(), clock.instant(), clock.zone)) {
                requestsReview.value = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The rating is a nicety; the renewal worked all the same.
        }
    }

    /** The screen gave the haptic feedback for the renewal's result. */
    fun onRenewalFeedbackGiven() {
        renewal.update { current ->
            when (current) {
                is RenewalState.Renewed -> current.copy(isFeedbackGiven = true)
                is RenewalState.Failed -> current.copy(isFeedbackGiven = true)
                else -> current
            }
        }
    }

    companion object {

        /** Creates the view model of the loan with the given ID with the app's dependencies. */
        fun factory(loanId: Long, dependencies: LoansDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    LoanDetailViewModel(
                        loanId = loanId,
                        accountRepository = dependencies.accountRepository,
                        clock = dependencies.clock,
                        reminderSettings = dependencies.reminderSettings,
                        appReview = dependencies.appReview,
                        bookmarks = dependencies.bookmarkRepository,
                        notificationsAllowed = dependencies::notificationsAllowed,
                    )
                }
            }
    }
}
