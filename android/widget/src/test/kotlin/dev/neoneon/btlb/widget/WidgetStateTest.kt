package dev.neoneon.btlb.widget

import dev.neoneon.btlb.core.model.SignedInAccount
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.widget.WidgetState.NextReturn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * The rules of the widget's state, the counterpart of iOS's `WidgetStateTests` and of what
 * `WidgetSynchronisation` stores: no account, inactive accounts, no loans, more loans than fit.
 */
class WidgetStateTest {

    private val today = LocalDate.of(2026, 11, 3)

    private fun account(
        id: Long,
        isActive: Boolean = true,
        loans: List<Pair<String, LocalDate?>> = emptyList(),
    ) = SignedInAccount(
        id = id,
        libraryIdentifier = "BERLIN",
        username = "user$id",
        account = TestData.account(
            loans = loans.mapIndexed { index, (title, due) ->
                TestData.loan(title = title, barcode = "A$id-$index", dueDate = due).copy(id = id * 100 + index)
            },
        ),
        isActive = isActive,
    )

    private fun content(state: WidgetState) = state as WidgetState.Content

    // The hints

    @Test
    fun withoutAccountsTheWidgetAsksToAddOne() {
        assertEquals(WidgetState.NoAccount, WidgetState.of(emptyList(), today))
    }

    @Test
    fun withOneInactiveAccountTheWidgetAsksToActivateIt() {
        val state = WidgetState.of(listOf(account(1, isActive = false, loans = listOf("Effi Briest" to today))), today)

        assertEquals(WidgetState.NoActiveAccount(accountCount = 1), state)
    }

    @Test
    fun withSeveralInactiveAccountsTheWidgetAsksToActivateOne() {
        val state = WidgetState.of(listOf(account(1, isActive = false), account(2, isActive = false)), today)

        assertEquals(WidgetState.NoActiveAccount(accountCount = 2), state)
    }

    // The content

    @Test
    fun anActiveAccountWithoutLoansShowsNoLoanAndNoNextReturn() {
        val state = content(WidgetState.of(listOf(account(1)), today))

        assertEquals(0, state.loanCount)
        assertEquals(emptyList<WidgetState.Item>(), state.items)
        assertNull(state.nextDueDate)
        assertEquals(NextReturn.None, state.nextReturn)
    }

    @Test
    fun loansAreListedWithTheSoonestDueFirst() {
        val state = content(
            WidgetState.of(
                listOf(
                    account(
                        1,
                        loans = listOf(
                            "Late" to today.plusDays(20),
                            "Soon" to today.plusDays(2),
                            "Middle" to today.plusDays(9),
                        ),
                    ),
                ),
                today,
            ),
        )

        assertEquals(listOf("Soon", "Middle", "Late"), state.items.map { it.title })
        assertEquals(today.plusDays(2), state.nextDueDate)
        assertEquals(NextReturn.InDays(2), state.nextReturn)
    }

    @Test
    fun anItemKnowsTheLoanItOpens() {
        val state = content(WidgetState.of(listOf(account(3, loans = listOf("Effi Briest" to today))), today))

        assertEquals(WidgetState.Item(loanId = 300, title = "Effi Briest", dueDate = today), state.items.single())
    }

    @Test
    fun loansOfAllActiveAccountsAreMergedAndInactiveAccountsAreLeftOut() {
        val state = content(
            WidgetState.of(
                listOf(
                    account(1, loans = listOf("First" to today.plusDays(5))),
                    account(2, isActive = false, loans = listOf("Hidden" to today.plusDays(1))),
                    account(3, loans = listOf("Second" to today.plusDays(3))),
                ),
                today,
            ),
        )

        assertEquals(listOf("Second", "First"), state.items.map { it.title })
        assertEquals(2, state.loanCount)
    }

    @Test
    fun loansWithoutDueDateComeLastAndDontCountAsNextReturn() {
        val state = content(
            WidgetState.of(
                listOf(account(1, loans = listOf("None" to null, "Soon" to today.plusDays(4)))),
                today,
            ),
        )

        assertEquals(listOf("Soon", "None"), state.items.map { it.title })
        assertEquals(NextReturn.InDays(4), state.nextReturn)
    }

    @Test
    fun onlyLoansWithoutDueDateHaveNoNextReturn() {
        val state = content(WidgetState.of(listOf(account(1, loans = listOf("None" to null))), today))

        assertEquals(1, state.loanCount)
        assertEquals(NextReturn.None, state.nextReturn)
    }

    // The next return

    @Test
    fun dueTodayIsNotOverdue() {
        val state = content(WidgetState.of(listOf(account(1, loans = listOf("Today" to today))), today))

        assertEquals(NextReturn.InDays(0), state.nextReturn)
    }

    @Test
    fun overdueIsNotANegativeNumber() {
        val state = content(WidgetState.of(listOf(account(1, loans = listOf("Late" to today.minusDays(2)))), today))

        assertEquals(NextReturn.Overdue, state.nextReturn)
    }

    @Test
    fun theNextReturnIsCountedInDaysNotHours() {
        val state = content(WidgetState.of(listOf(account(1, loans = listOf("Tomorrow" to today.plusDays(1)))), today))

        assertEquals(NextReturn.InDays(1), state.nextReturn)
    }

    // More loans than fit

    @Test
    fun moreLoansThanFitAreCutAndCounted() {
        val loans = (1..11).map { "Book $it" to today.plusDays(it.toLong()) }

        val state = content(WidgetState.of(listOf(account(1, loans = loans)), today))

        assertEquals(WidgetState.MAX_ITEMS, state.items.size)
        assertEquals(11, state.loanCount)
        assertEquals("Book 1", state.items.first().title)
        assertEquals("Book 8", state.items.last().title)
    }

    @Test
    fun theLoansTheLayoutDoesNotShowAreSaidAsAndMore() {
        val loans = (1..11).map { "Book $it" to today.plusDays(it.toLong()) }
        val state = content(WidgetState.of(listOf(account(1, loans = loans)), today))

        assertEquals(11, state.hiddenCount(shown = 0))
        assertEquals(9, state.hiddenCount(shown = 2))
        assertEquals(7, state.hiddenCount(shown = 4))
        assertEquals(3, state.hiddenCount(shown = 8))
        // Never more than the items hold
        assertEquals(3, state.hiddenCount(shown = 20))
    }

    @Test
    fun noLoanIsHiddenWhenAllAreShown() {
        val state = content(WidgetState.of(listOf(account(1, loans = listOf("One" to today))), today))

        assertEquals(0, state.hiddenCount(shown = 1))
        assertEquals(0, state.hiddenCount(shown = 4))
    }
}
