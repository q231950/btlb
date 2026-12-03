package dev.neoneon.btlb.feature.accounts.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.AccountExistsException
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.LibraryException
import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Collator
import kotlin.coroutines.cancellation.CancellationException

/** Why saving, activating or deleting an account didn't work */
sealed interface AccountEditError {

    /** The library refused the new credentials, or couldn't be reached. */
    data class Library(val error: LibraryError) : AccountEditError

    /** Another account on this device has the username at the library. */
    data object AccountExists : AccountEditError

    /** Activating the account failed, as it couldn't be updated. */
    data class Activation(val error: LibraryError) : AccountEditError
}

/**
 * What the settings of an account show: a form with what can be changed, filled in from the stored
 * account once.
 *
 * @property libraries the libraries people can sign in to, by name, for choosing another one
 * @property libraryIdentifier the account's library, as chosen in the form
 * @property password a new password, empty to keep the stored one; BTLB doesn't show it
 * @property isActive whether the stored account is active
 * @property isSaved whether the changes were stored, to leave the screen
 * @property isGone whether the account isn't stored (any more), to leave the screen
 * @property deletedAccountName the account's name once it was deleted here, to leave the screen and
 * say so
 */
data class AccountEditUiState(
    val isLoading: Boolean = true,
    val displayName: String = "",
    val avatar: Avatar = Avatar.DEFAULT,
    val libraries: List<Library> = emptyList(),
    val libraryIdentifier: String = "",
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isActive: Boolean = true,
    val isChangingActivation: Boolean = false,
    val isSaving: Boolean = false,
    val isConfirmingDelete: Boolean = false,
    val isDeleting: Boolean = false,
    val error: AccountEditError? = null,
    val isSaved: Boolean = false,
    val isGone: Boolean = false,
    val deletedAccountName: String? = null,
) {
    /**
     * The library chosen in the form, `null` while paper's list isn't read or the library isn't in
     * it any more; the form then asks to choose one
     */
    val library: Library? get() = libraries.firstOrNull { it.identifier == libraryIdentifier }

    /** Whether the form is complete and nothing is running, so it can be saved */
    val canSave: Boolean
        get() = !isLoading && displayName.isNotBlank() && username.isNotBlank() &&
            libraryIdentifier.isNotEmpty() && !isSaving && !isChangingActivation && !isDeleting

    /** Leaves the password out, so it doesn't end up in logs. */
    override fun toString(): String =
        "AccountEditUiState(isLoading=$isLoading, displayName=$displayName, avatar=$avatar, " +
            "libraries=${libraries.size}, libraryIdentifier=$libraryIdentifier, " +
            "username=$username, password=***, isActive=$isActive, " +
            "isChangingActivation=$isChangingActivation, isSaving=$isSaving, " +
            "isConfirmingDelete=$isConfirmingDelete, isDeleting=$isDeleting, error=$error, " +
            "isSaved=$isSaved, isGone=$isGone, deletedAccountName=$deletedAccountName)"
}

/**
 * The settings of an account (ADR 0004), the counterpart of `AccountEditViewModel` on iOS: its
 * name, avatar, library and credentials, saved together, where new credentials or another library
 * are signed in to first; whether it is active, changed at once; and deleting it after a
 * confirmation, which removes its password too.
 */
