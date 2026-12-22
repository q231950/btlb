package dev.neoneon.btlb.feature.accounts

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.core.testing.FakeAccountUpdateDates
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.FakeReminderSettings
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import dev.neoneon.btlb.core.ui.formatDueDate
import dev.neoneon.btlb.core.ui.nameRes
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.account.ACCOUNT_LIST_TEST_TAG
import dev.neoneon.btlb.feature.accounts.edit.AccountEditRoute
import dev.neoneon.btlb.feature.accounts.launch.LaunchRefresh
import dev.neoneon.btlb.feature.accounts.signin.SignInRoute
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The accounts screens as the app puts them together, with the fake gateway, an in-memory
 * database and Compose's accessibility checks (ADR 0013): the list of accounts, adding an account
 * through the sign-in form, an account's settings with deleting it, and the update at launch.
 */
@RunWith(AndroidJUnit4::class)
class AccountsScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 11, 3)
    private val clock = Clock.fixed(ZonedDateTime.of(today.atTime(12, 0), zone).toInstant(), zone)

    private val library = TestData.berlin
    private val hamburg = TestData.hamburg
    private val credentials = TestData.credentials

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var credentialStore: FakeCredentialStore
    private lateinit var updateDates: FakeAccountUpdateDates
    private lateinit var repository: AccountRepository
    private lateinit var dependencies: AccountsDependencies
    private val openedLoans = mutableListOf<Long>()
    private var renewItemsOpened = 0

    /** The screens of the test's little app, as the app's back stack has them */
    private sealed interface Screen {
        data object List : Screen
        data object AddAccount : Screen
        data class Edit(val accountId: Long) : Screen
    }

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }

        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        updateDates = FakeAccountUpdateDates()
        repository = testAccountRepository(
            database.accountDao(),
            gateway,
            credentialStore,
            clock,
            updateDates,
        )
        gateway.addAccount(library.identifier, credentials, TestData.account())
        gateway.addAccount(hamburg.identifier, credentials, TestData.account(name = "Max"))
        dependencies = object : AccountsDependencies {
            override val accountRepository: AccountRepository = repository
            override val bookmarkRepository: BookmarkRepository = BookmarkRepository(database.bookmarkDao(), clock)
            override val paperGateway: PaperGateway = gateway
            override val clock: Clock = this@AccountsScreensTest.clock
            override val reminderSettings: ReminderSettingsStore = FakeReminderSettings()
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** Shows the app's accounts screens, with the update at launch before them. */
    private fun showApp() {
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                LaunchRefresh(dependencies) { AccountsApp() }
            }
        }
    }

    /**
     * The list, the sign-in form and the settings, each with its own view models, as entries of
     * the app's back stack have
     */
    @Composable
    private fun AccountsApp() {
        var screen by remember { mutableStateOf<Screen>(Screen.List) }
        var deletedAccountName by remember { mutableStateOf<String?>(null) }

        key(screen) {
            val owner = remember {
                object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
            }
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                when (val current = screen) {
                    Screen.List -> AccountsRoot(
                        dependencies = dependencies,
                        onAddAccount = { screen = Screen.AddAccount },
                        onEditAccount = { screen = Screen.Edit(it) },
                        onLoanClick = { openedLoans += it },
                        onRenewItems = { renewItemsOpened++ },
                        deletedAccountName = deletedAccountName,
                        onDeletedAccountShown = { deletedAccountName = null },
                    )
                    Screen.AddAccount -> SignInRoute(
                        dependencies = dependencies,
                        onBack = { screen = Screen.List },
                        onAccountAdded = { screen = Screen.List },
                    )
                    is Screen.Edit -> AccountEditRoute(
                        accountId = current.accountId,
                        dependencies = dependencies,
                        onBack = { screen = Screen.List },
                        onDeleted = { name ->
                            deletedAccountName = name
                            screen = Screen.List
                        },
                    )
                }
            }
        }
    }

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    // Adding accounts

    @Test
    fun withoutAccountsTheListOffersToAddOne() {
        showApp()

        waitUntilShown(hasText(string(R.string.no_accounts_hint)))
        composeTestRule.onNode(hasText(string(R.string.add_account)) and hasClickAction())
            .assertIsDisplayed()
    }

    @Test
    fun addingAnAccountShowsItUnderItsHeaderWithItsLoans() {
        showApp()

        addAccount(library.name, credentials)

        composeTestRule.waitUntil(timeoutMillis = 5_000) { storedAccounts().isNotEmpty() }
        val account = storedAccounts().single()
        waitUntilShown(hasText(account.displayName))
        composeTestRule.onNodeWithText(library.name).assertIsDisplayed()
        composeTestRule
            .onNodeWithText(context.resources.getQuantityString(R.plurals.loans_count, 2, 2))
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Effi Briest", substring = true)
            .assertIsDisplayed()
        assertEquals(TestData.suggestedName(account.avatar), account.displayName)
    }

    @Test
    fun aSecondAccountIsListedBelowTheFirst() {
        showApp()
        addAccount(library.name, credentials)
        waitUntilShown(hasContentDescription("Effi Briest", substring = true))

        composeTestRule.onNodeWithContentDescription(string(R.string.add_account)).performClick()
        addAccount(hamburg.name, credentials)

        waitUntilShown(hasText(hamburg.name))
        assertEquals(2, storedAccounts().size)
    }

    @Test
    fun aWrongPasswordSaysSo() {
        showApp()

        addAccount(library.name, credentials.copy(password = "wrong"))

        waitUntilShown(hasText(string(R.string.error_sign_in_failed_title)))
        composeTestRule
            .onNodeWithText(string(R.string.error_incorrect_credentials))
            .assertIsDisplayed()
        assertTrue(storedAccounts().isEmpty())
    }

    @Test
    fun noNetworkSaysSo() {
        gateway.error = LibraryError.Network(details = "offline")
        showApp()

        addAccount(library.name, credentials)

        waitUntilShown(hasText(string(R.string.error_no_network_title)))
        assertTrue(storedAccounts().isEmpty())
    }

    // The list

    @Test
    fun tappingALoanOpensIt() {
        storeAccount(library.identifier)
        showApp()
        waitUntilShown(hasContentDescription("Effi Briest", substring = true))

        composeTestRule
            .onNodeWithContentDescription("Effi Briest", substring = true)
            .performClick()

        val effi = storedAccounts().single().account.loans.single { it.title == "Effi Briest" }
        assertEquals(listOf(effi.id), openedLoans)
    }

    @Test
    fun theListHintsAtTheLauncherShortcutsAndOffersToRenewItems() {
        storeAccount(library.identifier)
        showApp()
        waitUntilShown(hasText(string(R.string.shortcuts_hint_title)))
        composeTestRule.onNodeWithText(string(R.string.shortcuts_hint_message)).assertIsDisplayed()

        composeTestRule.onNode(hasText(string(R.string.shortcuts_hint_renew)) and hasClickAction()).performClick()

        assertEquals(1, renewItemsOpened)
    }

    @Test
    fun theShortcutsHintCanBeDismissed() {
        storeAccount(library.identifier)
        showApp()
        waitUntilShown(hasText(string(R.string.shortcuts_hint_title)))

        composeTestRule.onNode(hasText(string(R.string.shortcuts_hint_dismiss)) and hasClickAction()).performClick()

        composeTestRule.onAllNodesWithText(string(R.string.shortcuts_hint_title)).assertCountEquals(0)
        // The accounts are still there
        composeTestRule.onNodeWithContentDescription("Effi Briest", substring = true).assertIsDisplayed()
    }

    @Test
    fun withoutAccountsThereIsNoShortcutsHint() {
        showApp()

        waitUntilShown(hasText(string(R.string.no_accounts_hint)))
        composeTestRule.onAllNodesWithText(string(R.string.shortcuts_hint_title)).assertCountEquals(0)
    }

    @Test
    fun pullingTheListDownUpdatesEveryAccountAndSaysHowItWent() {
        storeAccount(library.identifier)
        storeAccount(hamburg.identifier)
        showApp()
        waitUntilShown(hasText(hamburg.name))
        val newLoans = listOf(TestData.loan(title = "Der Schimmelreiter", barcode = "M7"))
        gateway.addAccount(library.identifier, credentials, TestData.account(loans = newLoans))
        gateway.addAccount(
            hamburg.identifier,
            credentials,
            TestData.account(loans = listOf(TestData.loan(title = "Faust", dueDate = today))),
        )

        composeTestRule.onNodeWithTag(ACCOUNT_LIST_TEST_TAG).performTouchInput { swipeDown() }

        waitUntilShown(hasContentDescription("Der Schimmelreiter", substring = true))
        waitUntilShown(hasContentDescription("Faust", substring = true))
        // Faust is due today, Der Schimmelreiter on the test data's day, today too
        val loans = context.resources.getQuantityString(R.plurals.refresh_announcement_loans, 2, 2)
        val days = context.resources.getQuantityString(R.plurals.refresh_announcement_days, 3, 3)
        waitUntilShown(hasText(string(R.string.refresh_announcement_due_soon, loans, days)))
    }

    @Test
    fun refreshInTheMenuListsTheAccountsThatFailed() {
        storeAccount(library.identifier)
        storeAccount(hamburg.identifier)
        showApp()
        waitUntilShown(hasText(hamburg.name))
        gateway.libraryErrors[hamburg.identifier] = LibraryError.LibraryUnavailable

        composeTestRule.onNodeWithContentDescription(string(UiR.string.more_options)).performClick()
        composeTestRule.onNodeWithText(string(R.string.refresh)).performClick()

        waitUntilShown(hasText(string(R.string.refresh_failures_title_one)))
        val hamburgAccount = storedAccounts().single { it.libraryIdentifier == hamburg.identifier }
        composeTestRule
            .onNode(hasText(hamburgAccount.title) and hasAnyAncestor(isDialog()))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.refresh_failures_dismiss)).performClick()
        waitUntilGone(hasText(string(R.string.refresh_failures_title_one)))
    }

    @Test
    fun anInactiveAccountCanBeActivatedFromTheList() {
        val id = storeAccount(library.identifier)
        runBlocking { repository.deactivate(id) }
        showApp()

        waitUntilShown(hasText(string(R.string.account_not_activated)))
        composeTestRule
            .onAllNodes(hasContentDescription("Effi Briest", substring = true))
            .assertCountEquals(0)
        composeTestRule.onNodeWithText(string(R.string.account_activate)).performClick()

        waitUntilShown(hasContentDescription("Effi Briest", substring = true))
        assertTrue(storedAccounts().single().isActive)
    }

    @Test
    fun chargesAreShownBelowTheLoansWithWhatIsOwed() {
        val charges = listOf(
            TestData.charge(reason = "Säumnisgebühr", item = "Effi Briest", amount = Euros(150)),
            TestData.charge(reason = "Vormerkgebühr", item = "Der Process", amount = Euros(200)),
        )
        gateway.addAccount(
            library.identifier,
            credentials,
            TestData.account(balance = TestData.balance(charges)),
        )
        storeAccount(library.identifier)
        showApp()

        waitUntilShown(hasContentDescription("Der Process", substring = true))
        scrollTo(hasText(string(R.string.charges_sum)))
        composeTestRule
            .onNode(
                hasText("Säumnisgebühr") and hasText("Effi Briest") and
                    hasText(formatDueDate(LocalDate.of(2026, 10, 27), locale)) and
                    hasText(Euros(150).format(locale)),
            )
            .assertIsDisplayed()
        composeTestRule
            .onNode(hasText(string(R.string.charges_sum)) and hasText(Euros(350).format(locale)))
            .assertIsDisplayed()
    }

    @Test
    fun anAccountWithoutChargesShowsNoCharges() {
        storeAccount(library.identifier)
        showApp()
        waitUntilShown(hasContentDescription("Der Process", substring = true))

        composeTestRule.onAllNodesWithText(string(R.string.charges)).assertCountEquals(0)
        composeTestRule.onAllNodesWithText(string(R.string.charges_sum)).assertCountEquals(0)
    }

    @Test
    fun theDemoAccountShowsItsCharge() {
        showApp()

        addAccount(library.name, Credentials(DemoAccount.USERNAME, DemoAccount.PASSWORD))

        waitUntilShown(hasContentDescription("Der Process", substring = true))
        scrollTo(hasText(string(R.string.charges_sum)))
        composeTestRule
            .onNode(hasText("Säumnisgebühr") and hasText(Euros(150).format(locale)))
            .assertIsDisplayed()
        assertTrue(gateway.signInCalls.isEmpty())
    }

    // Editing

    @Test
    fun tappingTheHeaderOpensTheSettingsWhereTheNameAndAvatarAreChanged() {
        val id = storeAccount(library.identifier)
        showApp()
        val account = storedAccounts().single()
        waitUntilShown(hasText(account.displayName))

        composeTestRule.onNodeWithText(account.displayName).performClick()
        waitUntilShown(hasText(string(R.string.edit_title)))
        composeTestRule.onNodeWithText(account.displayName).performTextClearance()
        composeTestRule
            .onNodeWithText(string(R.string.edit_display_name))
            .performTextInput("Stabi")
        val newAvatar = Avatar.entries.first { it != account.avatar }
        composeTestRule
            .onNodeWithContentDescription(string(R.string.edit_change_avatar))
            .performClick()
        composeTestRule
            .onNode(hasContentDescription(string(newAvatar.nameRes)) and hasAnyAncestor(isDialog()))
            .performClick()
        composeTestRule
            .onNode(hasText(string(R.string.edit_save)) and hasClickAction())
            .performClick()

        // Back in the list
        waitUntilShown(hasText("Stabi"))
        val stored = runBlocking { repository.observeAccount(id).first() }
        assertEquals("Stabi", stored?.displayName)
        assertEquals(newAvatar, stored?.avatar)
        assertEquals(1, gateway.signInCalls.size)
    }

    @Test
    fun aDeactivatedAccountIsShownAsInactive() {
        storeAccount(library.identifier)
        showApp()
        val account = storedAccounts().single()
        waitUntilShown(hasText(account.displayName))

        composeTestRule.onNodeWithText(account.displayName).performClick()
        waitUntilShown(hasText(string(R.string.edit_active)))
        composeTestRule.onNodeWithText(string(R.string.edit_active)).performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) { !storedAccounts().single().isActive }
        composeTestRule.onNodeWithContentDescription(string(UiR.string.back)).performClick()

        waitUntilShown(hasText(string(R.string.account_not_activated)))
    }

    // Deleting

    @Test
    fun deletingAsksFirstAndCanBeCancelled() {
        storeAccount(library.identifier)
        showApp()
        val account = storedAccounts().single()
        waitUntilShown(hasText(account.displayName))
        composeTestRule.onNodeWithText(account.displayName).performClick()

        waitUntilShown(hasContentDescription(string(R.string.delete_account)))
        composeTestRule.onNodeWithContentDescription(string(R.string.delete_account)).performClick()
        composeTestRule
            .onNodeWithText(string(R.string.delete_account_message, account.displayName))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(string(UiR.string.cancel)).performClick()

        waitUntilGone(hasText(string(R.string.delete_account_message, account.displayName)))
        assertEquals(1, storedAccounts().size)
    }

    @Test
    fun deletingRemovesTheAccountAndItsPasswordAndSaysSo() {
        storeAccount(library.identifier)
        val hamburgId = storeAccount(hamburg.identifier)
        showApp()
        val account = storedAccounts().first { it.libraryIdentifier == library.identifier }
        waitUntilShown(hasText(account.displayName))
        composeTestRule.onNodeWithText(account.displayName).performClick()

        waitUntilShown(hasContentDescription(string(R.string.delete_account)))
        composeTestRule.onNodeWithContentDescription(string(R.string.delete_account)).performClick()
        composeTestRule
            .onNode(hasText(string(R.string.delete_account_confirm)) and hasAnyAncestor(isDialog()))
            .performClick()

        waitUntilShown(hasText(string(R.string.account_deleted, account.displayName)))
        assertEquals(listOf(hamburgId), storedAccounts().map { it.id })
        assertEquals(setOf(hamburgId), credentialStore.passwords.keys)
        assertNull(runBlocking { repository.observeAccount(account.id).first() })
    }

    // The update at launch

    @Test
    fun accountsNotUpdatedFor12HoursAreUpdatedAtLaunch() {
        storeAccount(library.identifier)
        runBlocking {
            updateDates.setLastUpdate(
                UpdateTrigger.MANUAL,
                clock.instant().minus(Duration.ofHours(13)),
            )
        }
        val gate = CompletableDeferred<Unit>()
        gateway.fetchGates[library.identifier] = gate

        showApp()

        waitUntilShown(hasText(string(R.string.refreshing_accounts)))
        gate.complete(Unit)
        waitUntilShown(hasContentDescription("Effi Briest", substring = true))
        assertEquals(1, gateway.fetchAccountCalls.size)
        assertNotNull(updateDates.automatic)
    }

    // Helpers

    /** The app's language, which amounts and days are formatted in */
    private val locale: Locale get() = context.resources.configuration.locales[0]

    /** Stores an account at the library with the test credentials, as adding it would. */
    private fun storeAccount(libraryIdentifier: String): Long = runBlocking {
        repository.addAccount(libraryIdentifier, credentials)
    }

    private fun storedAccounts() = runBlocking { repository.observeAccounts().first() }

    /** Scrolls the list until something is shown. */
    private fun scrollTo(matcher: SemanticsMatcher) {
        composeTestRule.onNodeWithTag(ACCOUNT_LIST_TEST_TAG).performScrollToNode(matcher)
    }

    /**
     * Opens the sign-in form from the empty list, if it shows, fills it in for the library and
     * presses "Sign In".
     */
    private fun addAccount(libraryName: String, credentials: Credentials) {
        val addButton = hasText(string(R.string.add_account)) and hasClickAction()
        val selectLibrary = hasText(string(R.string.sign_in_select_library))
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodes(addButton).fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodes(selectLibrary).fetchSemanticsNodes().isNotEmpty()
        }
        if (composeTestRule.onAllNodes(selectLibrary).fetchSemanticsNodes().isEmpty()) {
            composeTestRule.onNode(addButton).performClick()
        }
        waitUntilShown(selectLibrary)
        composeTestRule.onNode(selectLibrary).performClick()
        composeTestRule.onNode(hasText(libraryName) and hasAnyAncestor(isDialog())).performClick()
        composeTestRule
            .onNodeWithText(string(R.string.sign_in_username))
            .performTextInput(credentials.username)
        composeTestRule
            .onNodeWithText(string(R.string.sign_in_password))
            .performTextInput(credentials.password)
        composeTestRule
            .onNode(hasText(string(R.string.sign_in_button)) and hasClickAction())
            .performClick()
    }

    private fun waitUntilShown(matcher: SemanticsMatcher) =
        composeTestRule.waitUntilCount(matcher) { it > 0 }

    private fun waitUntilGone(matcher: SemanticsMatcher) =
        composeTestRule.waitUntilCount(matcher) { it == 0 }

    private fun ComposeContentTestRule.waitUntilCount(
        matcher: SemanticsMatcher,
        condition: (Int) -> Boolean,
    ) = waitUntil(timeoutMillis = 5_000) {
        condition(onAllNodes(matcher).fetchSemanticsNodes().size)
    }
}
