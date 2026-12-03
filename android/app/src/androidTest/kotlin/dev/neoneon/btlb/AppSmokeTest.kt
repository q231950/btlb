package dev.neoneon.btlb

import android.os.Build
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.paper.NativePaperGateway
import dev.neoneon.btlb.core.ui.formatDueDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.Collator
import java.time.LocalDate
import java.util.Locale
import dev.neoneon.btlb.core.ui.R as UiR
import dev.neoneon.btlb.feature.accounts.R as AccountsR
import dev.neoneon.btlb.feature.loans.R as LoansR

/**
 * The app as people get it, on an emulator (ADR 0013): the real libpaper, database and credential
 * store. Run it on x86_64 to check that the `.so` of that ABI loads.
 */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val application: BtlbApplication = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }
        deleteAllAccounts()
    }

    @After
    fun tearDown() {
        scenario?.close()
        deleteAllAccounts()
    }

    @Test
    fun libpaperLoadsAndListsTheLibraries() = runTest {
        val libraries = NativePaperGateway().libraries()

        assertTrue(libraries.isNotEmpty())
        assertTrue(libraries.any { it.enabledForLogin })
    }

    @Test
    fun theDemoAccountIsAddedShowsItsLoansAndRenewsOne() {
        val library = runBlocking { firstLibraryForLogin() }
        scenario = ActivityScenario.launch(MainActivity::class.java)

        // Without accounts the list offers to add one
        val addAccount = application.getString(AccountsR.string.add_account)
        waitUntilShown(hasText(addAccount) and hasClickAction())
        composeTestRule.onNode(hasText(addAccount) and hasClickAction()).performClick()

        val selectLibrary = application.getString(AccountsR.string.sign_in_select_library)
        waitUntilShown(hasText(selectLibrary))
        composeTestRule.onNodeWithText(selectLibrary).performClick()
        composeTestRule.onAllNodesWithText(library).onFirst().performClick()
        composeTestRule
            .onNodeWithText(application.getString(AccountsR.string.sign_in_username))
            .performTextInput(DemoAccount.USERNAME)
        composeTestRule
            .onNodeWithText(application.getString(AccountsR.string.sign_in_password))
            .performTextInput(DemoAccount.PASSWORD)
        composeTestRule
            .onNode(
                hasText(application.getString(AccountsR.string.sign_in_button)) and hasClickAction(),
            )
            .performClick()

        // Back in the list, the demo account under its header with its loans
        waitUntilShown(hasText(application.getString(AccountsR.string.accounts_title)))
        waitUntilShown(hasContentDescription("Der Process", substring = true))
        waitUntilShown(hasContentDescription("Effi Briest", substring = true))

        // The loan detail, and a demo renewal, which keeps the due date (in 2 days), as on iOS
        composeTestRule.onNodeWithContentDescription("Der Process", substring = true).performClick()
        val renew = application.getString(LoansR.string.renewal_renew)
        val renewButton = hasText(renew) and hasClickAction() and !hasAnyAncestor(isDialog())
        waitUntilShown(renewButton)
        composeTestRule.onNode(renewButton).performClick()
        composeTestRule.onNode(hasText(renew) and hasAnyAncestor(isDialog())).performClick()
        val dueDate = formatDueDate(
            LocalDate.now().plusDays(2),
            application.resources.configuration.locales[0] ?: Locale.getDefault(),
        )
        waitUntilShown(hasText(application.getString(LoansR.string.renewal_renewed_now_due, dueDate)))

        // Back to the list
        composeTestRule.onNodeWithContentDescription(application.getString(UiR.string.back)).performClick()
        waitUntilShown(hasContentDescription("Effi Briest", substring = true))
    }

    /** The name of the library listed first in the sign-in form, which sorts them by name */
    private suspend fun firstLibraryForLogin(): String {
        val collator = Collator.getInstance()
        return application.container.paperGateway.libraries()
            .filter { it.enabledForLogin }
            .map { it.name }
            .sortedWith(collator)
            .first()
    }

    /** Starts from a device without accounts, and leaves it so. */
    private fun deleteAllAccounts() = runBlocking {
        val repository = application.container.accountRepository
        repository.observeAccounts().first().forEach { repository.deleteAccount(it.id) }
    }

    private fun waitUntilShown(matcher: SemanticsMatcher) =
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
}
