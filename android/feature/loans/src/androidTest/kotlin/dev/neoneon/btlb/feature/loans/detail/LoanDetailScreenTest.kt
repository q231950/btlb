package dev.neoneon.btlb.feature.loans.detail

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.review.AppReviewStore
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.testing.FakeAppReviewStore
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.FakeReminderSettings
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import dev.neoneon.btlb.core.ui.formatDueDate
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.loans.LoansDependencies
import dev.neoneon.btlb.feature.loans.R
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
 * The loan detail with the fake gateway, an in-memory database and Compose's accessibility checks
 * (ADR 0013): confirming, cancelling, a renewal that works and one that fails.
 */
@RunWith(AndroidJUnit4::class)
class LoanDetailScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private var notificationsAllowed = true
    private val today: LocalDate = LocalDate.of(2026, 11, 3)
    private val clock: Clock =
        Clock.fixed(ZonedDateTime.of(today.atTime(12, 0), zone).toInstant(), zone)

    private val library = TestData.berlin.identifier
    private val credentials = TestData.credentials

    private lateinit var database: BtlbDatabase
    private lateinit var gateway: FakePaperGateway
    private lateinit var repository: AccountRepository
    private var backPresses = 0

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        gateway = FakePaperGateway()
        repository = testAccountRepository(
            database.accountDao(),
            gateway,
            FakeCredentialStore(),
            clock,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    /** Stores an account with the loan and shows the loan's detail */
    private fun showLoan(
        loan: Loan = TestData.loan(
            title = "Effi Briest",
            barcode = "M1",
            dueDate = today.plusDays(2),
            renewalToken = "t1",
            shelfMark = "DE 5 FON",
            extraInfo = listOf(LoanInfo(label = "Standort", value = "Erwachsenenbibliothek")),
        ),
    ): Loan {
        val stored = runBlocking {
            gateway.addAccount(library, credentials, TestData.account(loans = listOf(loan)))
            val id = repository.addAccount(library, credentials)
            repository.observeAccount(id).first()!!.account.loans.single()
        }
        val dependencies = object : LoansDependencies {
            override val accountRepository: AccountRepository = repository
            override val bookmarkRepository: BookmarkRepository = BookmarkRepository(database.bookmarkDao(), clock)
            override val clock: Clock = this@LoanDetailScreenTest.clock
            override val reminderSettings: ReminderSettingsStore = FakeReminderSettings()
            override val appReview: AppReviewStore = FakeAppReviewStore()
            override fun notificationsAllowed(): Boolean = this@LoanDetailScreenTest.notificationsAllowed
        }
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                LoanDetailRoute(loanId = stored.id, dependencies = dependencies, onBack = { backPresses++ })
            }
        }
        return stored
    }

    /** The Renew button of the screen, not the one of the confirmation */
    private val renewButton: SemanticsMatcher
        get() = hasText(string(R.string.renewal_renew)) and hasClickAction() and !hasAnyAncestor(isDialog())

    private val confirmButton: SemanticsMatcher
        get() = hasText(string(R.string.renewal_renew)) and hasAnyAncestor(isDialog())

    private fun waitUntilShown(matcher: SemanticsMatcher) =
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }

    private fun formatted(date: LocalDate): String =
        formatDueDate(date, context.resources.configuration.locales[0] ?: Locale.getDefault())

    @Test
    fun theBookmarkButtonBookmarksTheLoanAndRemovesTheBookmarkAgain() {
        showLoan()

        composeTestRule.onNodeWithContentDescription(string(R.string.loan_add_bookmark)).performClick()
        waitUntilShown(hasContentDescription(string(R.string.loan_remove_bookmark)))

        composeTestRule.onNodeWithContentDescription(string(R.string.loan_remove_bookmark)).performClick()
        waitUntilShown(hasContentDescription(string(R.string.loan_add_bookmark)))
    }

    @Test
    fun showsTheLoanWithItsDetails() {
        showLoan()

        waitUntilShown(hasText(string(R.string.loan_detail_loaned_until)))
        composeTestRule.onNodeWithText(formatted(today.plusDays(2))).assertExists()
        composeTestRule.onNodeWithText("DE 5 FON").assertExists()
        composeTestRule.onNodeWithText("Erwachsenenbibliothek").assertExists()
        composeTestRule.onNodeWithText(string(R.string.loan_detail_not_locked_by_preorder)).assertExists()
        composeTestRule.onNode(renewButton).assertExists()
    }

    @Test
    fun saysWhenTheLoanIsRemindedOf() {
        showLoan(TestData.loan(title = "Effi Briest", barcode = "M1", dueDate = today.plusDays(10)))

        waitUntilShown(hasText(string(R.string.loan_detail_reminder_on, formatted(today.plusDays(7)))))
    }

    @Test
    fun withoutNotificationsNoReminderIsPromised() {
        notificationsAllowed = false
        showLoan(TestData.loan(title = "Effi Briest", barcode = "M1", dueDate = today.plusDays(10)))

        waitUntilShown(hasText(string(R.string.loan_detail_loaned_until)))
        composeTestRule
            .onNodeWithText(string(R.string.loan_detail_reminder_on, formatted(today.plusDays(7))))
            .assertDoesNotExist()
    }

    @Test
    fun cancellingTheConfirmationRenewsNothing() {
        showLoan()
        waitUntilShown(renewButton)

        composeTestRule.onNode(renewButton).performClick()
        composeTestRule.onNodeWithText(string(R.string.renewal_confirmation_title)).assertExists()
        composeTestRule.onNodeWithText(string(UiR.string.cancel)).performClick()

        composeTestRule.onNodeWithText(string(R.string.renewal_confirmation_title)).assertDoesNotExist()
        assertTrue(gateway.renewCalls.isEmpty())
    }

    @Test
    fun aConfirmedRenewalShowsTheNewDueDate() {
        val newDueDate = today.plusDays(30)
        gateway.addRenewal(library, "M1", RenewedLoan(dueDate = newDueDate, renewalsCount = 1, canRenew = true))
        val loan = showLoan()
        waitUntilShown(renewButton)

        composeTestRule.onNode(renewButton).performClick()
        composeTestRule.onNode(confirmButton).performClick()

        waitUntilShown(hasText(string(R.string.renewal_renewed_now_due, formatted(newDueDate))))
        composeTestRule.onNodeWithText(string(R.string.renewal_confirmation_title)).assertDoesNotExist()
        assertEquals(listOf(loan), gateway.renewCalls.map { it.loan })
    }

    @Test
    fun aFailedRenewalSaysWhy() {
        gateway.renewError = LibraryError.RenewalRefused(reason = "Vorgemerkt")
        showLoan()
        waitUntilShown(renewButton)

        composeTestRule.onNode(renewButton).performClick()
        composeTestRule.onNode(confirmButton).performClick()

        waitUntilShown(hasText(string(R.string.renewal_failed)))
        composeTestRule
            .onNodeWithText(string(R.string.renewal_failed_library_reason, "Vorgemerkt"))
            .assertExists()
        // It can be tried again.
        composeTestRule.onNode(renewButton).assertExists()
    }

    @Test
    fun aLoanThatCantBeRenewedSaysSoInsteadOfOfferingTheButton() {
        showLoan(TestData.loan(barcode = "M1", canRenew = false, lockedByPreorder = true))

        waitUntilShown(hasText(string(R.string.renewal_not_renewable)))
        composeTestRule.onNode(renewButton).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.loan_detail_locked_by_preorder)).assertExists()
    }

    @Test
    fun theBackButtonGoesBack() {
        showLoan()
        waitUntilShown(renewButton)

        composeTestRule.onNodeWithContentDescription(string(UiR.string.back)).performClick()

        assertEquals(1, backPresses)
    }
}
