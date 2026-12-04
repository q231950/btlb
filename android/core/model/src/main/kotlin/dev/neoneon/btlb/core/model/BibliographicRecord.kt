package dev.neoneon.btlb.core.model

/**
 * The bibliographic data of a bookmark or a search result in the shape that reference managers
 * like Zotero expect: the port of `BibliographicRecord.swift`, so both apps write the same files
 * (ADR 0016).
 */
data class BibliographicRecord(
    val title: String? = null,
    val creators: List<Creator> = emptyList(),
    val publisher: String? = null,
    val place: String? = null,
    /** The year of the publication, for example "2024" */
    val date: String? = null,
    val isbn: String? = null,
    val doi: String? = null,
    val language: String? = null,
    val numberOfPages: String? = null,
    val edition: String? = null,
    val series: String? = null,
    val seriesNumber: String? = null,
    val tags: List<String> = emptyList(),
    val callNumber: String? = null,
    val url: String? = null,
    val abstract: String? = null,
    /** The name of the library whose catalogue the record is from */
    val libraryCatalog: String? = null,
    /** Everything that has no field of its own, one "Label: value" per line */
    val extra: String? = null,
) {

    data class Creator(
        val role: Role,
        /** The family name or, for names without a given name like "Janosch", the whole name */
        val lastName: String,
        val firstName: String? = null,
    ) {

        enum class Role { AUTHOR, EDITOR, TRANSLATOR, CONTRIBUTOR }
    }
}
