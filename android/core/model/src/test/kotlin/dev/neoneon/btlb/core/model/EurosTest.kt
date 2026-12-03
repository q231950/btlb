package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class EurosTest {

    // Reading the totals libraries send

    @Test
    fun readsTheTotalOfPaia() {
        assertEquals(Euros(100), Euros.parse("1.00 EUR"))
        assertEquals(Euros(0), Euros.parse("0.00 EUR"))
    }

    @Test
    fun readsGermanAmountsWithTheEuroSign() {
        assertEquals(Euros(150), Euros.parse("1,50 €"))
        assertEquals(Euros(150), Euros.parse("1,50 €"))
        assertEquals(Euros(150), Euros.parse("1,50€"))
    }

    @Test
    fun readsTheNegativeBalanceOfHamburg() {
        assertEquals(Euros(-200), Euros.parse("-2,00 €"))
        assertEquals(Euros(0), Euros.parse("0,00 €"))
        // paper's total when Hamburg's page has none
        assertEquals(Euros(0), Euros.parse("0,0"))
    }

    @Test
    fun readsThousands() {
        assertEquals(Euros(123456), Euros.parse("1.234,56 €"))
        assertEquals(Euros(123456), Euros.parse("1,234.56 EUR"))
        assertEquals(Euros(123456700), Euros.parse("1.234.567"))
    }

    @Test
    fun readsAmountsWithoutCentsAndWithTheCurrencyFirst() {
        assertEquals(Euros(1200), Euros.parse("12"))
        assertEquals(Euros(50), Euros.parse(",50"))
        assertEquals(Euros(250), Euros.parse("EUR 2.50"))
        assertEquals(Euros(250), Euros.parse("€2.50"))
        assertEquals(Euros(250), Euros.parse(" 2,5 € \n"))
    }

    @Test
    fun roundsToCents() {
        assertEquals(Euros(101), Euros.parse("1.005 EUR"))
    }

    @Test
    fun aTextWithoutAnAmountIsNoAmount() {
        assertNull(Euros.parse(""))
        assertNull(Euros.parse(" € "))
        assertNull(Euros.parse("-"))
        assertNull(Euros.parse("keine Gebühren"))
        assertNull(Euros.parse("1,50 USD"))
        assertNull(Euros.parse("1,234.56,7"))
    }

    // Amounts from paper's charges

    @Test
    fun takesTheAmountsOfPapersCharges() {
        assertEquals(Euros(150), Euros.of(1.5))
        assertEquals(Euros(200), Euros.of(2.0))
        assertEquals(Euros(30), Euros.of(0.1 + 0.2))
        assertEquals(Euros(0), Euros.of(0.0))
        assertEquals(Euros(0), Euros.of(Double.NaN))
    }

    // Formatting

    @Test
    fun formatsGermanAmounts() {
        assertEquals("1,50 €", Euros(150).format(Locale.GERMANY).withPlainSpaces())
        assertEquals("1.234,56 €", Euros(123456).format(Locale.GERMANY).withPlainSpaces())
        assertEquals("0,40 €", Euros(40).format(Locale.GERMAN).withPlainSpaces())
    }

    @Test
    fun formatsEnglishAmounts() {
        assertEquals("€1.50", Euros(150).format(Locale.UK))
        assertEquals("€1,234.56", Euros(123456).format(Locale.US))
        assertEquals("€0.40", Euros(40).format(Locale.ENGLISH))
    }

    @Test
    fun readsWhatItFormats() {
        for (locale in listOf(Locale.GERMANY, Locale.UK)) {
            assertEquals(Euros(123456), Euros.parse(Euros(123456).format(locale)))
        }
    }

    // Charges

    @Test
    fun theSumOfChargesIsWhatIsOwed() {
        val charges = listOf(charge(Euros(230)), charge(Euros(420)), charge(Euros(80)))

        assertEquals(Euros(730), charges.sum)
    }

    @Test
    fun settledChargesHaveNoSum() {
        assertNull(listOf(charge(Euros.ZERO), charge(Euros.ZERO)).sum)
        assertNull(emptyList<Charge>().sum)
    }

    @Test
    fun aChargeWithNothingOwedIsSettled() {
        assertTrue(charge(Euros.ZERO).isSettled)
        assertFalse(charge(Euros(1)).isSettled)
    }

    private fun charge(amount: Euros) =
        Charge(reason = "Versäumnisgebühren", item = "", date = null, amount = amount)

    /** German amounts have a no-break space before the euro sign */
    private fun String.withPlainSpaces() = replace(' ', ' ').replace(' ', ' ')
}
