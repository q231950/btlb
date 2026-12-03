package dev.neoneon.btlb.feature.accounts.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.ui.AvatarImage
import dev.neoneon.btlb.core.ui.ProgressButton
import dev.neoneon.btlb.core.ui.nameRes
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.feature.accounts.refreshText
import dev.neoneon.btlb.feature.accounts.signInText
import dev.neoneon.btlb.feature.accounts.signin.BackButton
import dev.neoneon.btlb.feature.accounts.signin.ErrorCard
import dev.neoneon.btlb.feature.accounts.signin.LibraryField
import dev.neoneon.btlb.feature.accounts.signin.LibraryPickerDialog
import dev.neoneon.btlb.feature.accounts.signin.PasswordField
import dev.neoneon.btlb.core.ui.R as UiR

/** The size of the avatar at the top of the settings, iOS's standard avatar */
private val AVATAR_SIZE = 120.dp

/**
 * The settings of an account with their view model.
 *
 * @param onBack leaves the settings, also once they were saved or the account is gone
 * @param onDeleted leaves the settings once the account was deleted, with its name
 */
@Composable
fun AccountEditRoute(
    accountId: Long,
    dependencies: AccountsDependencies,
    onBack: () -> Unit,
    onDeleted: (accountName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Each back stack entry has its own view models (ADR 0004)
    val viewModel: AccountEditViewModel =
        viewModel(factory = AccountEditViewModel.factory(accountId, dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isSaved, state.isGone) {
        if (state.isSaved || state.isGone) onBack()
    }
    val deletedAccountName = state.deletedAccountName
    LaunchedEffect(deletedAccountName) {
        if (deletedAccountName != null) onDeleted(deletedAccountName)
    }

    AccountEditScreen(
        state = state,
        onDisplayNameChange = viewModel::onDisplayNameChange,
        onAvatarSelected = viewModel::onAvatarSelected,
        onLibrarySelected = viewModel::onLibrarySelected,
        onUsernameChange = viewModel::onUsernameChange,
        onPasswordChange = viewModel::onPasswordChange,
        onPasswordVisibilityToggle = viewModel::onPasswordVisibilityToggle,
        onActiveChange = viewModel::onActiveChange,
        onSave = viewModel::save,
        onDeleteRequested = viewModel::onDeleteRequested,
        onDeleteCancelled = viewModel::onDeleteCancelled,
        onDeleteConfirmed = viewModel::onDeleteConfirmed,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * The settings of an account, the counterpart of `AccountEditView` on iOS: its avatar, which
 * opens the avatar picker, its name, library, card number and password, saved together; whether it
 * is active, which changes at once; and "Delete Account" in the top bar, after a confirmation.
 * Errors are shown below the form and read by TalkBack when they appear.
 */
@Composable
fun AccountEditScreen(
    state: AccountEditUiState,
    onDisplayNameChange: (String) -> Unit,
    onAvatarSelected: (Avatar) -> Unit,
    onLibrarySelected: (Library) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordVisibilityToggle: () -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onSave: () -> Unit,
    onDeleteRequested: () -> Unit,
    onDeleteCancelled: () -> Unit,
    onDeleteConfirmed: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isPickingAvatar by rememberSaveable { mutableStateOf(false) }
    var isPickingLibrary by rememberSaveable { mutableStateOf(false) }
    val isEditable = !state.isLoading && !state.isSaving && !state.isDeleting

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.edit_title)) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = onDeleteRequested, enabled = isEditable) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_delete),
                            contentDescription = stringResource(R.string.delete_account),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AvatarButton(
                avatar = state.avatar,
                enabled = isEditable,
                onClick = { isPickingAvatar = true },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            OutlinedTextField(
                value = state.displayName,
                onValueChange = onDisplayNameChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = isEditable,
                label = { Text(stringResource(R.string.edit_display_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )

            LibraryField(
                library = state.library,
                enabled = isEditable && state.libraries.isNotEmpty(),
                onClick = { isPickingLibrary = true },
            )

            OutlinedTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentType = ContentType.Username },
                enabled = isEditable,
                label = { Text(stringResource(R.string.sign_in_username)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                ),
            )

            PasswordField(
                password = state.password,
                isVisible = state.isPasswordVisible,
                enabled = isEditable,
                onPasswordChange = onPasswordChange,
                onVisibilityToggle = onPasswordVisibilityToggle,
                onDone = onSave,
                supportingText = stringResource(R.string.edit_password_hint),
            )

            ActiveSwitch(
                isActive = state.isActive,
                isChanging = state.isChangingActivation,
                enabled = isEditable,
                onActiveChange = onActiveChange,
            )

            ProgressButton(
                text = stringResource(R.string.edit_save),
                onClick = onSave,
                inProgress = state.isSaving,
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth(),
            )

            state.error?.let { error ->
                val (title, message) = error.text()
                ErrorCard(title = title, message = message)
            }
        }
    }

    if (isPickingAvatar) {
        AvatarPickerDialog(
            selected = state.avatar,
            onSelect = { avatar ->
                isPickingAvatar = false
                onAvatarSelected(avatar)
            },
            onDismiss = { isPickingAvatar = false },
        )
    }

    if (isPickingLibrary) {
        LibraryPickerDialog(
            libraries = state.libraries,
            selected = state.library,
            onSelect = { library ->
                isPickingLibrary = false
                onLibrarySelected(library)
            },
            onDismiss = { isPickingLibrary = false },
        )
    }

    if (state.isConfirmingDelete) {
        AlertDialog(
            onDismissRequest = onDeleteCancelled,
            title = { Text(stringResource(R.string.delete_account)) },
            text = {
                Text(stringResource(R.string.delete_account_message, state.displayName.trim()))
            },
            confirmButton = {
                TextButton(onClick = onDeleteConfirmed) {
                    Text(stringResource(R.string.delete_account_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onDeleteCancelled) {
                    Text(stringResource(UiR.string.cancel))
                }
            },
        )
    }
}

/**
 * The avatar as one button that opens the avatar picker; TalkBack says "Change avatar" and the
 * avatar's name.
 */
@Composable
private fun AvatarButton(
    avatar: Avatar,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.edit_change_avatar)
    val name = stringResource(avatar.nameRes)
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = name
            },
    ) {
        AvatarImage(avatar = avatar, size = AVATAR_SIZE)
    }
}

