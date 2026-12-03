package dev.neoneon.btlb.core.data.database

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.LoanInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Loans and charges as stored in the database, on Robolectric for org.json in the extra information
 * of loans.
 */
@RunWith(AndroidJUnit4::class)
class EntityMappingTest {

    @Test
    fun extraInformationComesBackAsItWasStored() {
        val infos = listOf(
            LoanInfo(label = "Standort", value = "Erwachsenenbibliothek"),
            LoanInfo(label = "Hinweis", value = "Mit \"Beilage\"\nund 2 CDs"),
            LoanInfo(label = "", value = "ohne Bezeichnung"),
        )

        assertEquals(infos, loanInfosFromJson(infos.toJson()))
    }

    @Test
    fun noExtraInformationIsStoredAsNull() {
        assertNull(emptyList<LoanInfo>().toJson())
        assertEquals(emptyList<LoanInfo>(), loanInfosFromJson(null))
    }

    @Test
    fun extraInformationThatCantBeReadIsLeftOut() {
        assertEquals(emptyList<LoanInfo>(), loanInfosFromJson("not json"))
        assertEquals(
            listOf(LoanInfo(label = "Standort", value = "")),
            loanInfosFromJson("""[{"label":"Standort"}, 42]"""),
        )
    }

    @Test
    fun chargesComeBackAsTheyWereStored() {
        val charges = listOf(
            Charge(
                reason = "Säumnisgebühr",
                item = "Kinder- und Hausmärchen",
                date = LocalDate.of(2026, 11, 3),
                amount = Euros(150),
            ),
            Charge(reason = "Vormerkgebühr", item = "", date = null, amount = Euros.ZERO),
            Charge(reason = "Gutschrift", item = "", date = null, amount = Euros(-200)),
        )

        assertEquals(charges, charges.map { it.toEntity(accountId = 1).toModel() })
    }

    @Test
    fun chargesAreStoredInCents() {
        val entity = Charge(reason = "", item = "", date = null, amount = Euros(123456)).toEntity()

        assertEquals(123456L, entity.amountCents)
    }
}
