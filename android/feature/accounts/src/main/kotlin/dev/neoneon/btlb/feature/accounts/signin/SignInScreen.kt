package dev.neoneon.btlb.feature.accounts.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.ui.ProgressButton
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.feature.accounts.signInText
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The sign-in form with its view model, which adds an account: opened with "Add account" from the
 * list of accounts, also on first launch and after a reinstall or on a new phone, as nothing is
 * backed up (ADR 0010).
 *
 * @param onBack leaves the form without adding an account
 * @param onAccountAdded called once the account is stored, to leave the form
 */
@Composable
fun SignInRoute(
    dependencies: AccountsDependencies,
    onBack: () -> Unit,
    onAccountAdded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SignInViewModel = viewModel(factory = SignInViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val addedAccountId = state.addedAccountId
    LaunchedEffect(addedAccountId) {
        if (addedAccountId != null) onAccountAdded()
    }

    SignInScreen(
        state = state,
        onLibrarySelected = viewModel::onLibrarySelected,
        onUsernameChange = viewModel::onUsernameChange,
        onPasswordChange = viewModel::onPasswordChange,
        onPasswordVisibilityToggle = viewModel::onPasswordVisibilityToggle,
        onSignIn = viewModel::signIn,
        onRetryLibraries = viewModel::loadLibraries,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * The sign-in form: a library, the library card number and the password, and the sign-in button
 * with its progress. Errors are shown below the button and read by TalkBack when they appear.
 */
@Composable
fun SignInScreen(
    state: SignInUiState,
    onLibrarySelected: (Library) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordVisibilityToggle: () -> Unit,
    onSignIn: () -> Unit,
    onRetryLibraries: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isPickingLibrary by rememberSaveable { mutableStateOf(false) }
    val isEditable = !state.isSigningIn

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sign_in_title)) },
                navigationIcon = { BackButton(onBack) },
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
            LibraryField(
                library = state.selectedLibrary,
                enabled = isEditable && state.libraries.isNotEmpty(),
                onClick = { isPickingLibrary = true },
            )

            if (state.librariesFailed) {
                ErrorCard(
                    title = stringResource(R.string.error_unknown_title),
                    message = stringResource(R.string.error_libraries_unavailable),
                )
                TextButton(onClick = onRetryLibraries) {
                    Text(stringResource(R.string.try_again))
                }
            }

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
                onDone = onSignIn,
            )

            ProgressButton(
                text = stringResource(R.string.sign_in_button),
                onClick = onSignIn,
                inProgress = state.isSigningIn,
                enabled = state.canSignIn,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!state.canSignIn && !state.isSigningIn) {
                // Says what's missing while the button can't be pressed, as the iOS hint does.
                Text(
                    text = stringResource(R.string.sign_in_incomplete_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.error?.let { error ->
                val text = error.signInText()
                ErrorCard(title = stringResource(text.title), message = stringResource(text.message))
            }
        }
    }

    if (isPickingLibrary) {
        LibraryPickerDialog(
            libraries = state.libraries,
            selected = state.selectedLibrary,
            onSelect = { library ->
                isPickingLibrary = false
                onLibrarySelected(library)
            },
            onDismiss = { isPickingLibrary = false },
        )
    }
}

/** The chosen library, or a prompt to choose one; opens the list of libraries. */
@Composable
internal fun LibraryField(library: Library?, enabled: Boolean, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { role = Role.DropdownList },
    ) {
        ListItem(
            overlineContent = { Text(stringResource(R.string.sign_in_library)) },
            headlineContent = {
                Text(library?.name ?: stringResource(R.string.sign_in_select_library))
            },
            supportingContent = if (library != null && library.subtitle.isNotBlank()) {
                { Text(library.subtitle) }
            } else {
                null
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        )
    }
}

/**
 * A password with a button that shows or hides it.
 *
 * @param supportingText what to say below the field, if anything
 */
@Composable
internal fun PasswordField(
    password: String,
    isVisible: Boolean,
    enabled: Boolean,
    onPasswordChange: (String) -> Unit,
    onVisibilityToggle: () -> Unit,
    onDone: () -> Unit,
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.Password },
        enabled = enabled,
        label = { Text(stringResource(R.string.sign_in_password)) },
        singleLine = true,
        visualTransformation = if (isVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        supportingText = supportingText?.let { text -> { Text(text) } },
        trailingIcon = {
            IconButton(onClick = onVisibilityToggle, enabled = enabled) {
                Icon(
                    painter = painterResource(
                        if (isVisible) UiR.drawable.ic_visibility_off else UiR.drawable.ic_visibility,
                    ),
                    contentDescription = stringResource(
                        if (isVisible) R.string.sign_in_hide_password else R.string.sign_in_show_password,
                    ),
                )
            }
        },
    )
}

/** The back button of a top app bar */
@Composable
internal fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(
            painter = painterResource(UiR.drawable.ic_arrow_back),
            contentDescription = stringResource(UiR.string.back),
        )
    }
}

/** An error with its title as a heading; TalkBack reads it when it appears. */
@Composable
internal fun ErrorCard(title: String, message: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SignInScreenPreview() {
    val library = Library(
        identifier = "BERLIN",
        name = "Berlin",
        subtitle = "Staatsbibliothek Preußischer Kulturbesitz",
        enabledForLogin = true,
        enabledForSearch = true,
    )
    BtlbTheme(dynamicColor = false) {
        SignInScreen(
            state = SignInUiState(
                libraries = listOf(library),
                isLoadingLibraries = false,
                selectedLibrary = library,
                username = "A123456789",
                password = "secret",
                error = LibraryError.IncorrectCredentials,
            ),
            onLibrarySelected = {},
            onUsernameChange = {},
            onPasswordChange = {},
            onPasswordVisibilityToggle = {},
            onSignIn = {},
            onRetryLibraries = {},
            onBack = {},
        )
    }
}

