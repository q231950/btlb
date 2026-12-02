package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The cases of `DueStatusTests.swift` in the iOS `Loans` package. Due dates are days without a
 * time here, so the iOS cases with due dates at different hours of a day become one case each.
 */
class DueStatusTest {

    private val berlin: ZoneId = ZoneId.of("Europe/Berlin")

    /** Late in the evening, so a due date the next day is still "tomorrow" and not "today". */
    private val now: Instant = ZonedDateTime.of(2026, 11, 29, 22, 30, 0, 0, berlin).toInstant()

    private val today: LocalDate = LocalDate.of(2026, 11, 29)

    private fun status(daysFromNow: Long): DueStatus =
        DueStatus.of(dueDate = today.plusDays(daysFromNow), now = now, zone = berlin)

    @Test
    fun overdueByOneDay() {
        assertEquals(DueStatus.Overdue(days = 1), status(daysFromNow = -1))
    }

    @Test
    fun overdueBySeveralDays() {
        assertEquals(DueStatus.Overdue(days = 12), status(daysFromNow = -12))
    }

    @Test
    fun dueToday() {
        assertEquals(DueStatus.DueToday, status(daysFromNow = 0))
    }

    @Test
    fun dueTomorrowLateInTheEvening() {
        assertEquals(DueStatus.DueTomorrow, status(daysFromNow = 1))
    }

    @Test
    fun dueInTwoDays() {
        assertEquals(DueStatus.DueIn(days = 2), status(daysFromNow = 2))
    }

    @Test
    fun dueInSeveralDaysAcrossTheEndOfDaylightSavingTime() {
        val summer = ZonedDateTime.of(2026, 10, 20, 9, 0, 0, 0, berlin).toInstant()
        val autumn = LocalDate.of(2026, 11, 3)

        assertEquals(DueStatus.DueIn(days = 14), DueStatus.of(dueDate = autumn, now = summer, zone = berlin))
    }

    @Test
    fun daysAreCountedInTheGivenTimeZone() {
        // 23:30 in UTC on the 29th is already half past midnight on the 30th in Berlin
        val lateInUtc = Instant.parse("2026-11-29T23:30:00Z")
        val dueDate = LocalDate.of(2026, 11, 30)

        assertEquals(DueStatus.DueToday, DueStatus.of(dueDate = dueDate, now = lateInUtc, zone = berlin))
        assertEquals(DueStatus.DueTomorrow, DueStatus.of(dueDate = dueDate, now = lateInUtc, zone = ZoneId.of("UTC")))
    }

    @Test
    fun todayIsReadFromTheClock() {
        val clock = Clock.fixed(now, berlin)

        assertEquals(DueStatus.DueIn(days = 3), DueStatus.of(dueDate = today.plusDays(3), clock = clock))
    }

    @Test
    fun overdueAndDueTodayAreAlwaysDueSoon() {
        assertTrue(DueStatus.Overdue(days = 30).isDueSoon(withinDays = 0))
        assertTrue(DueStatus.DueToday.isDueSoon(withinDays = 0))
    }

    @Test
    fun dueSoonWithinTheThreshold() {
        assertTrue(DueStatus.DueTomorrow.isDueSoon(withinDays = 1))
        assertTrue(DueStatus.DueIn(days = 3).isDueSoon(withinDays = 3))
    }

    @Test
    fun notDueSoonAfterTheThreshold() {
        assertFalse(DueStatus.DueTomorrow.isDueSoon(withinDays = 0))
        assertFalse(DueStatus.DueIn(days = 4).isDueSoon(withinDays = 3))
    }
}
