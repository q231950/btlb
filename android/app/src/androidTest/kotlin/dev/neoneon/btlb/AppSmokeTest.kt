package dev.neoneon.btlb

import android.os.Build
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.demo.DemoAccount
import dev.neoneon.btlb.core.paper.NativePaperGateway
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
import dev.neoneon.btlb.feature.accounts.R as AccountsR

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
        signOutEverywhere()
    }

    @After
    fun tearDown() {
        scenario?.close()
        signOutEverywhere()
    }

    @Test
    fun libpaperLoadsAndListsTheLibraries() = runTest {
        val libraries = NativePaperGateway().libraries()

        assertTrue(libraries.isNotEmpty())
        assertTrue(libraries.any { it.enabledForLogin })
    }

    @Test
    fun theAppStartsAndTheDemoAccountSignsInAndShowsItsLoans() {
        val library = runBlocking { firstLibraryForLogin() }
        scenario = ActivityScenario.launch(MainActivity::class.java)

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

        waitUntilShown(hasText("Demo"))
        waitUntilShown(hasContentDescription("Der Process", substring = true))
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
    private fun signOutEverywhere() = runBlocking {
        val repository = application.container.accountRepository
        repository.observeAccounts().first().forEach { repository.signOut(it.id) }
    }

    private fun waitUntilShown(matcher: SemanticsMatcher) =
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
}