/** Whether the account is active, as one switch with its label; a spinner while it changes */
@Composable
private fun ActiveSwitch(
    isActive: Boolean,
    isChanging: Boolean,
    enabled: Boolean,
    onActiveChange: (Boolean) -> Unit,
) {
    val activating = stringResource(R.string.edit_activating)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = isActive,
                enabled = enabled && !isChanging,
                role = Role.Switch,
                onValueChange = onActiveChange,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.edit_active),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(16.dp))
        if (isChanging) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(24.dp)
                    .semantics { contentDescription = activating },
            )
        } else {
            // The row is the switch for TalkBack; this only shows it.
            Switch(checked = isActive, onCheckedChange = null, enabled = enabled)
        }
    }
}

/** The title and message of an error, the details are for logs */
@Composable
private fun AccountEditError.text(): Pair<String, String> = when (this) {
    AccountEditError.AccountExists -> stringResource(R.string.error_sign_in_failed_title) to
        stringResource(R.string.error_account_exists)
    is AccountEditError.Library -> {
        val text = error.signInText()
        stringResource(text.title) to stringResource(text.message)
    }
    is AccountEditError.Activation -> {
        val text = error.refreshText()
        stringResource(R.string.account_activation_failed) to stringResource(text.message)
    }
}

@Preview(showBackground = true)
@Composable
private fun AccountEditScreenPreview() {
    val berlin = Library(
        identifier = "BERLIN",
        name = "Berlin",
        subtitle = "Staatsbibliothek Preußischer Kulturbesitz",
        enabledForLogin = true,
        enabledForSearch = true,
    )
    BtlbTheme(dynamicColor = false) {
        AccountEditScreen(
            state = AccountEditUiState(
                isLoading = false,
                displayName = "Reading Fox",
                avatar = Avatar.FOX,
                libraries = listOf(berlin),
                libraryIdentifier = berlin.identifier,
                username = "A123456789",
                error = AccountEditError.Library(LibraryError.IncorrectCredentials),
            ),
            onDisplayNameChange = {},
            onAvatarSelected = {},
            onLibrarySelected = {},
            onUsernameChange = {},
            onPasswordChange = {},
            onPasswordVisibilityToggle = {},
            onActiveChange = {},
            onSave = {},
            onDeleteRequested = {},
            onDeleteCancelled = {},
            onDeleteConfirmed = {},
            onBack = {},
        )
    }
}
