package dev.neoneon.btlb.core.data.demo

import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.LoanInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The cases of `DemoAccountTests.swift` in the iOS `LibraryCore` package. */
class DemoAccountTest {

    private val today: LocalDate = LocalDate.of(2026, 11, 3)

    // Credentials

    @Test
    fun matchesTheDemoCredentials() {
        assertTrue(DemoAccount.matches(username = "demo", password = "demo"))
        assertTrue(DemoAccount.matches(Credentials(username = "demo", password = "demo")))
    }

    @Test
    fun doesNotMatchAnotherPassword() {
        assertFalse(DemoAccount.matches(username = "demo", password = "secret"))
    }

    @Test
    fun doesNotMatchAnotherUsername() {
        assertFalse(DemoAccount.matches(username = "123456789", password = "demo"))
    }

    @Test
    fun matchingIsCaseSensitive() {
        assertFalse(DemoAccount.matches(username = "Demo", password = "demo"))
        assertFalse(DemoAccount.matches(username = "demo", password = "DEMO"))
    }

    @Test
    fun doesNotMatchMissingCredentials() {
        assertFalse(DemoAccount.matches(username = null, password = null))
        assertFalse(DemoAccount.matches(username = "demo", password = null))
        assertFalse(DemoAccount.matches(username = null, password = "demo"))
    }

    // Content

    @Test
    fun dueDatesAreRelativeToToday() {
        val dueDates = DemoAccount.account(today).loans.map { it.dueDate }

        // 05.11.2026, 12.11.2026, 03.11.2026, 24.11.2026, 31.10.2026 on iOS
        val expected = listOf(
            LocalDate.of(2026, 11, 5),
            LocalDate.of(2026, 11, 12),
            LocalDate.of(2026, 11, 3),
            LocalDate.of(2026, 11, 24),
            LocalDate.of(2026, 10, 31),
        )
        assertEquals(expected, dueDates)
    }

    @Test
    fun barcodesAreUniqueDemoBarcodes() {
        val barcodes = DemoAccount.account(today).loans.map { it.barcode }

        assertEquals(barcodes.size, barcodes.toSet().size)
        assertTrue(barcodes.all { it.startsWith(DemoAccount.BARCODE_PREFIX) })
        assertEquals("DEMO-0001", barcodes.first())
    }

    @Test
    fun hasRenewableAndNonRenewableLoans() {
        val loans = DemoAccount.account(today).loans

        assertTrue(loans.any { it.canRenew && it.renewalToken != null })
        assertTrue(loans.any { !it.canRenew })
        assertTrue(loans.any { it.lockedByPreorder })
    }

    @Test
    fun loansHaveTheDetailsOfTheIosDemoLoans() {
        val loan = DemoAccount.account(today).loans.first()

        assertEquals("DE 5 KAF", loan.shelfMark)
        assertNull(loan.coverUrl)
        assertEquals(
            listOf(
                LoanInfo(label = "Verfasser", value = "Franz Kafka"),
                LoanInfo(label = "Medienart", value = "Buch"),
                LoanInfo(label = "Standort", value = "Erwachsenenbibliothek"),
                LoanInfo(label = "Signatur", value = "DE 5 KAF"),
            ),
            loan.extraInfo,
        )
    }

    @Test
    fun hasTheChargeOfTheIosDemoAccount() {
        val balance = DemoAccount.account(today).balance

        // InternalBalance(total: "1,50 €", charges: [...]) on iOS, charged at the start of today
        assertEquals(Euros.parse("1,50 €"), balance?.total)
        assertEquals(
            listOf(
                Charge(
                    reason = "Säumnisgebühr",
                    item = "Kinder- und Hausmärchen",
                    date = today,
                    amount = Euros(150),
                ),
            ),
            balance?.charges,
        )
    }

    @Test
    fun theChargeIsForTheOverdueLoan() {
        val account = DemoAccount.account(today)
        val overdue = account.loans.single { it.dueDate!!.isBefore(today) }

        assertEquals(overdue.title, account.balance?.charges?.single()?.item)
    }

    @Test
    fun isTheDemoAccount() {
        val account = DemoAccount.account(today)

        assertEquals("demo", account.accountId)
        assertEquals("Demo", account.name)
        assertEquals(5, account.loans.size)
    }
}
