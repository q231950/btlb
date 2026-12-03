package dev.neoneon.btlb.feature.accounts.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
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

/**
 * What the accounts part of the app shows. In Step 1 there is at most one account: without one the
 * app shows the sign-in form, with one the account and its loans.
 */
sealed interface AccountUiState {

    /** The stored accounts haven't been read yet. */
    data object Loading : AccountUiState

    /** There is no account on this device: the sign-in form is shown. */
    data object NoAccount : AccountUiState

    /**
     * An account with its loans, the soonest due first.
     *
     * @property libraryName the name of the account's library, or `null` while paper's library list
     * isn't read or the library isn't in it any more
     * @property today the day the due status of the loans is counted from
     * @property isRefreshing whether the account is being updated
     * @property isConfirmingSignOut whether the sign-out confirmation is open
     * @property refreshError why the last update failed, until it was shown
     */
    data class SignedIn(
        val account: SignedInAccount,
        val libraryName: String?,
        val today: LocalDate,
        val isRefreshing: Boolean = false,
        val isConfirmingSignOut: Boolean = false,
        val refreshError: LibraryError? = null,
    ) : AccountUiState
}

/**
 * The account on this device and its loans (ADR 0004): follows the stored accounts, updates the
 * account when pulled down, and signs out after a confirmation.
 */
class AccountViewModel(
    private val accountRepository: AccountRepository,
    private val paperGateway: PaperGateway,
    private val clock: Clock,
) : ViewModel() {

    /** What happens on the screen that isn't stored: refreshing, the dialog, the last error */
    private data class ScreenState(
        val isRefreshing: Boolean = false,
        val isConfirmingSignOut: Boolean = false,
        val refreshError: LibraryError? = null,
    )

    private val screenState = MutableStateFlow(ScreenState())
    private val libraries = MutableStateFlow<List<Library>>(emptyList())

    val uiState: StateFlow<AccountUiState> = combine(
        accountRepository.observeAccounts().map { it.firstOrNull() },
        libraries,
        screenState,
    ) { account, libraries, screen ->
        if (account == null) {
            AccountUiState.NoAccount
        } else {
            AccountUiState.SignedIn(
                account = account,
                libraryName = libraries
                    .firstOrNull { it.identifier == account.libraryIdentifier }
                    ?.name,
                today = LocalDate.now(clock),
                isRefreshing = screen.isRefreshing,
                isConfirmingSignOut = screen.isConfirmingSignOut,
                refreshError = screen.refreshError,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = AccountUiState.Loading,
    )

    init {
        viewModelScope.launch {
            // Only for the library's name; without it the screen shows the account without it.
            try {
                libraries.value = paperGateway.libraries()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                libraries.value = emptyList()
            }
        }
    }

    /** Updates the account from its library, for example when the list is pulled down. */
    fun refresh() {
        val account = (uiState.value as? AccountUiState.SignedIn)?.account ?: return
        if (screenState.value.isRefreshing) return

        screenState.update { it.copy(isRefreshing = true, refreshError = null) }
        viewModelScope.launch {
            val error = try {
                accountRepository.refresh(account.id)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: LibraryException) {
                e.error
            } catch (e: Exception) {
                LibraryError.Unknown(details = e.toString())
            }
            screenState.update { it.copy(isRefreshing = false, refreshError = error) }
        }
    }

    /** The screen showed [AccountUiState.SignedIn.refreshError]. */
    fun onRefreshErrorShown() {
        screenState.update { it.copy(refreshError = null) }
    }

    /** Asks whether to sign out. */
    fun onSignOutRequested() {
        screenState.update { it.copy(isConfirmingSignOut = true) }
    }

    fun onSignOutCancelled() {
        screenState.update { it.copy(isConfirmingSignOut = false) }
    }

    /**
     * Removes the account, its loans and its password from the device; the app then shows the
     * sign-in form.
     */
    fun onSignOutConfirmed() {
        val account = (uiState.value as? AccountUiState.SignedIn)?.account
        screenState.update { ScreenState() }
        if (account == null) return

        viewModelScope.launch {
            try {
                accountRepository.deleteAccount(account.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The account is still there, so the screen stays and says it didn't work.
                screenState.update { it.copy(refreshError = LibraryError.Unknown(e.toString())) }
            }
        }
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: AccountsDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    AccountViewModel(
                        accountRepository = dependencies.accountRepository,
                        paperGateway = dependencies.paperGateway,
                        clock = dependencies.clock,
                    )
                }
            }
    }
}
