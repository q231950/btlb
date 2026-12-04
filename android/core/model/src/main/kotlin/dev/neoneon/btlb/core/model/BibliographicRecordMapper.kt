package dev.neoneon.btlb.core.model

/**
 * Creates a [BibliographicRecord] from the labelled values that the library catalogues show for a
 * title: the port of `BibliographicRecordMapper.swift` (ADR 0016), with the same rules, so both
 * apps make the same record from the same entries.
 *
 * The labels and the shape of the values differ per catalogue:
 * - OPAC (most libraries): "Person/en:", "Veröffentlichungsangabe:", "Sprache/n:", ...
 * - K10plus (Staatsbibliothek zu Berlin): "Verfasser", "Weitere Personen", "Veröffentlicht", ...
 * - Bücherhallen Hamburg: "Person(en):", "Erschienen:", "ISBN/Preis:", ...
 * - bookmarks of older versions: "data personen", "data erschienen", "data isbn-ean", ...
 */
object BibliographicRecordMapper {

    /**
     * @param fields the labelled values of the title in the order the catalogue shows them
     * @param title used when no field holds a title
     * @param author used when no field holds a person, for example "Sinno, Neige"
     * @param isbn used when no field holds an ISBN, ignored unless it looks like an ISBN
     * @param callNumber used when no field holds a call number
     * @param libraryCatalog the name of the library whose catalogue the title is from
     */
    fun record(
        fields: List<CatalogEntry>,
        title: String? = null,
        author: String? = null,
        isbn: String? = null,
        callNumber: String? = null,
        libraryCatalog: String? = null,
    ): BibliographicRecord {
        var recordTitle: String? = null
        val creators = mutableListOf<BibliographicRecord.Creator>()
        var publisher: String? = null
        var place: String? = null
        var date: String? = null
        var recordIsbn: String? = null
        var doi: String? = null
        var language: String? = null
        var numberOfPages: String? = null
        var edition: String? = null
        var series: String? = null
        var seriesNumber: String? = null
        val tags = mutableListOf<String>()
        var recordCallNumber: String? = null
        var url: String? = null
        var abstract: String? = null
        val extra = mutableListOf<String>()
        var fullTextUrl: String? = null

        for (field in fields) {
            val label = normalized(field.label)
            val value = field.value.trim()

            if (value.isEmpty() || label.isEmpty() || label in IGNORED_LABELS) continue

            when (label) {
                "titel", "titel-lang", "title" -> recordTitle = recordTitle ?: parseTitle(value)
                "verfasser", "main author", "author" ->
                    creators += parseCreators(value, BibliographicRecord.Creator.Role.AUTHOR)
                "weitere personen", "other authors" ->
                    creators += parseCreators(value, BibliographicRecord.Creator.Role.CONTRIBUTOR)
                "person/en", "person(en)", "personen" ->
                    creators += parseCreators(value, BibliographicRecord.Creator.Role.AUTHOR)
                "veröffentlichungsangabe", "veröffentlicht", "erschienen", "published" -> {
                    if (publisher != null || place != null || date != null) {
                        extra += extraLine(field.label, value)
                    } else {
                        val publication = parsePublication(value)
                        place = publication.place
                        publisher = publication.publisher
                        date = publication.date
                    }
                }
                "isbn", "isbn/preis", "isbn-ean" -> {
                    val found = parseIsbn(value)
                    if (found != null && recordIsbn == null) {
                        recordIsbn = found
                    } else {
                        extra += extraLine(field.label, value)
                    }
                }
                "sprache", "sprache/n", "language" -> language = language ?: parseLanguage(value)
                "umfang" -> {
                    val pages = parsePages(value)
                    if (pages != null && numberOfPages == null) {
                        numberOfPages = pages
                    } else {
                        extra += extraLine(field.label, value)
                    }
                }
                "ausgabe", "edition" -> edition = edition ?: value
                "schriftenreihe", "reihe", "series" -> {
                    if (series != null) {
                        extra += extraLine(field.label, value)
                    } else {
                        val parsed = parseSeries(value)
                        series = parsed.title
                        seriesNumber = parsed.number
                    }
                }
                "schlagwörter", "schlagwoerter" ->
                    for (tag in parseTags(value)) {
                        if (tag !in tags) tags += tag
                    }
                "signatur", "call number" -> recordCallNumber = recordCallNumber ?: value
                "inhalt", "summary" -> abstract = abstract ?: value
                "katalog" -> url = value
                "volltext" -> fullTextUrl = fullTextUrl ?: value
                "doi" -> doi = doi ?: parseDoi(value)
                "identifier" ->
                    if (value.uppercase().startsWith("DOI")) {
                        doi = doi ?: parseDoi(value)
                    } else {
                        extra += extraLine(field.label, value)
                    }
                else -> extra += extraLine(field.label, value)
            }
        }

        val trimmedAuthor = author.trimmedOrNull()
        val finalCreators = if (creators.isEmpty() && trimmedAuthor != null) {
            parseCreators(trimmedAuthor, BibliographicRecord.Creator.Role.AUTHOR)
        } else {
            creators
        }

        return BibliographicRecord(
            title = recordTitle ?: title.trimmedOrNull(),
            creators = finalCreators,
            publisher = publisher,
            place = place,
            date = date,
            isbn = recordIsbn ?: isbn?.let { parseIsbn(it) },
            doi = doi,
            language = language,
            numberOfPages = numberOfPages,
            edition = edition,
            series = series,
            seriesNumber = seriesNumber,
            tags = tags,
            callNumber = recordCallNumber ?: callNumber.trimmedOrNull(),
            url = url ?: fullTextUrl,
            abstract = abstract,
            libraryCatalog = libraryCatalog.trimmedOrNull(),
            extra = extra.takeIf { it.isNotEmpty() }?.joinToString("\n"),
        )
    }

