package dev.neoneon.btlb.feature.accounts.signin

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * [SignInViewModel] with the fake gateway and an in-memory database (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class SignInViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var credentialStore: FakeCredentialStore
    private lateinit var repository: AccountRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        repository = testAccountRepository(database.accountDao(), gateway, credentialStore)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun viewModel() = SignInViewModel(repository, gateway)

    /** A form that is ready to sign in to Berlin with the test credentials */
    private fun SignInViewModel.fillIn(
        username: String = TestData.credentials.username,
        password: String = TestData.credentials.password,
    ) {
        onLibrarySelected(TestData.berlin)
        onUsernameChange(username)
        onPasswordChange(password)
    }

    private suspend fun SignInViewModel.signInAndWait(): SignInUiState {
        signIn()
        return uiState.first { !it.isSigningIn }
    }

    // Libraries

    @Test
    fun offersOnlyTheLibrariesPeopleCanSignInToByName() = runTest {
        val viewModel = viewModel()

        val state = viewModel.uiState.first { !it.isLoadingLibraries }

        assertEquals(listOf(TestData.berlin, TestData.hamburg), state.libraries)
        assertFalse(state.librariesFailed)
    }

    @Test
    fun aLibraryListThatCantBeReadCanBeLoadedAgain() = runTest {
        gateway.librariesError = IllegalStateException("no list")
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.first { !it.isLoadingLibraries }.librariesFailed)

        gateway.librariesError = null
        viewModel.loadLibraries()

        val state = viewModel.uiState.first { !it.isLoadingLibraries }
        assertFalse(state.librariesFailed)
        assertEquals(2, state.libraries.size)
    }

    // The form

    @Test
    fun signingInNeedsALibraryAUsernameAndAPassword() = runTest {
        val viewModel = viewModel()
        assertFalse(viewModel.uiState.value.canSignIn)

        viewModel.onLibrarySelected(TestData.berlin)
        assertFalse(viewModel.uiState.value.canSignIn)
        viewModel.onUsernameChange("  ")
        viewModel.onPasswordChange("secret")
        assertFalse(viewModel.uiState.value.canSignIn)
        viewModel.onUsernameChange("A123456789")
        assertTrue(viewModel.uiState.value.canSignIn)

        // An incomplete form doesn't reach the library.
        viewModel.onPasswordChange("")
        viewModel.signIn()
        assertTrue(gateway.signInCalls.isEmpty())
    }

    @Test
    fun thePasswordCanBeShownAndHiddenAgain() = runTest {
        val viewModel = viewModel()

        viewModel.onPasswordVisibilityToggle()
        assertTrue(viewModel.uiState.value.isPasswordVisible)
        viewModel.onPasswordVisibilityToggle()
        assertFalse(viewModel.uiState.value.isPasswordVisible)
    }

    @Test
    fun thePasswordIsNotInTheStatesText() {
        val state = SignInUiState(password = "secret")

        assertFalse(state.toString().contains("secret"))
    }

    // Signing in

    @Test
    fun signingInStoresTheAccountAndClearsTheCredentialsFromTheForm() = runTest {
        gateway.addAccount(TestData.berlin.identifier, TestData.credentials, TestData.account())
        val viewModel = viewModel()
        viewModel.fillIn(username = " ${TestData.credentials.username} ")

        val state = viewModel.signInAndWait()

        assertNull(state.error)
        assertEquals("", state.username)
        assertEquals("", state.password)
        assertEquals(TestData.berlin, state.selectedLibrary)
        val stored = repository.observeAccounts().first().single()
        assertEquals(TestData.credentials.username, stored.username)
        assertEquals(TestData.account().name, stored.account.name)
        assertEquals(listOf(TestData.credentials.password), credentialStore.passwords.values.toList())
        // The form is left with the new account, which has an avatar and its name
        assertEquals(stored.id, state.addedAccountId)
        assertEquals(TestData.suggestedName(stored.avatar), stored.displayName)
        assertTrue(stored.isActive)
    }

    @Test
    fun theDemoAccountSignsInWithoutReachingALibrary() = runTest {
        val viewModel = viewModel()
        viewModel.fillIn(username = "demo", password = "demo")

        val state = viewModel.signInAndWait()

        assertNull(state.error)
        assertEquals("Demo", repository.observeAccounts().first().single().account.name)
        assertTrue(gateway.signInCalls.isEmpty())
    }

    @Test
    fun aWrongPasswordSaysSoAndKeepsTheForm() = runTest {
        gateway.addAccount(TestData.berlin.identifier, TestData.credentials, TestData.account())
        val viewModel = viewModel()
        viewModel.fillIn(password = "wrong")

        val state = viewModel.signInAndWait()

        assertEquals(LibraryError.IncorrectCredentials, state.error)
        assertEquals("wrong", state.password)
        assertNull(state.addedAccountId)
        assertTrue(repository.observeAccounts().first().isEmpty())
    }

    @Test
    fun aLibraryThatIsDownSaysSo() = runTest {
        gateway.error = LibraryError.LibraryUnavailable
        val viewModel = viewModel()
        viewModel.fillIn()

        assertEquals(LibraryError.LibraryUnavailable, viewModel.signInAndWait().error)
        assertTrue(repository.observeAccounts().first().isEmpty())
    }

    @Test
    fun noNetworkSaysSo() = runTest {
        gateway.error = LibraryError.Network(details = "offline")
        val viewModel = viewModel()
        viewModel.fillIn()

        assertEquals(LibraryError.Network(details = "offline"), viewModel.signInAndWait().error)
    }

    @Test
    fun otherFailuresAreUnknownErrors() = runTest {
        gateway.addAccount(TestData.berlin.identifier, TestData.credentials, TestData.account())
        credentialStore.saveError = IOException("disk full")
        val viewModel = viewModel()
        viewModel.fillIn()

        assertTrue(viewModel.signInAndWait().error is LibraryError.Unknown)
        assertTrue(repository.observeAccounts().first().isEmpty())
    }

    @Test
    fun changingTheFormClearsTheError() = runTest {
        val viewModel = viewModel()
        viewModel.fillIn(password = "wrong")
        viewModel.signInAndWait()

        viewModel.onPasswordChange("secret")

        assertNull(viewModel.uiState.value.error)
    }
}
