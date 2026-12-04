package dev.neoneon.btlb.core.model

import dev.neoneon.btlb.core.model.BibliographicRecord.Creator
import dev.neoneon.btlb.core.model.BibliographicRecord.Creator.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cases of iOS's `BibliographyFormatterTests`, ported with the same inputs and the same
 * expected text, so both apps write the same text and Markdown (ADR 0016).
 */
class BibliographyFormatterTest {

    private val book = BibliographicRecord(
        title = "Trauriger Tiger",
        creators = listOf(
            Creator(Role.AUTHOR, lastName = "Sinno", firstName = "Neige"),
            Creator(Role.TRANSLATOR, lastName = "Meßner", firstName = "Michaela"),
        ),
        place = "München",
        publisher = "dtv",
        date = "2024",
        edition = "2. Auflage",
        isbn = "978-3-423-28422-6",
        doi = "10.1000/182",
        callNumber = "10 A 186926",
        url = "https://stabikat.de/Record/1869120094",
        libraryCatalog = "Staatsbibliothek zu Berlin",
        tags = listOf("Autobiografie"),
        extra = "PPN: 1869120094",
    )

    private val titleOnly = BibliographicRecord(title = "Neuromancer")

    // Plain text

    @Test
    fun plainText() {
        assertEquals(
            """
            Trauriger Tiger
            Neige Sinno; Michaela Meßner
            2. Auflage. München: dtv, 2024
            ISBN 978-3-423-28422-6
            DOI 10.1000/182
            Staatsbibliothek zu Berlin, 10 A 186926
            https://stabikat.de/Record/1869120094
            """.trimIndent(),
            BibliographyFormatter.plainText(listOf(book)),
        )
    }

    @Test
    fun plainTextSeparatesRecordsByAnEmptyLine() {
        assertEquals(3, BibliographyFormatter.plainText(listOf(titleOnly, book, titleOnly)).split("\n\n").size)
        assertTrue(BibliographyFormatter.plainText(listOf(titleOnly, book)).startsWith("Neuromancer\n\nTrauriger Tiger\n"))
    }

    @Test
    fun plainTextLeavesOutWhatIsMissing() {
        val record = BibliographicRecord(
            title = "Neuromancer",
            creators = listOf(Creator(Role.AUTHOR, lastName = "Janosch")),
            publisher = "Heyne",
            callNumber = "SF Gib",
        )

        assertEquals("Neuromancer\nJanosch\nHeyne\nSF Gib", BibliographyFormatter.plainText(listOf(record)))
    }

    @Test
    fun plainTextWhenPlaceAndYearOnly() {
        val record = BibliographicRecord(place = "München", date = "1987")

        assertEquals("München, 1987", BibliographyFormatter.plainText(listOf(record)))
    }

    @Test
    fun plainTextWhenNoRecords() {
        assertEquals("", BibliographyFormatter.plainText(emptyList()))
        assertEquals("", BibliographyFormatter.plainText(listOf(BibliographicRecord())))
    }

    // Markdown

    @Test
    fun markdown() {
        assertEquals(
            listOf(
                "## Trauriger Tiger",
                "",
                "Neige Sinno; Michaela Meßner  ",
                "2. Auflage. München: dtv, 2024  ",
                "ISBN 978-3-423-28422-6  ",
                "DOI 10.1000/182  ",
                "Staatsbibliothek zu Berlin, 10 A 186926  ",
                "<https://stabikat.de/Record/1869120094>",
                "",
                "## Neuromancer",
            ).joinToString("\n"),
            BibliographyFormatter.markdown(listOf(book, titleOnly)),
        )
    }

    @Test
    fun markdownEscapesMarkup() {
        val record = BibliographicRecord(
            title = "C# *in* a_nutshell [2nd] <new>",
            publisher = "O`Reilly | Media",
        )

        assertEquals(
            "## C\\# \\*in\\* a\\_nutshell \\[2nd\\] \\<new\\>\n\nO\\`Reilly \\| Media",
            BibliographyFormatter.markdown(listOf(record)),
        )
    }

    @Test
    fun markdownWhenNoTitle() {
        val record = BibliographicRecord(isbn = "9783453313897")

        assertEquals("ISBN 9783453313897", BibliographyFormatter.markdown(listOf(record)))
    }

    @Test
    fun markdownWhenNoRecords() {
        assertEquals("", BibliographyFormatter.markdown(emptyList()))
    }

    // Entry

    @Test
    fun entry() {
        assertEquals(
            BibliographyFormatter.Entry(
                title = "Trauriger Tiger",
                lines = listOf(
                    "Neige Sinno; Michaela Meßner",
                    "2. Auflage. München: dtv, 2024",
                    "ISBN 978-3-423-28422-6",
                    "DOI 10.1000/182",
                    "Staatsbibliothek zu Berlin, 10 A 186926",
                ),
                url = "https://stabikat.de/Record/1869120094",
            ),
            BibliographyFormatter.entry(book),
        )
    }
}