class AccountEditViewModel(
    private val accountId: Long,
    private val accountRepository: AccountRepository,
    private val paperGateway: PaperGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountEditUiState())
    val uiState: StateFlow<AccountEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            accountRepository.observeAccount(accountId).collect { account ->
                onStoredAccount(account)
            }
        }
        viewModelScope.launch {
            // For the library's name and choosing another one; without them the form keeps the
            // account's library.
            try {
                val collator = Collator.getInstance()
                val byName = compareBy<Library, String>(collator) { it.name }
                    .thenBy(collator) { it.subtitle }
                val libraries = paperGateway.libraries()
                    .filter { it.enabledForLogin }
                    .sortedWith(byName)
                _uiState.update { it.copy(libraries = libraries) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(libraries = emptyList()) }
            }
        }
    }

    /** The form is filled in once; afterwards only whether the account is active follows it. */
    private fun onStoredAccount(account: SignedInAccount?) {
        _uiState.update { state ->
            when {
                // Deleted here, the screen leaves with deletedAccountName instead
                account == null -> state.copy(
                    isGone = !state.isDeleting && state.deletedAccountName == null,
                )
                state.isLoading -> state.copy(
                    isLoading = false,
                    displayName = account.title,
                    avatar = account.avatar,
                    libraryIdentifier = account.libraryIdentifier,
                    username = account.username,
                    isActive = account.isActive,
                )
                else -> state.copy(isActive = account.isActive)
            }
        }
    }

    fun onDisplayNameChange(displayName: String) {
        _uiState.update { it.copy(displayName = displayName, error = null) }
    }

    fun onAvatarSelected(avatar: Avatar) {
        _uiState.update { it.copy(avatar = avatar) }
    }

    fun onLibrarySelected(library: Library) {
        _uiState.update { it.copy(libraryIdentifier = library.identifier, error = null) }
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
     * Stores the form. With a new library, username or password the library is signed in to first;
     * if it refuses, nothing is stored and [AccountEditUiState.error] says why. Afterwards
     * [AccountEditUiState.isSaved] is set and the password is cleared from the form.
     */
    fun save() {
        val state = _uiState.value
        if (!state.canSave) return

        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val error = try {
                accountRepository.editAccount(
                    id = accountId,
                    displayName = state.displayName.trim(),
                    avatar = state.avatar,
                    libraryIdentifier = state.libraryIdentifier,
                    username = state.username.trim(),
                    password = state.password.ifEmpty { null },
                )
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: AccountExistsException) {
                AccountEditError.AccountExists
            } catch (e: LibraryException) {
                AccountEditError.Library(e.error)
            } catch (e: Exception) {
                AccountEditError.Library(LibraryError.Unknown(details = e.toString()))
            }
            _uiState.update {
                if (error == null) {
                    it.copy(isSaving = false, isSaved = true, password = "")
                } else {
                    it.copy(isSaving = false, error = error)
                }
            }
        }
    }

    /**
     * Activates or deactivates the stored account at once. Activating updates it first, as iOS
     * signs in to activate an account; if that fails it stays inactive and
     * [AccountEditUiState.error] says why.
     */
    fun onActiveChange(isActive: Boolean) {
        val state = _uiState.value
        if (state.isLoading || state.isChangingActivation || state.isActive == isActive) return

        _uiState.update { it.copy(isChangingActivation = true, error = null) }
        viewModelScope.launch {
            val error = try {
                if (isActive) {
                    accountRepository.activate(accountId)
                } else {
                    accountRepository.deactivate(accountId)
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: LibraryException) {
                AccountEditError.Activation(e.error)
            } catch (e: Exception) {
                AccountEditError.Activation(LibraryError.Unknown(details = e.toString()))
            }
            _uiState.update { it.copy(isChangingActivation = false, error = error) }
        }
    }

    /** Asks whether to delete the account. */
    fun onDeleteRequested() {
        _uiState.update { it.copy(isConfirmingDelete = true) }
    }

    fun onDeleteCancelled() {
        _uiState.update { it.copy(isConfirmingDelete = false) }
    }

    /**
     * Removes the account, its loans, its charges and its password from the device; once it is
     * gone, [AccountEditUiState.deletedAccountName] is set. The screen stays until then, so leaving
     * it doesn't cancel the deletion.
     */
    fun onDeleteConfirmed() {
        val state = _uiState.value
        if (state.isDeleting) return

        val name = state.displayName.trim()
        _uiState.update { it.copy(isConfirmingDelete = false, isDeleting = true, error = null) }
        viewModelScope.launch {
            try {
                accountRepository.deleteAccount(accountId)
                _uiState.update { it.copy(isDeleting = false, deletedAccountName = name) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The account is still there, so the screen stays and says it didn't work.
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        error = AccountEditError.Library(LibraryError.Unknown(e.toString())),
                    )
                }
            }
        }
    }

    companion object {

        /** Creates the view model of the account with the given ID (ADR 0004). */
        fun factory(accountId: Long, dependencies: AccountsDependencies): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    AccountEditViewModel(
                        accountId = accountId,
                        accountRepository = dependencies.accountRepository,
                        paperGateway = dependencies.paperGateway,
                    )
                }
            }
    }
}
