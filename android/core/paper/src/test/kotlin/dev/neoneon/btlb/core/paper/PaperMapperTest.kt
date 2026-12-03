package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.paper.Api
import dev.neoneon.paper.DataEntry
import dev.neoneon.paper.ItemAvailability
import dev.neoneon.paper.Loans
import dev.neoneon.paper.SearchResultDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import dev.neoneon.paper.Account as PaperAccount
import dev.neoneon.paper.Balance as PaperBalance
import dev.neoneon.paper.Charge as PaperCharge
import dev.neoneon.paper.Library as PaperLibrary
import dev.neoneon.paper.Loan as PaperLoan

/** Maps records built in the test; no libpaper is loaded. */
class PaperMapperTest {

    @Test
    fun mapsALibrary() {
        val library = PaperLibrary(
            identifier = "HAMBURGPUBLIC",
            name = "Hamburg",
            subtitle = "Bücherhallen Hamburg",
            api = Api.HamburgPublic,
            searchApi = null,
            enabledForSearch = true,
            enabledForLogin = false,
        )

        assertEquals(
            Library(
                identifier = "HAMBURGPUBLIC",
                name = "Hamburg",
                subtitle = "Bücherhallen Hamburg",
                enabledForLogin = false,
                enabledForSearch = true,
            ),
            library.toModel(),
        )
    }

    @Test
    fun mapsAnAccountWithItsLoans() {
        val account = paperAccount(
            loans = listOf(
                paperLoan(title = "Effi Briest", dateDue = "03.11.2026"),
                paperLoan(title = "Der Process", dateDue = "17.11.2026"),
            ),
        )

        val expected = Account(
            accountId = "A123",
            name = "Erika Mustermann",
            loans = listOf(
                loan(title = "Effi Briest", dueDate = LocalDate.of(2026, 11, 3)),
                loan(title = "Der Process", dueDate = LocalDate.of(2026, 11, 17)),
            ),
        )
        assertEquals(expected, account.toModel())
    }

    @Test
    fun mapsTheFieldsOfALoan() {
        val paperLoan = PaperLoan(
            title = "Faust",
            author = "Johann Wolfgang von Goethe",
            canRenew = false,
            renewalToken = "token",
            renewalsCount = 2u,
            dateDue = "01.12.2026",
            borrowedAt = "03.11.2026",
            itemNumber = "M12345",
            lockedByPreorder = true,
            details = emptyDetails(),
            searchResultDetailUrl = null,
        )

        assertEquals(
            Loan(
                title = "Faust",
                author = "Johann Wolfgang von Goethe",
                barcode = "M12345",
                dueDate = LocalDate.of(2026, 12, 1),
                canRenew = false,
                renewalsCount = 2,
                renewalToken = "token",
                lockedByPreorder = true,
            ),
            paperLoan.toModel(),
        )
    }

    @Test
    fun aLoanWithoutAReadableDueDateHasNoDueDate() {
        assertNull(paperLoan(dateDue = "").toModel().dueDate)
        assertNull(paperLoan(dateDue = "unknown").toModel().dueDate)
    }

    @Test
    fun mapsTheDetailsOfALoan() {
        val details = emptyDetails().copy(
            smallImageUrl = "https://example.org/cover.jpg",
            signature = "DE 5 FON",
            dataEntries = listOf(
                DataEntry(label = "Medienart", value = "Buch"),
                DataEntry(label = "Standort", value = "Erwachsenenbibliothek"),
            ),
        )

        val loan = paperLoan(dateDue = "03.11.2026").copy(details = details).toModel()

        assertEquals("DE 5 FON", loan.shelfMark)
        assertEquals("https://example.org/cover.jpg", loan.coverUrl)
        assertNull(loan.volume)
        assertEquals(
            listOf(
                LoanInfo(label = "Medienart", value = "Buch"),
                LoanInfo(label = "Standort", value = "Erwachsenenbibliothek"),
            ),
            loan.extraInfo,
        )
        assertEquals(0L, loan.id)
    }

    @Test
    fun blankDetailsAreLeftOut() {
        val details = emptyDetails().copy(smallImageUrl = " ", signature = "")

        val loan = paperLoan(dateDue = "03.11.2026").copy(details = details).toModel()

        assertNull(loan.shelfMark)
        assertNull(loan.coverUrl)
        assertEquals(emptyList<LoanInfo>(), loan.extraInfo)
    }

    @Test
    fun mapsARenewedLoan() {
        val renewed = paperLoan(dateDue = "01.12.2026").copy(renewalsCount = 3u, canRenew = false)

        assertEquals(
            RenewedLoan(dueDate = LocalDate.of(2026, 12, 1), renewalsCount = 3, canRenew = false),
            renewed.toRenewedLoan(),
        )
    }

    @Test
    fun aRenewedLoanWithoutAReadableDueDateHasNoDueDate() {
        assertNull(paperLoan(dateDue = "").toRenewedLoan().dueDate)
    }

    // Charges, with the values of paper's fixtures