    // Labels

    /** Labels whose values are of no use in a reference manager, like the location of a copy */
    private val IGNORED_LABELS = setOf(
        "standort",
        "literaturverwaltung",
        "mehr zum titel",
        "link(s)",
        "links",
        "format",
        "anschaffungsvorschlag",
    )

    /** "Person/en:" becomes "person/en", "data erschienen" becomes "erschienen" */
    private fun normalized(label: String): String {
        var result = label.trim().lowercase()

        if (result.startsWith("data ")) {
            result = result.removePrefix("data ")
        }
        while (result.endsWith(":")) {
            result = result.dropLast(1)
        }

        return result.trim()
    }

    /** "Art des Inhalts:" and "Biografie" become "Art des Inhalts: Biografie" */
    private fun extraLine(label: String, value: String): String {
        var result = label.trim()

        if (result.lowercase().startsWith("data ")) {
            result = result.drop("data ".length)
            result = result.take(1).uppercase() + result.drop(1)
        }
        while (result.endsWith(":")) {
            result = result.dropLast(1)
        }

        return "$result: ${value.replace("\n", " ")}"
    }

    // Values

    /**
     * The title without the statement of responsibility, "Trauriger Tiger / Neige Sinno ; aus dem
     * Französischen von ..." becomes "Trauriger Tiger"
     */
    private fun parseTitle(value: String): String? = value.substringBefore(" / ").trimmedOrNull()

    /**
     * The persons of values like
     * - "Aladjidi, Virginie [Verfasser*in] ; Tchoukriel, Emmanuelle [Illustration]"
     * - "Sinno, Neige *1977-* [VerfasserIn]Meßner, Michaela *1962-* [ÜbersetzerIn]"
     * - "Sinno, Neige; Meßner, Michaela"
     * - "Sinno, Neige (VerfasserIn)"
     *
     * @param defaultRole the role of persons whose value names none
     */
    private fun parseCreators(
        value: String,
        defaultRole: BibliographicRecord.Creator.Role,
    ): List<BibliographicRecord.Creator> {
        // the OPAC separates some persons by a line break only, which the scraper drops
        val separated = PERSON_WITHOUT_SEPARATOR.replace(value, ";")

        return separated.split(";").mapNotNull { creator(it, defaultRole) }
    }

    private val PERSON_WITHOUT_SEPARATOR = Regex("""(?<=[\]\)])(?=\p{L})""")
    private val ROLE = Regex("""[\[\(]([^\]\)]*)[\]\)]""")
    private val ROLE_WITH_SPACE = Regex("""\s*[\[\(][^\]\)]*[\]\)]""")
    private val LIFE_DATES = Regex("""\s*\*[^*]*\*""")

