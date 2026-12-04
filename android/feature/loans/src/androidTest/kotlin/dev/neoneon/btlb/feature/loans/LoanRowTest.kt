package dev.neoneon.btlb.feature.loans

import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.ui.formatDueDate
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * [LoanRow] is one item for TalkBack that says everything the row shows (ADR 0013). The texts are
 * checked in the language the emulator runs in.
 */
@RunWith(AndroidJUnit4::class)
class LoanRowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 3)
    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private val locale = resources.configuration.locales[0]

    private fun loan(author: String = "Theodor Fontane", dueDate: LocalDate? = today.plusDays(3)) =
        Loan(
            title = "Effi Briest",
            author = author,
            barcode = "M1",
            dueDate = dueDate,
            canRenew = true,
            renewalsCount = 0,
            renewalToken = null,
            lockedByPreorder = false,
        )

    @Before
    fun enableAccessibilityChecks() {
        // The checks need Android 14; on older emulators the tests run without them.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }
    }

    @Test
    fun theRowIsReadAsOneItemWithTitleAuthorDueDateAndStatus() {
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) { LoanRow(loan = loan(), today = today) }
        }

        val dueDate = resources.getString(R.string.loan_due_date, formatDueDate(today.plusDays(3), locale))
        val status = resources.getQuantityString(
            dev.neoneon.btlb.core.ui.R.plurals.due_status_due_in,
            3,
            3,
        )
        composeTestRule
            .onNodeWithContentDescription("Effi Briest. Theodor Fontane. $dueDate. $status")
            .tryPerformAccessibilityChecks()
    }

    @Test
    fun aLoanWithoutAuthorOrDueDateSaysSo() {
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                LoanRow(loan = loan(author = "", dueDate = null), today = today)
            }
        }

        val noDueDate = resources.getString(R.string.loan_no_due_date)
        composeTestRule
            .onAllNodesWithContentDescription("Effi Briest. $noDueDate")
            .assertCountEquals(1)
    }

    @Test
    fun withoutABookmarkButtonTheRowOffersNoBookmarkAction() {
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) { LoanRow(loan = loan(), today = today) }
        }

        val dueDate = resources.getString(R.string.loan_due_date, formatDueDate(today.plusDays(3), locale))
        val status = resources.getQuantityString(dev.neoneon.btlb.core.ui.R.plurals.due_status_due_in, 3, 3)
        val row = composeTestRule.onNodeWithContentDescription("Effi Briest. Theodor Fontane. $dueDate. $status")
        assertNull(row.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions))
    }

    @Test
    fun aBookmarkedRowSaysSoAndOffersToRemoveTheBookmark() {
        var toggles = 0
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                LoanRow(loan = loan(), today = today, isBookmarked = true, onToggleBookmark = { toggles++ })
            }
        }

        val dueDate = resources.getString(R.string.loan_due_date, formatDueDate(today.plusDays(3), locale))
        val status = resources.getQuantityString(dev.neoneon.btlb.core.ui.R.plurals.due_status_due_in, 3, 3)
        val bookmarked = resources.getString(R.string.loan_bookmarked)
        val row = composeTestRule
            .onNodeWithContentDescription("Effi Briest. Theodor Fontane. $dueDate. $status. $bookmarked")
        val action = row.fetchSemanticsNode().config[SemanticsActions.CustomActions].single()

        assertEquals(resources.getString(R.string.loan_remove_bookmark), action.label)
        composeTestRule.runOnUiThread { action.action() }
        assertEquals(1, toggles)
    }

    @Test
    fun anUnbookmarkedRowOffersToAddTheBookmark() {
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                LoanRow(loan = loan(), today = today, onToggleBookmark = {})
            }
        }

        val dueDate = resources.getString(R.string.loan_due_date, formatDueDate(today.plusDays(3), locale))
        val status = resources.getQuantityString(dev.neoneon.btlb.core.ui.R.plurals.due_status_due_in, 3, 3)
        val row = composeTestRule.onNodeWithContentDescription("Effi Briest. Theodor Fontane. $dueDate. $status")
        val action = row.fetchSemanticsNode().config[SemanticsActions.CustomActions].single()

        assertEquals(resources.getString(R.string.loan_add_bookmark), action.label)
    }
}
