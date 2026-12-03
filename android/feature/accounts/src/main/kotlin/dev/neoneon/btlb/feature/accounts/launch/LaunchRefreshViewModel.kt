package dev.neoneon.btlb.feature.accounts.launch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.AccountRefreshResult
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.updates.LaunchRefreshRule
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Where the update at launch stands */
sealed interface LaunchRefreshUiState {

    /** Whether to update isn't known yet; it takes a moment to read. */
    data object Checking : LaunchRefreshUiState

    /** The active accounts are being updated; the refreshing screen is shown. */
    data object Refreshing : LaunchRefreshUiState

    /**
     * The app is shown, updated or not.
     *
     * @property failures the accounts that couldn't be updated, until they were shown
     */
    data class Done(val failures: List<AccountRefreshResult> = emptyList()) : LaunchRefreshUiState
}

/**
 * Updates all active accounts when the app starts if [LaunchRefreshRule] says so, as
 * `BTLBAppViewModel.refresh()` does on iOS, while the app shows the refreshing screen. It lives as
 * long as the activity, so it runs once per launch, not again on rotation.
 */
class LaunchRefreshViewModel(
    private val accountRepository: AccountRepository,
    private val rule: LaunchRefreshRule,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LaunchRefreshUiState>(LaunchRefreshUiState.Checking)
    val uiState: StateFlow<LaunchRefreshUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = try {
                val isDue = rule.isDue(
                    lastSuccessfulUpdate = accountRepository.lastSuccessfulUpdate(),
                    activeAccounts = accountRepository.activeAccountCount(),
                )
                if (isDue) {
                    _uiState.value = LaunchRefreshUiState.Refreshing
                    val results = accountRepository.refreshActiveAccounts(UpdateTrigger.AUTOMATIC)
                    LaunchRefreshUiState.Done(failures = results.filter { it.error != null })
                } else {
                    LaunchRefreshUiState.Done()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The app is shown all the same; people can update by pulling the list down.
                LaunchRefreshUiState.Done()
            }
        }
    }

    /** The app showed [LaunchRefreshUiState.Done.failures]. */
    fun onFailuresShown() {
        _uiState.value = LaunchRefreshUiState.Done()
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: AccountsDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    LaunchRefreshViewModel(
                        accountRepository = dependencies.accountRepository,
                        rule = LaunchRefreshRule(dependencies.clock),
                    )
                }
            }
    }
}