    private fun creator(
        value: String,
        defaultRole: BibliographicRecord.Creator.Role,
    ): BibliographicRecord.Creator? {
        val roles = ROLE.findAll(value).map { it.groupValues[1].lowercase() }.toList()
        val name = value
            // roles, "[VerfasserIn]"
            .replace(ROLE_WITH_SPACE, "")
            // life dates, "*1977-*"
            .replace(LIFE_DATES, "")
            .trim()

        if (name.isEmpty()) return null

        val role = roles.firstNotNullOfOrNull { roleNamed(it) }
            ?: if (roles.isEmpty()) defaultRole else BibliographicRecord.Creator.Role.CONTRIBUTOR

        val comma = name.indexOf(',')
        if (comma < 0) return BibliographicRecord.Creator(role, lastName = name)

        val lastName = name.substring(0, comma).trim()
        val firstName = name.substring(comma + 1).trim()

        if (lastName.isEmpty()) {
            return if (firstName.isEmpty()) null else BibliographicRecord.Creator(role, lastName = firstName)
        }

        return BibliographicRecord.Creator(role, lastName, firstName.ifEmpty { null })
    }

    /** The role of "[VerfasserIn]", "[Verfasser*in]", "[Herausgeber]", "[Übersetzung]", ... */
    private fun roleNamed(name: String): BibliographicRecord.Creator.Role? = when {
        name.startsWith("verfasser") || name.startsWith("autor") || name.startsWith("author") ->
            BibliographicRecord.Creator.Role.AUTHOR
        name.startsWith("herausgeber") || name.startsWith("hrsg") || name.startsWith("editor") ->
            BibliographicRecord.Creator.Role.EDITOR
        name.startsWith("übersetz") || name.startsWith("uebersetz") || name.startsWith("translat") ->
            BibliographicRecord.Creator.Role.TRANSLATOR
        else -> null
    }

    private data class Publication(val place: String?, val publisher: String?, val date: String?)

    private val FOUR_DIGITS = Regex("""(\d{4})""")
    private val YEAR = Regex("""(?<!\d)(\d{4})(?!\d)""")
    private val TRAILING_YEAR = Regex("""[\[\(©\s]*(?<!\d)\d{4}(?!\d)[\]\)\?]*\s*$""")

    /**
     * Place, publisher and year of values like
     * - "München : dtv, 2024"
     * - "London ; New York : Verso, 2024"
     * - "Köln : Böhlau, [2024]"
     * - "Rheinbreitbach, Deutschland : Ullmann Medien GmbH, 2022?"
     */
    private fun parsePublication(value: String): Publication {
        var placeAndPublisher = value
        var date: String? = null

        val comma = value.lastIndexOf(',')
        val yearAfterComma = if (comma >= 0) {
            // the year follows the last comma
            FOUR_DIGITS.find(value.substring(comma + 1))?.groupValues?.get(1)
        } else {
            null
        }
        if (yearAfterComma != null) {
            date = yearAfterComma
            placeAndPublisher = value.substring(0, comma)
        } else {
            val year = YEAR.find(value)?.groupValues?.get(1)
            if (year != null) {
                date = year
                placeAndPublisher = value.replace(TRAILING_YEAR, "")
            }
        }

        val colon = placeAndPublisher.indexOf(" : ")
        if (colon < 0) return Publication(null, placeAndPublisher.trimmedOrNull(), date)

        var place = placeAndPublisher.substring(0, colon).trimmedOrNull()
        val publisher = placeAndPublisher.substring(colon + " : ".length).trimmedOrNull()

        // "[Erscheinungsort nicht ermittelbar]"
        val unknownPlace = place?.lowercase()
        if (unknownPlace != null && (unknownPlace.contains("nicht ermittelbar") || unknownPlace.contains("s.l."))) {
            place = null
        }

        return Publication(place, publisher, date)
    }

    private val ISBN = Regex(
        """(?<![\d-])(97[89]-\d{1,5}-\d{1,7}-\d{1,6}-\d|97[89]\d{10}|\d{1,5}-\d{1,7}-\d{1,6}-[\dXx]|\d{9}[\dXx])""",
    )