    @Test
    fun mapsTheBalanceOfAPaiaAccount() {
        // paper's fees/fees.json: charged at 2025-05-02T00:44:10+02:00, the day before in UTC
        val charge = PaperCharge(
            timestamp = 1746139450,
            amountOwed = 1.0,
            amountPayed = 0.0,
            reason = "Mahngebuehr",
            item = "Drittes Beispiel : Aufzeichnungen / Mustermann, Max *1894-1963* (Oktober 2024)",
            source = "",
        )
        val account = paperAccount(
            loans = emptyList(),
            balance = PaperBalance(total = "1.00 EUR", charges = listOf(charge)),
        )

        val expected = Balance(
            total = Euros(100),
            charges = listOf(
                Charge(
                    reason = "Mahngebuehr",
                    item = "Drittes Beispiel : Aufzeichnungen / Mustermann, Max *1894-1963* " +
                        "(Oktober 2024)",
                    date = LocalDate.of(2025, 5, 2),
                    amount = Euros(100),
                ),
            ),
        )
        assertEquals(expected, account.toModel().balance)
    }

    @Test
    fun mapsTheBalanceOfAHamburgAccount() {
        // paper's hamburg_public/account/balance_owed.html: midnight UTC of 27 August 2024
        val charge = PaperCharge(
            timestamp = 1724716800,
            amountOwed = 2.0,
            amountPayed = 0.0,
            reason = "Vormerkgebühr",
            item = "Clark, Polly / Tiger",
            source = "",
        )

        val balance = PaperBalance(total = "-2,00 €", charges = listOf(charge)).toModel()

        assertEquals(Euros(-200), balance.total)
        assertEquals(
            Charge(
                reason = "Vormerkgebühr",
                item = "Clark, Polly / Tiger",
                date = LocalDate.of(2024, 8, 27),
                amount = Euros(200),
            ),
            balance.charges.single(),
        )
    }

    @Test
    fun aSettledChargeOwesNothing() {
        val charge = paperCharge(amountOwed = 0.0, amountPayed = 1.0).toModel()

        assertEquals(Euros.ZERO, charge.amount)
        assertTrue(charge.isSettled)
    }

    @Test
    fun amountsAreRoundedToCents() {
        assertEquals(Euros(30), paperCharge(amountOwed = 0.1 + 0.2).toModel().amount)
        assertEquals(Euros(150), paperCharge(amountOwed = 1.5).toModel().amount)
    }

    @Test
    fun aChargeWithoutTimestampHasNoDate() {
        assertNull(paperCharge(timestamp = 0).toModel().date)
        assertNull(paperCharge(timestamp = Long.MAX_VALUE).toModel().date)
    }

    @Test
    fun reasonsAndItemsAreTrimmed() {
        val charge = paperCharge(reason = " Säumnisgebühr\n", item = " Effi Briest ").toModel()

        assertEquals("Säumnisgebühr", charge.reason)
        assertEquals("Effi Briest", charge.item)
    }

    @Test
    fun aTotalThatCantBeReadIsNoTotal() {
        assertNull(PaperBalance(total = "", charges = emptyList()).toModel().total)
    }

    @Test
    fun anAccountWithoutBalanceHasNone() {
        assertNull(paperAccount(loans = emptyList()).toModel().balance)
    }

    private fun paperCharge(
        timestamp: Long = 1724716800,
        amountOwed: Double = 2.0,
        amountPayed: Double = 0.0,
        reason: String = "Vormerkgebühr",
        item: String = "Clark, Polly / Tiger",
    ) = PaperCharge(
        timestamp = timestamp,
        amountOwed = amountOwed,
        amountPayed = amountPayed,
        reason = reason,
        item = item,
        source = "",
    )

    private fun paperAccount(loans: List<PaperLoan>, balance: PaperBalance? = null) = PaperAccount(
        accountId = "A123",
        name = "Erika Mustermann",
        address = "",
        phone = "",
        email = "",
        chargeInfo = emptyMap(),
        loans = Loans(loans = loans),
        balance = balance,
        notifications = emptyList(),
    )

    private fun paperLoan(title: String = "Effi Briest", dateDue: String) = PaperLoan(
        title = title,
        author = "Author",
        canRenew = true,
        renewalToken = null,
        renewalsCount = 0u,
        dateDue = dateDue,
        borrowedAt = "",
        itemNumber = "B-$title",
        lockedByPreorder = false,
        details = emptyDetails(),
        searchResultDetailUrl = null,
    )

    private fun loan(title: String, dueDate: LocalDate) = Loan(
        title = title,
        author = "Author",
        barcode = "B-$title",
        dueDate = dueDate,
        canRenew = true,
        renewalsCount = 0,
        renewalToken = null,
        lockedByPreorder = false,
    )

    private fun emptyDetails() = SearchResultDetail(
        mediumTitle = null,
        mediumAuthor = null,
        fullTitle = null,
        smallImageUrl = null,
        signature = null,
        dataEntries = emptyList(),
        hint = null,
        availability = ItemAvailability(availabilities = emptyList()),
    )
}
