package dev.neoneon.btlb.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.widget.WidgetState.Item
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * What the widget shows at each of its sizes, with `runGlanceAppWidgetUnitTest` on Robolectric
 * (ADR 0013): the state is turned into text, so these check what people read.
 */
@RunWith(AndroidJUnit4::class)
class BtlbWidgetContentTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 11, 3)

    private fun loans(count: Int, loanCount: Int = count) = WidgetState.Content(
        today = today,
        loanCount = loanCount,
        items = (1..count).map { Item(loanId = it.toLong(), title = "Book $it", dueDate = today.plusDays(it + 1L)) },
    )

    // Small

    @Test
    fun smallShowsTheDaysAndNoLoans() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.SMALL)
        provideComposable { BtlbWidgetContent(loans(count = 3)) }

        onNode(hasText("2")).assertExists()
        onNode(hasText("until next expiry date")).assertExists()
        onNode(hasText("Book 1")).assertDoesNotExist()
    }

    @Test
    fun smallShowsAnExclamationMarkWhenOverdue() = runGlanceAppWidgetUnitTest {
        val overdue = WidgetState.Content(today, loanCount = 1, items = listOf(Item(1, "Late", today.minusDays(2))))
        setContext(context)
        setAppWidgetSize(BtlbWidget.SMALL)
        provideComposable { BtlbWidgetContent(overdue) }

        onNode(hasText("!")).assertExists()
        onNode(hasText("The next return date has passed")).assertExists()
    }

    @Test
    fun smallShowsThePandaWithoutLoans() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.SMALL)
        provideComposable { BtlbWidgetContent(WidgetState.Content(today, loanCount = 0, items = emptyList())) }

        onNode(hasText("🐼")).assertExists()
        onNode(hasText("Nothing loaned.")).assertExists()
    }

    @Test
    fun smallSaysShortWhatToDoWithoutAccount() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.SMALL)
        provideComposable { BtlbWidgetContent(WidgetState.NoAccount) }

        onNode(hasText("Add your library account")).assertExists()
    }

    // Medium

    @Test
    fun mediumListsTwoLoansAndSaysHowManyMore() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.MEDIUM)
        provideComposable { BtlbWidgetContent(loans(count = 8, loanCount = 11)) }

        onNode(hasText("2")).assertExists()
        onNode(hasText("until upcoming expiry date")).assertExists()
        onNode(hasText("Book 1")).assertExists()
        onNode(hasText("Book 2")).assertExists()
        onNode(hasText("Book 3")).assertDoesNotExist()
        onNode(hasText("and 9 more")).assertExists()
        onNode(hasText("Due in 2 days")).assertExists()
    }

    @Test
    fun mediumSaysNothingMoreWhenAllLoansAreListed() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.MEDIUM)
        provideComposable { BtlbWidgetContent(loans(count = 2)) }

        onNode(hasText("Book 2")).assertExists()
        onNode(hasText("and 0 more")).assertDoesNotExist()
    }

    @Test
    fun mediumSaysWhatToDoWithoutActiveAccounts() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.MEDIUM)
        provideComposable { BtlbWidgetContent(WidgetState.NoActiveAccount(accountCount = 2)) }

        onNode(hasText("None of the library accounts is activated. Activate one now.")).assertExists()
    }

    // Large

    @Test
    fun largeListsFourLoansAndSaysHowManyMore() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.LARGE)
        provideComposable { BtlbWidgetContent(loans(count = 8, loanCount = 10)) }

        onNode(hasText("2")).assertExists()
        (1..4).forEach { onNode(hasText("Book $it")).assertExists() }
        onNode(hasText("Book 5")).assertDoesNotExist()
        onNode(hasText("and 6 more")).assertExists()
    }

    @Test
    fun aLoanWithoutDueDateSaysSo() = runGlanceAppWidgetUnitTest {
        val state = WidgetState.Content(today, loanCount = 1, items = listOf(Item(1, "Undated", null)))
        setContext(context)
        setAppWidgetSize(BtlbWidget.LARGE)
        provideComposable { BtlbWidgetContent(state) }

        onNode(hasText("Undated")).assertExists()
        onNode(hasText("No due date")).assertExists()
    }

    @Test
    fun largeSaysWhatToDoWithoutAccount() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.LARGE)
        provideComposable { BtlbWidgetContent(WidgetState.NoAccount) }

        onNode(hasText("No library account found. Add one now.")).assertExists()
    }

    // German

    @Config(qualifiers = "de")
    @Test
    fun theTextsAreGerman() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(BtlbWidget.MEDIUM)
        provideComposable { BtlbWidgetContent(loans(count = 3, loanCount = 5)) }

        onNode(hasText("bis zum nächsten Leihfristende")).assertExists()
        onNode(hasText("und 3 weitere")).assertExists()
        onNode(hasText("Fällig in 2 Tagen")).assertExists()
    }

    // The layouts

    @Test
    fun theSizesAreMappedToTheirLayouts() {
        assertEquals(WidgetSize.SMALL, WidgetSize.of(BtlbWidget.SMALL))
        assertEquals(WidgetSize.MEDIUM, WidgetSize.of(BtlbWidget.MEDIUM))
        assertEquals(WidgetSize.LARGE, WidgetSize.of(BtlbWidget.LARGE))
        assertEquals(WidgetSize.SMALL, WidgetSize.of(DpSize(110.dp, 250.dp)))
    }

    @Test
    fun theTextsDescribeTheDaysAsASentence() {
        val resources = context.resources

        assertEquals("1 day until the next return date", WidgetState.NextReturn.InDays(1).description(resources))
        assertEquals("3 days until the next return date", WidgetState.NextReturn.InDays(3).description(resources))
        assertEquals("Overdue", WidgetState.NextReturn.Overdue.description(resources))
        assertEquals("No loans", WidgetState.NextReturn.None.description(resources))
    }
}
