package dev.neoneon.btlb.feature.accounts.edit

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import dev.neoneon.btlb.core.testing.withoutIds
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

/**
 * [AccountEditViewModel] with the fake gateway and an in-memory database (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class AccountEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val berlin = TestData.berlin.identifier
    private val credentials = TestData.credentials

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

    private suspend fun addAccount(): Long {
        gateway.addAccount(berlin, credentials, TestData.account())
        return repository.addAccount(berlin, credentials)
    }

    /** The view model of the account, once its form is filled in and the libraries are read */
    private suspend fun viewModel(id: Long): AccountEditViewModel {
        val viewModel = AccountEditViewModel(id, repository, gateway)
        viewModel.uiState.first { !it.isLoading && it.libraries.isNotEmpty() }
        return viewModel
    }

    private suspend fun AccountEditViewModel.stateWhere(
        predicate: (AccountEditUiState) -> Boolean,
    ): AccountEditUiState = uiState.first(predicate)

    // The form

    @Test
    fun theFormShowsTheStoredAccountWithoutItsPassword() = runTest {
        val id = addAccount()
        val stored = repository.observeAccount(id).first()!!

        val state = viewModel(id).uiState.value

        assertEquals(stored.displayName, state.displayName)
        assertEquals(stored.avatar, state.avatar)
        assertEquals(TestData.berlin, state.library)
        assertEquals(credentials.username, state.username)
        assertEquals("", state.password)
        assertTrue(state.isActive)
        assertTrue(state.canSave)
        // Only the libraries people can sign in to, by name
        assertEquals(listOf(TestData.berlin, TestData.hamburg), state.libraries)
    }

    @Test
    fun anAccountThatIsGoneLeavesTheScreen() = runTest {
        val viewModel = AccountEditViewModel(accountId = 42, repository, gateway)

        assertTrue(viewModel.stateWhere { it.isGone }.isGone)
    }

    @Test
    fun aFormWithoutNameOrUsernameCantBeSaved() = runTest {
        val viewModel = viewModel(addAccount())

        viewModel.onDisplayNameChange(" ")
        assertFalse(viewModel.uiState.value.canSave)
        viewModel.onDisplayNameChange("Stabi")
        viewModel.onUsernameChange("")
        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun thePasswordIsNotInTheStatesText() {
        assertFalse(AccountEditUiState(password = "secret").toString().contains("secret"))
    }

    // Saving

    @Test
    fun aNewNameAndAvatarAreSavedWithoutSigningIn() = runTest {
        val id = addAccount()
        val viewModel = viewModel(id)
        val signIns = gateway.signInCalls.size

        viewModel.onDisplayNameChange(" Stabi ")
        viewModel.onAvatarSelected(Avatar.TURTLE)
        viewModel.save()

        assertTrue(viewModel.stateWhere { it.isSaved }.isSaved)
        val stored = repository.observeAccount(id).first()!!
        assertEquals("Stabi", stored.displayName)
        assertEquals(Avatar.TURTLE, stored.avatar)
        assertEquals(signIns, gateway.signInCalls.size)
    }

    @Test
    fun anotherLibraryIsSignedInToBeforeItIsSaved() = runTest {
        val id = addAccount()
        val hamburgLoans = listOf(TestData.loan(title = "Faust", barcode = "H1"))
        gateway.addAccount(
            TestData.hamburg.identifier,
            credentials,
            TestData.account(loans = hamburgLoans),
        )
        val viewModel = viewModel(id)

        viewModel.onLibrarySelected(TestData.hamburg)
        viewModel.save()

        viewModel.stateWhere { it.isSaved }
        assertEquals(TestData.hamburg.identifier to credentials, gateway.signInCalls.last())
        val stored = repository.observeAccount(id).first()!!
        assertEquals(TestData.hamburg.identifier, stored.libraryIdentifier)
        assertEquals(hamburgLoans, stored.account.loans.withoutIds())
    }

    @Test
    fun aNewPasswordIsSignedInWithAndStored() = runTest {
        val id = addAccount()
        gateway.addAccount(berlin, credentials.copy(password = "new"), TestData.account())
        val viewModel = viewModel(id)

        viewModel.onPasswordChange("new")
        viewModel.save()

        val state = viewModel.stateWhere { it.isSaved }
        assertEquals("", state.password)
        assertEquals(mapOf(id to "new"), credentialStore.passwords)
    }

    @Test
    fun aPasswordTheLibraryRefusesSaysSoAndChangesNothing() = runTest {
        val id = addAccount()
        val before = repository.observeAccount(id).first()
        val viewModel = viewModel(id)

        viewModel.onDisplayNameChange("Stabi")
        viewModel.onPasswordChange("wrong")
        viewModel.save()

        val state = viewModel.stateWhere { !it.isSaving && it.error != null }
        assertEquals(AccountEditError.Library(LibraryError.IncorrectCredentials), state.error)
        assertFalse(state.isSaved)
        assertEquals("wrong", state.password)
        assertEquals(before, repository.observeAccount(id).first())
        assertEquals(mapOf(id to credentials.password), credentialStore.passwords)
    }

    @Test
    fun anotherStoredAccountsUsernameIsRefused() = runTest {
        val id = addAccount()
        gateway.addAccount(TestData.hamburg.identifier, credentials, TestData.account())
        repository.addAccount(TestData.hamburg.identifier, credentials)
        val viewModel = viewModel(id)

        viewModel.onLibrarySelected(TestData.hamburg)
        viewModel.save()

        val state = viewModel.stateWhere { it.error != null }
        assertEquals(AccountEditError.AccountExists, state.error)
    }

    // Activating and deactivating

    @Test
    fun theAccountCanBeDeactivatedAndActivatedAgain() = runTest {
        val id = addAccount()
        val viewModel = viewModel(id)

        viewModel.onActiveChange(false)
        viewModel.stateWhere { !it.isActive && !it.isChangingActivation }
        assertFalse(repository.observeAccount(id).first()!!.isActive)

        viewModel.onActiveChange(true)
        viewModel.stateWhere { it.isActive && !it.isChangingActivation }
        assertTrue(repository.observeAccount(id).first()!!.isActive)
    }

    @Test
    fun anActivationThatFailsSaysSo() = runTest {
        val id = addAccount()
        repository.deactivate(id)
        val viewModel = viewModel(id)
        gateway.error = LibraryError.LibraryUnavailable

        viewModel.onActiveChange(true)

        val state = viewModel.stateWhere { !it.isChangingActivation && it.error != null }
        assertEquals(AccountEditError.Activation(LibraryError.LibraryUnavailable), state.error)
        assertFalse(state.isActive)
    }

    // Deleting

    @Test
    fun deletingAsksFirstAndCanBeCancelled() = runTest {
        val id = addAccount()
        val viewModel = viewModel(id)

        viewModel.onDeleteRequested()
        assertTrue(viewModel.uiState.value.isConfirmingDelete)
        viewModel.onDeleteCancelled()

        assertFalse(viewModel.uiState.value.isConfirmingDelete)
        assertEquals(id, repository.observeAccount(id).first()?.id)
    }

    @Test
    fun deletingRemovesTheAccountAndItsPasswordAndSaysWhichOne() = runTest {
        val id = addAccount()
        val name = repository.observeAccount(id).first()!!.displayName
        val viewModel = viewModel(id)

        viewModel.onDeleteRequested()
        viewModel.onDeleteConfirmed()

        val state = viewModel.stateWhere { it.deletedAccountName != null }
        assertEquals(name, state.deletedAccountName)
        assertFalse(state.isGone)
        assertNull(repository.observeAccount(id).first())
        assertTrue(credentialStore.passwords.isEmpty())
    }
}
