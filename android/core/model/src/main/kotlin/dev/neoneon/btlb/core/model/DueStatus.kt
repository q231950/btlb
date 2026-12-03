package dev.neoneon.btlb.core.model

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * When a loan is due, relative to today, for example "Due tomorrow" or "Overdue by 3 days".
 *
 * Shown next to the due date of a loan, so neither sighted nor TalkBack users have to work it out
 * from the date. A port of `DueStatus.swift` in the iOS `Loans` package; its texts are string
 * resources of `core/ui` (`dueStatusText`).
 */
sealed interface DueStatus {

    /** The due date has passed by the given number of [days], at least 1. */
    data class Overdue(val days: Int) : DueStatus

    /** The loan is due today. */
    data object DueToday : DueStatus

    /** The loan is due tomorrow. */
    data object DueTomorrow : DueStatus

    /** The loan is due in the given number of [days], at least 2. */
    data class DueIn(val days: Int) : DueStatus

    /**
     * Whether the loan is overdue or due within the given number of [days], for example the
     * reminder days in Settings.
     */
    fun isDueSoon(withinDays: Int): Boolean = when (this) {
        is Overdue, DueToday -> true
        DueTomorrow -> withinDays >= 1
        is DueIn -> days <= withinDays
    }

    companion object {

        /**
         * @param dueDate the day the loan is due
         * @param today the day it is now
         */
        fun of(dueDate: LocalDate, today: LocalDate): DueStatus {
            val days = ChronoUnit.DAYS.between(today, dueDate).toInt()

            return when {
                days < 0 -> Overdue(days = -days)
                days == 0 -> DueToday
                days == 1 -> DueTomorrow
                else -> DueIn(days = days)
            }
        }

        /**
         * @param dueDate the day the loan is due
         * @param now the moment it is now, any time of the day
         * @param zone the time zone to count the days in
         */
        fun of(dueDate: LocalDate, now: Instant, zone: ZoneId): DueStatus =
            of(dueDate, today = now.atZone(zone).toLocalDate())

        /**
         * @param dueDate the day the loan is due
         * @param clock the clock to read today from, in the clock's time zone
         */
        fun of(dueDate: LocalDate, clock: Clock): DueStatus =
            of(dueDate, today = LocalDate.now(clock))
    }
}
