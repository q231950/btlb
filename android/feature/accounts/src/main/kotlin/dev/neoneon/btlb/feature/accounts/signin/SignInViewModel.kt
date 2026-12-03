package dev.neoneon.btlb.feature.accounts.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Collator
import kotlin.coroutines.cancellation.CancellationException

/**
 * What the sign-in form shows.
 *
 * @property libraries the libraries people can sign in to, by name
 * @property librariesFailed whether paper's library list couldn't be read; the form offers to try
 * again
 * @property error why the last sign-in failed, until the form is changed
 * @property addedAccountId the ID of the account once it was added, to leave the form
 */
data class SignInUiState(
    val libraries: List<Library> = emptyList(),
    val isLoadingLibraries: Boolean = true,
    val librariesFailed: Boolean = false,
    val selectedLibrary: Library? = null,
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isSigningIn: Boolean = false,
    val error: LibraryError? = null,
    val addedAccountId: Long? = null,
) {
    /** Whether the form is complete and nothing is running, so the sign-in button can be pressed */
    val canSignIn: Boolean
        get() = selectedLibrary != null && username.isNotBlank() && password.isNotEmpty() &&
            !isSigningIn

    /** Leaves the password out, so it doesn't end up in logs. */
    override fun toString(): String =
        "SignInUiState(libraries=${libraries.size}, isLoadingLibraries=$isLoadingLibraries, " +
            "librariesFailed=$librariesFailed, selectedLibrary=${selectedLibrary?.identifier}, " +
            "username=$username, password=***, isPasswordVisible=$isPasswordVisible, " +
            "isSigningIn=$isSigningIn, error=$error, addedAccountId=$addedAccountId)"
}

/**
 * The sign-in form: a library, a username and a password (ADR 0004). Signing in adds the account
 * through [AccountRepository], with a random avatar and its name; the list then shows it, as it
 * follows the stored accounts.
 *
 * The counterpart of `SignInViewModel.swift` in the iOS `Accounts` package.
 */
class SignInViewModel(
    private val accountRepository: AccountRepository,
    private val paperGateway: PaperGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignInUiState())
    val uiState: StateFlow<SignInUiState> = _uiState.asStateFlow()

    init {
        loadLibraries()
    }

    /** Reads the libraries people can sign in to from paper, again after it failed. */
    fun loadLibraries() {
        _uiState.update { it.copy(isLoadingLibraries = true, librariesFailed = false) }
        viewModelScope.launch {
            try {
                val collator = Collator.getInstance()
                val byName = compareBy<Library, String>(collator) { it.name }
                    .thenBy(collator) { it.subtitle }
                val libraries = paperGateway.libraries()
                    .filter { it.enabledForLogin }
                    .sortedWith(byName)
                _uiState.update { it.copy(libraries = libraries, isLoadingLibraries = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingLibraries = false, librariesFailed = true) }
            }
        }
    }

    fun onLibrarySelected(library: Library) {
        _uiState.update { it.copy(selectedLibrary = library, error = null) }
    }

    fun onUsernameChange(username: String) {
        _uiState.update { it.copy(username = username, error = null) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, error = null) }
    }

    fun onPasswordVisibilityToggle() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    /**
     * Signs in with what the form holds. On success the username and password are cleared from the
     * form, so they don't stay in memory, and [SignInUiState.addedAccountId] is set; on failure
     * [SignInUiState.error] says why.
     */
    fun signIn() {
        val state = _uiState.value
        val library = state.selectedLibrary
        if (!state.canSignIn || library == null) return

        _uiState.update { it.copy(isSigningIn = true, error = null) }
        viewModelScope.launch {
            val credentials =
                Credentials(username = state.username.trim(), password = state.password)
            try {
                val id = accountRepository.addAccount(library.identifier, credentials)
                _uiState.update {
                    it.copy(
                        addedAccountId = id,
                        username = "",
                        password = "",
                        isPasswordVisible = false,
                        isSigningIn = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LibraryException) {
                _uiState.update { it.copy(isSigningIn = false, error = e.error) }
            } catch (e: Exception) {
                // For example the credential store failing (ADR 0008)
                _uiState.update {
                    it.copy(isSigningIn = false, error = LibraryError.Unknown(details = e.toString()))
                }
            }
        }
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: AccountsDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    SignInViewModel(dependencies.accountRepository, dependencies.paperGateway)
                }
            }
    }
}
