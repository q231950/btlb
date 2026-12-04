package dev.neoneon.btlb.core.model

/**
 * Formats [BibliographicRecord]s as text and Markdown: the port of `BibliographyFormatter.swift`
 * (ADR 0016), which writes the same text.
 */
object BibliographyFormatter {

    /**
     * The parts of a record's reference, which each text format lays out in its own way
     *
     * @property lines the creators, the publication, the identifiers and the library, one per line
     */
    data class Entry(
        val title: String?,
        val lines: List<String>,
        val url: String?,
    )

    fun entry(record: BibliographicRecord): Entry {
        val creators = record.creators.joinToString("; ") { creator ->
            listOfNotNull(creator.firstName, creator.lastName).joinToString(" ")
        }

        val placeAndPublisher = joined(listOf(record.place, record.publisher), ": ")
        val publication = joined(
            listOf(record.edition, joined(listOf(placeAndPublisher, record.date), ", ")),
            ". ",
        )

        val lines = listOf(
            creators,
            publication,
            record.isbn?.let { "ISBN $it" },
            record.doi?.let { "DOI $it" },
            joined(listOf(record.libraryCatalog, record.callNumber), ", "),
        )

        return Entry(
            title = record.title,
            lines = lines.filterNotNull().filter { it.isNotEmpty() },
            url = record.url,
        )
    }

    /** The references as plain text, separated by an empty line */
    fun plainText(records: List<BibliographicRecord>): String =
        records
            .map { record ->
                val entry = entry(record)

                (listOf(entry.title) + entry.lines + listOf(entry.url))
                    .filterNotNull()
                    .joinToString("\n")
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")

    /** The references as Markdown, each one under a heading with its title */
    fun markdown(records: List<BibliographicRecord>): String =
        records
            .map { record ->
                val entry = entry(record)

                val lines = entry.lines.map(::escapedMarkdown).toMutableList()
                entry.url?.let { lines += "<$it>" }

                // two trailing spaces break a line
                val body = lines.joinToString("  \n")
                val heading = entry.title?.let { "## ${escapedMarkdown(it)}" }

                listOfNotNull(heading, body.takeIf { it.isNotEmpty() }).joinToString("\n\n")
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")

    private fun joined(parts: List<String?>, separator: String): String? {
        val present = parts.filterNotNull().filter { it.isNotEmpty() }

        return if (present.isEmpty()) null else present.joinToString(separator)
    }

    private const val MARKUP = "\\`*_[]<>#|"

    /** Escapes the characters that Markdown reads as markup */
    internal fun escapedMarkdown(text: String): String = buildString {
        for (character in text) {
            if (character in MARKUP) append('\\')
            append(character)
        }
    }
}
