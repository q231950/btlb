package dev.neoneon.btlb.core.model

import dev.neoneon.btlb.core.model.BibliographicRecord.Creator
import dev.neoneon.btlb.core.model.BibliographicRecord.Creator.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cases of iOS's `RISWriterTests`, ported with the same inputs and the same expected output, so
 * both apps write the same RIS files (ADR 0016).
 */
class RisWriterTest {

    private val book = BibliographicRecord(
        title = "Trauriger Tiger",
        creators = listOf(
            Creator(Role.AUTHOR, lastName = "Sinno", firstName = "Neige"),
            Creator(Role.TRANSLATOR, lastName = "Meßner", firstName = "Michaela"),
            Creator(Role.EDITOR, lastName = "Jaser", firstName = "Christian"),
            Creator(Role.CONTRIBUTOR, lastName = "Janosch"),
        ),
        place = "München",
        publisher = "dtv",
        date = "2024",
        isbn = "978-3-423-28422-6",
        language = "Deutsch",
        numberOfPages = "299",
        edition = "2. Auflage",
        series = "dtv Literatur",
        seriesNumber = "Band 2",
        tags = listOf("Autobiografie", "Missbrauch"),
        callNumber = "10 A 186926",
        url = "https://stabikat.de/Record/1869120094",
        abstract = "Ein Bericht.",
        libraryCatalog = "Staatsbibliothek zu Berlin",
        extra = "Werktitel: Triste tigre\nPPN: 1869120094",
    )

    /** RIS lines end in CR LF */
    private fun ris(lines: List<String>): String = lines.joinToString("") { it + "\r\n" }

    @Test
    fun stringWritesAllFields() {
        val expected = ris(
            listOf(
                "TY  - BOOK",
                "TI  - Trauriger Tiger",
                "AU  - Sinno, Neige",
                "A2  - Jaser, Christian",
                "PY  - 2024",
                "PB  - dtv",
                "CY  - München",
                "SN  - 978-3-423-28422-6",
                "LA  - Deutsch",
                "ET  - 2. Auflage",
                "T2  - dtv Literatur",
                "KW  - Autobiografie",
                "KW  - Missbrauch",
                "AB  - Ein Bericht.",
                "CN  - 10 A 186926",
                "UR  - https://stabikat.de/Record/1869120094",
                "DB  - Staatsbibliothek zu Berlin",
                "N1  - Translator: Meßner, Michaela",
                "N1  - Contributor: Janosch",
                "N1  - Pages: 299",
                "N1  - Series number: Band 2",
                "N1  - Werktitel: Triste tigre",
                "N1  - PPN: 1869120094",
                "ER  - ",
            ),
        )

        assertEquals(expected, RisWriter.string(listOf(book)))
    }

    @Test
    fun stringWritesDoi() {
        val record = BibliographicRecord(title = "A paper", doi = "10.1000/182")

        assertTrue(RisWriter.string(listOf(record)).contains("DO  - 10.1000/182\r\n"))
    }

    @Test
    fun stringWhenNoRecords() {
        assertEquals("", RisWriter.string(emptyList()))
        assertTrue(RisWriter.bytes(emptyList()).isEmpty())
    }

    @Test
    fun stringWhenRecordHasATitleOnly() {
        val record = BibliographicRecord(title = "Neuromancer")

        assertEquals(ris(listOf("TY  - BOOK", "TI  - Neuromancer", "ER  - ")), RisWriter.string(listOf(record)))
    }

    @Test
    fun stringSeparatesRecordsByABlankLineAndClosesEachOne() {
        val first = BibliographicRecord(title = "First")
        val second = BibliographicRecord(title = "Second")

        val string = RisWriter.string(listOf(first, second))

        assertEquals(
            ris(
                listOf(
                    "TY  - BOOK", "TI  - First", "ER  - ",
                    "",
                    "TY  - BOOK", "TI  - Second", "ER  - ",
                ),
            ),
            string,
        )
        assertEquals(3, string.split("ER  - \r\n").size)
    }

    @Test
    fun stringWritesCreatorsAsLastNameCommaFirstName() {
        val record = BibliographicRecord(
            creators = listOf(
                Creator(Role.AUTHOR, lastName = "Foot", firstName = "Paul"),
                Creator(Role.AUTHOR, lastName = "Janosch"),
                Creator(Role.EDITOR, lastName = "Roscher", firstName = "Mieke"),
                Creator(Role.TRANSLATOR, lastName = "Meßner", firstName = "Michaela"),
            ),
        )

        val lines = RisWriter.string(listOf(record)).split("\r\n")

        assertEquals(listOf("AU  - Foot, Paul", "AU  - Janosch"), lines.filter { it.startsWith("AU  - ") })
        assertEquals(listOf("A2  - Roscher, Mieke"), lines.filter { it.startsWith("A2  - ") })
        // translators are not written as creators
        assertEquals(listOf("N1  - Translator: Meßner, Michaela"), lines.filter { it.startsWith("N1  - ") })
    }

    @Test
    fun stringReplacesLineBreaksInValues() {
        val record = BibliographicRecord(
            title = "Two\nlines",
            abstract = "First.\r\n\r\nSecond. Third.\tFourth",
        )

        val string = RisWriter.string(listOf(record))

        assertTrue(string.contains("TI  - Two lines\r\n"))
        assertTrue(string.contains("AB  - First. Second. Third. Fourth\r\n"))
        // every line is a tag line, or the blank line between records
        val tagLine = Regex("^[A-Z][A-Z0-9]  - ")
        for (line in string.split("\r\n").dropLast(1)) {
            assertTrue(line, tagLine.containsMatchIn(line))
        }
    }

    @Test
    fun stringValueCanNotFakeATag() {
        val record = BibliographicRecord(title = "Title\nER  - \nTY  - BOOK")

        val string = RisWriter.string(listOf(record))

        assertEquals(ris(listOf("TY  - BOOK", "TI  - Title ER  - TY  - BOOK", "ER  - ")), string)
        assertEquals(1, string.split("\r\n").count { it.startsWith("ER  - ") })
    }

    @Test
    fun stringSkipsEmptyValues() {
        val record = BibliographicRecord(
            title = "Title",
            publisher = " \n ",
            tags = listOf(""),
            creators = listOf(Creator(Role.AUTHOR, lastName = " ")),
        )

        assertEquals(ris(listOf("TY  - BOOK", "TI  - Title", "ER  - ")), RisWriter.string(listOf(record)))
    }

    @Test
    fun bytesAreUtf8WithoutByteOrderMark() {
        val record = BibliographicRecord(title = "Größe \"Ärger\" – 日本")

        val bytes = RisWriter.bytes(listOf(record))

        assertEquals(RisWriter.string(listOf(record)), String(bytes, Charsets.UTF_8))
        assertFalse(bytes.take(3) == listOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        assertTrue(RisWriter.string(listOf(record)).contains("TI  - Größe \"Ärger\" – 日本"))
    }
}
