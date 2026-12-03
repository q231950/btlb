package dev.neoneon.btlb.feature.accounts

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.ui.formatDueDate
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.account.LOAN_LIST_TEST_TAG
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The sign-in form and the account screen with its loans and charges, with the fake gateway, an
 * in-memory database and Compose's accessibility checks (ADR 0013), from signing in to signing out.
 */
@RunWith(AndroidJUnit4::class)
class AccountsScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 11, 3)

    private val library = TestData.berlin
    private val credentials = TestData.credentials

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var credentialStore: FakeCredentialStore
    private lateinit var repository: AccountRepository
    private val openedLoans = mutableListOf<Long>()

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }

        val clock = Clock.fixed(ZonedDateTime.of(today.atTime(12, 0), zone).toInstant(), zone)
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        credentialStore = FakeCredentialStore()
        repository = testAccountRepository(database.accountDao(), gateway, credentialStore, clock)
        gateway.addAccount(library.identifier, credentials, TestData.account())

        val dependencies = object : AccountsDependencies {
            override val accountRepository: AccountRepository = repository
            override val paperGateway: PaperGateway = gateway
            override val clock: Clock = clock
        }
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                AccountsRoot(dependencies, onLoanClick = { openedLoans += it })
            }
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    // Signing in

    @Test
    fun signingInShowsTheAccountWithItsLoans() {
        signIn(credentials)

        waitUntilShown(hasText(TestData.account().name))
        waitUntilShown(hasContentDescription("Der Process", substring = true))
        composeTestRule
            .onNodeWithContentDescription("Effi Briest", substring = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(library.name).assertIsDisplayed()
    }

    @Test
    fun tappingALoanOpensIt() {
        signIn(credentials)
        waitUntilShown(hasContentDescription("Effi Briest", substring = true))

        composeTestRule
            .onNodeWithContentDescription("Effi Briest", substring = true)
            .performClick()

        val effi = runBlocking {
            repository.observeAccounts().first().single().account.loans.single { it.title == "Effi Briest" }
        }
        assertEquals(listOf(effi.id), openedLoans)
    }

    @Test
    fun aWrongPasswordSaysSo() {
        signIn(credentials.copy(password = "wrong"))

        waitUntilShown(hasText(string(R.string.error_sign_in_failed_title)))
        composeTestRule
            .onNodeWithText(string(R.string.error_incorrect_credentials))
            .assertIsDisplayed()
        assertNoAccount()
    }

    @Test
    fun aLibraryThatIsDownSaysSo() {
        gateway.error = LibraryError.LibraryUnavailable

        signIn(credentials)

        waitUntilShown(hasText(string(R.string.error_library_unavailable_title)))
        composeTestRule
            .onNodeWithText(string(R.string.error_library_unavailable))
            .assertIsDisplayed()
        assertNoAccount()
    }

    @Test
    fun noNetworkSaysSo() {
        gateway.error = LibraryError.Network(details = "offline")

        signIn(credentials)

        waitUntilShown(hasText(string(R.string.error_no_network_title)))
        composeTestRule.onNodeWithText(string(R.string.error_no_network)).assertIsDisplayed()
        assertNoAccount()
    }

    // The account

    @Test
    fun pullingTheLoansDownUpdatesThem() {
        signIn(credentials)
        waitUntilShown(hasContentDescription("Der Process", substring = true))
        val newLoans = listOf(TestData.loan(title = "Der Schimmelreiter", barcode = "M7"))
        gateway.addAccount(library.identifier, credentials, TestData.account(loans = newLoans))

        composeTestRule.onNodeWithTag(LOAN_LIST_TEST_TAG).performTouchInput { swipeDown() }

        waitUntilShown(hasContentDescription("Der Schimmelreiter", substring = true))
        waitUntilGone(hasContentDescription("Der Process", substring = true))
    }

    @Test
    fun signingOutAsksFirstThenShowsTheSignInFormAgain() {
        signIn(credentials)
        waitUntilShown(hasContentDescription("Der Process", substring = true))

        composeTestRule.onNodeWithContentDescription(string(UiR.string.more_options)).performClick()
        composeTestRule.onNodeWithText(string(R.string.sign_out)).performClick()
        composeTestRule
            .onNodeWithText(string(R.string.sign_out_confirmation_title))
            .assertIsDisplayed()
        composeTestRule
            .onNode(hasText(string(R.string.sign_out)) and hasClickAction())
            .performClick()

        waitUntilShown(hasText(string(R.string.sign_in_select_library)))
        assertNoAccount()
        assertTrue(credentialStore.passwords.isEmpty())
    }

    // Charges

    @Test
    fun anAccountWithoutChargesShowsNoCharges() {
        signIn(credentials)
        waitUntilShown(hasContentDescription("Der Process", substring = true))

        composeTestRule.onAllNodesWithText(string(R.string.charges)).assertCountEquals(0)
        composeTestRule.onAllNodesWithText(string(R.string.charges_sum)).assertCountEquals(0)
        composeTestRule
            .onAllNodesWithText(string(R.string.charges_all_settled))
            .assertCountEquals(0)
    }

    @Test
    fun chargesAreShownBelowTheLoansWithWhatIsOwed() {
        val charges = listOf(
            TestData.charge(
                reason = "Säumnisgebühr",
                item = "Effi Briest",
                date = LocalDate.of(2026, 10, 27),
                amount = Euros(150),
            ),
            TestData.charge(
                reason = "Vormerkgebühr",
                item = "Der Process",
                date = LocalDate.of(2026, 10, 30),
                amount = Euros(200),
            ),
        )
        gateway.addAccount(
            library.identifier,
            credentials,
            TestData.account(balance = TestData.balance(charges)),
        )

        signIn(credentials)

        waitUntilShown(hasContentDescription("Der Process", substring = true))
        scrollTo(hasText(string(R.string.charges_sum)))
        composeTestRule.onNodeWithText(string(R.string.charges)).assertIsDisplayed()
        // Each charge is one item with its reason, item, day and amount
        composeTestRule
            .onNode(
                hasText("Säumnisgebühr") and hasText("Effi Briest") and
                    hasText(formatDueDate(LocalDate.of(2026, 10, 27), locale)) and
                    hasText(Euros(150).format(locale)),
            )
            .assertIsDisplayed()
        composeTestRule
            .onNode(hasText("Vormerkgebühr") and hasText(Euros(200).format(locale)))
            .assertIsDisplayed()
        composeTestRule
            .onNode(hasText(string(R.string.charges_sum)) and hasText(Euros(350).format(locale)))
            .assertIsDisplayed()
    }

    @Test
    fun settledChargesSayThatNothingIsOwed() {
        val charges = listOf(TestData.charge(reason = "Vormerkgebühr", amount = Euros.ZERO))
        gateway.addAccount(
            library.identifier,
            credentials,
            TestData.account(balance = TestData.balance(charges)),
        )

        signIn(credentials)

        waitUntilShown(hasContentDescription("Der Process", substring = true))
        scrollTo(hasText(string(R.string.charges_all_settled)))
        composeTestRule
            .onNodeWithText(string(R.string.charge_settled, "Vormerkgebühr"))
            .assertIsDisplayed()
        composeTestRule.onAllNodesWithText(string(R.string.charges_sum)).assertCountEquals(0)
    }

    @Test
    fun theDemoAccountShowsItsCharge() {
        signIn(Credentials(username = DemoAccount.USERNAME, password = DemoAccount.PASSWORD))

        waitUntilShown(hasContentDescription("Der Process", substring = true))
        scrollTo(hasText(string(R.string.charges_sum)))
        composeTestRule
            .onNode(
                hasText("Säumnisgebühr") and hasText("Kinder- und Hausmärchen") and
                    hasText(formatDueDate(today, locale)) and hasText(Euros(150).format(locale)),
            )
            .assertIsDisplayed()
        assertTrue(gateway.signInCalls.isEmpty())
    }

    // Helpers

    /** The app's language, which amounts and days are formatted in */
    private val locale: Locale get() = context.resources.configuration.locales[0]

    /** Scrolls the account's list until something is shown. */
    private fun scrollTo(matcher: SemanticsMatcher) {
        composeTestRule.onNodeWithTag(LOAN_LIST_TEST_TAG).performScrollToNode(matcher)
    }

    /** Fills in the sign-in form for Berlin and presses "Sign In". */
    private fun signIn(credentials: Credentials) {
        waitUntilShown(hasText(string(R.string.sign_in_select_library)))
        composeTestRule.onNodeWithText(string(R.string.sign_in_select_library)).performClick()
        composeTestRule.onNodeWithText(library.name).performClick()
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

    private fun assertNoAccount() {
        assertTrue(runBlocking { repository.observeAccounts().first() }.isEmpty())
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
