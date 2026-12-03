package dev.neoneon.btlb.core.data.database

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.LoanInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** The extra information of loans as stored in the database, on Robolectric for org.json. */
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
}
