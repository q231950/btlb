package dev.neoneon.btlb.widget

import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.SignedInAccount
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * What a widget shows, built from the stored accounts like `WidgetState.swift` and
 * `WidgetSynchronisation` do on iOS: a hint when there is no account to show, else the next due
 * date and the loans due soonest.
 *
 * Plain Kotlin, so the rules are tested without Glance; the widget turns it into text and layout.
 */
sealed interface WidgetState {

    /** There is no account on this device: the widget asks to add one. */
    data object NoAccount : WidgetState

    /**
     * There are [accountCount] accounts, and none of them is active: the widget asks to activate one.
     */
    data class NoActiveAccount(val accountCount: Int) : WidgetState

    /**
     * The loans of the active accounts.
     *
     * @property today the day the days are counted from
     * @property loanCount the number of loans of all active accounts
     * @property items the loans due soonest, the ones without due date last, at most [MAX_ITEMS]
     */
    data class Content(
        val today: LocalDate,
        val loanCount: Int,
        val items: List<Item>,
    ) : WidgetState {

        /** The day the next loan is due, the earliest of all active accounts, `null` without one */
        val nextDueDate: LocalDate? = items.firstNotNullOfOrNull { it.dueDate }

        /** How far the next due date is */
        val nextReturn: NextReturn = when {
            nextDueDate == null -> NextReturn.None
            else -> {
                val days = ChronoUnit.DAYS.between(today, nextDueDate).toInt()
                if (days < 0) NextReturn.Overdue else NextReturn.InDays(days)
            }
        }

        /**
         * The number of loans that aren't among the [shown] ones, said as "and 3 more" where the
         * widget lists fewer loans than [items] has
         */
        fun hiddenCount(shown: Int): Int = (loanCount - shown.coerceIn(0, items.size)).coerceAtLeast(0)
    }

    /**
     * A loan in a widget.
     *
     * @property loanId the ID of the loan on this device, which tapping it opens
     * @property dueDate the day the loan is due, `null` if the library sent none
     */
    data class Item(
        val loanId: Long,
        val title: String,
        val dueDate: LocalDate?,
    )

    /** How far the next due date is, as iOS's `daysUntilNextReturnDate...` tell it */
    sealed interface NextReturn {

        /** There is no loan with a due date: iOS shows a panda. */
        data object None : NextReturn

        /** The next due date has passed; a number of days below zero is never shown. */
        data object Overdue : NextReturn

        /** The next due date is in [days] days, `0` meaning today. */
        data class InDays(val days: Int) : NextReturn
    }

    companion object {

        /** The most loans a widget lists, iOS's `fetchLimit` for its widgets; the largest size shows fewer */
        const val MAX_ITEMS = 8

        /**
         * The state for the given accounts, in the order they were added. Inactive accounts count
         * only for the hint; their loans aren't shown.
         *
         * @param today the day it is now
         */
        fun of(accounts: List<SignedInAccount>, today: LocalDate): WidgetState {
            if (accounts.isEmpty()) return NoAccount

            val active = accounts.filter { it.isActive }
            if (active.isEmpty()) return NoActiveAccount(accountCount = accounts.size)

            val loans = active.flatMap { it.account.loans }
            // The soonest due first, loans without a due date last; stable, so equal dates keep the
            // order of the accounts and their loans
            val sorted = loans.sortedWith(compareBy<Loan> { it.dueDate == null }.thenBy { it.dueDate })
            return Content(
                today = today,
                loanCount = loans.size,
                items = sorted.take(MAX_ITEMS).map { Item(loanId = it.id, title = it.title, dueDate = it.dueDate) },
            )
        }
    }
}