    /**
     * The first ISBN of values like
     * - "9783423284226"
     * - "978-3-423-28422-6 EUR 24.00 (DE), EUR 24.70 (AT)"
     * - "978-3-412-52572-9978-3-412-52572-9 digitalWeitere Ausgaben: ..."
     * - "3-219-12027-X"
     */
    private fun parseIsbn(value: String): String? =
        ISBN.findAll(value)
            .map { it.groupValues[1] }
            .firstOrNull { candidate ->
                val digits = candidate.count { it != '-' }
                digits == 10 || digits == 13
            }

    /** "Deutsch (Sprache des Originals: Franzoesisch)" becomes "Deutsch" */
    private fun parseLanguage(value: String): String? = value.substringBefore(" (").trimmedOrNull()

    private val PAGES = Regex(
        """(\d+)\s*(?:ungezählte\s+|unnumbered\s+)?(?:Seiten|Seite|pages|page|S\.|p\.)""",
    )

    /**
     * The number of pages of values like
     * - "299 Seiten : Illustrationen"
     * - "vi, 371 pages"
     * - "1 Online-Ressource (307 Seiten) : Illustrationen"
     * - "23 ungezählte Seiten : Illustrationen ; 28 cm"
     */
    private fun parsePages(value: String): String? = PAGES.find(value)?.groupValues?.get(1)

    private data class Series(val title: String?, val number: String?)

    /** "Tiere in der Geschichte | Animals in History ; Band 2" becomes the title and "Band 2" */
    private fun parseSeries(value: String): Series {
        val separator = value.lastIndexOf(" ; ")
        if (separator < 0) return Series(value.trimmedOrNull(), null)

        return Series(
            value.substring(0, separator).trimmedOrNull(),
            value.substring(separator + " ; ".length).trimmedOrNull(),
        )
    }

    private val NOT_PART_OF_A_DATE = Regex("""[\d\s.-]""")

    /**
     * The keywords of values like
     * - "Fossil ; Reptilien ; Vor- und Frühgeschichte"
     * - "*Tiere / Vektor, Epidemiologie / Zoonose*Geschichte der Medizin ; Zoonosen"
     */
    private fun parseTags(value: String): List<String> {
        val tags = mutableListOf<String>()

        for (part in value.replace(" / ", ";").split(';', '*')) {
            val tag = part.trim()

            // life dates of persons stand between asterisks as well, "*Foot, Paul *1937-2004* / ..."
            val isDate = tag.replace(NOT_PART_OF_A_DATE, "").isEmpty()

            if (tag.isNotEmpty() && !isDate && tag !in tags) {
                tags += tag
            }
        }

        return tags
    }

    private val DOI = Regex("""(10\.\d{4,9}/\S+)""")

    /** "https://doi.org/10.7788/9783412525729" and "DOI: 10.7788/9783412525729" become "10.7788/9783412525729" */
    private fun parseDoi(value: String): String? = DOI.find(value)?.groupValues?.get(1)

    private fun String?.trimmedOrNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * The record of a bookmark to export it, as iOS's `Bookmark.bibliographicRecord(libraryName:)`
 * makes it: the bookmark's information as fields, with its title, author, ISBN and shelf mark as
 * fallbacks.
 *
 * @param libraryName the name of the bookmark's library, the catalogue the record is from
 */
fun Bookmark.toBibliographicRecord(libraryName: String? = null): BibliographicRecord =
    BibliographicRecordMapper.record(
        fields = infos,
        title = title,
        author = author,
        isbn = isbn,
        callNumber = shelfMark,
        libraryCatalog = libraryName,
    )

/**
 * The record of a search result to export it, as iOS's `SearchResultInfoViewModel.bibliographicRecord`
 * makes it: the catalogue's entries as fields, with the result's title and number (as an ISBN, if it
 * looks like one) as fallbacks.
 *
 * @param libraryName the name of the library the result was found in
 */
fun SearchResultDetail.toBibliographicRecord(
    result: SearchResult,
    libraryName: String?,
): BibliographicRecord = BibliographicRecordMapper.record(
    fields = entries,
    title = result.title,
    isbn = result.number,
    libraryCatalog = libraryName,
)
