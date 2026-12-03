package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DueDateTest {

    @Test
    fun readsTheDateFormatOfPaper() {
        assertEquals(LocalDate.of(2026, 11, 3), DueDate.parse("03.11.2026"))
    }

    @Test
    fun readsTheLastDayOfTheYear() {
        assertEquals(LocalDate.of(2026, 12, 31), DueDate.parse("31.12.2026"))
    }

    @Test
    fun readsDaysAndMonthsWithoutLeadingZeros() {
        assertEquals(LocalDate.of(2027, 1, 5), DueDate.parse("5.1.2027"))
    }

    @Test
    fun ignoresSurroundingWhitespace() {
        assertEquals(LocalDate.of(2026, 11, 3), DueDate.parse(" 03.11.2026\n"))
    }

    @Test
    fun readsTheTwentyNinthOfFebruaryInALeapYear() {
        assertEquals(LocalDate.of(2028, 2, 29), DueDate.parse("29.02.2028"))
    }

    @Test
    fun anEmptyDueDateIsNoDate() {
        assertNull(DueDate.parse(""))
        assertNull(DueDate.parse("   "))
    }

    @Test
    fun aDayThatDoesNotExistIsNoDate() {
        assertNull(DueDate.parse("31.02.2026"))
        assertNull(DueDate.parse("29.02.2027"))
        assertNull(DueDate.parse("01.13.2026"))
    }

    @Test
    fun otherFormatsAreNoDate() {
        assertNull(DueDate.parse("2026-11-03"))
        assertNull(DueDate.parse("03/11/2026"))
        assertNull(DueDate.parse("03.11.26"))
        assertNull(DueDate.parse("heute"))
    }
}
