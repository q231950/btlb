package dev.neoneon.btlb.core.model

import dev.neoneon.btlb.core.model.BibliographicRecord.Creator
import dev.neoneon.btlb.core.model.BibliographicRecord.Creator.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The cases of iOS's `BibliographicRecordMapperTests`, ported with the same inputs and the same
 * expected records, so both apps make the same record from the same entries (ADR 0016).
 */
class BibliographicRecordMapperTest {

    private fun record(
        vararg fields: Pair<String, String>,
        title: String? = null,
        author: String? = null,
        isbn: String? = null,
        callNumber: String? = null,
        libraryCatalog: String? = null,
    ): BibliographicRecord = BibliographicRecordMapper.record(
        fields = fields.map { CatalogEntry(it.first, it.second) },
        title = title,
        author = author,
        isbn = isbn,
        callNumber = callNumber,
        libraryCatalog = libraryCatalog,
    )

    // OPAC

    @Test
    fun recordWhenOpac() {
        val record = record(
            "Titel:" to "Trauriger Tiger / Neige Sinno ; aus dem Französischen von Michaela Meßner",
            "Person/en:" to "Sinno, Neige *1977-* [VerfasserIn]Meßner, Michaela *1962-* [ÜbersetzerIn]",
            "Sprache/n:" to "Deutsch (Sprache des Originals: Franzoesisch)",
            "Veröffentlichungsangabe:" to "München : dtv, 2024",
            "Umfang:" to "299 Seiten : Illustrationen",
            "Art des Inhalts:" to "Erlebnisbericht",
            "Werktitel:" to "Triste tigre",
            "ISBN:" to "978-3-423-28422-6 EUR 24.00 (DE), EUR 24.70 (AT), circa CHF 32.50 (freier Preis)",
            "Mehr zum Titel:" to "InhaltsbeschreibungInhaltsverzeichnis",
            "Signatur:" to "10 A 186926",
            "Standort:" to "Potsdamer Straße",
            "Literaturverwaltung:" to "BIBTEX - ENDNOTE - RIS",
            title = "Trauriger Tiger",
            libraryCatalog = "Staatsbibliothek zu Berlin",
        )

        assertEquals("Trauriger Tiger", record.title)
        assertEquals(
            listOf(
                Creator(Role.AUTHOR, lastName = "Sinno", firstName = "Neige"),
                Creator(Role.TRANSLATOR, lastName = "Meßner", firstName = "Michaela"),
            ),
            record.creators,
        )
        assertEquals("Deutsch", record.language)
        assertEquals("München", record.place)
        assertEquals("dtv", record.publisher)
        assertEquals("2024", record.date)
        assertEquals("299", record.numberOfPages)
        assertEquals("978-3-423-28422-6", record.isbn)
        assertEquals("10 A 186926", record.callNumber)
        assertEquals("Staatsbibliothek zu Berlin", record.libraryCatalog)
        assertEquals("Art des Inhalts: Erlebnisbericht\nWerktitel: Triste tigre", record.extra)
    }

    @Test
    fun recordWhenOpacOnlineResource() {
        val record = record(
            "Titel:" to "Animals and Epidemics : interspecies entanglements in historical perspective / Axel C. Hüntelmann, Christian Jaser (eds.)",
            "Person/en:" to "Hüntelmann, Axel C. *1971-* [HerausgeberIn] ; Jaser, Christian *1975-* [HerausgeberIn]",
            "Veröffentlichungsangabe:" to "Köln : Böhlau, [2024]",
            "Copyright-Datum:" to "© 2024",
            "Umfang:" to "1 Online-Ressource (307 Seiten) : Illustrationen",
            "Schriftenreihe:" to "Tiere in der Geschichte | Animals in History ; Band 2",
            "ISBN:" to "978-3-412-52572-9978-3-412-52572-9 digitalWeitere Ausgaben: 978-3-412-52570-5 (Druckausgabe), 3-412-52570-7 (Druckausgabe)",
            "Identifier:" to "DOI: 10.7788/9783412525729",
            "Schlagwörter:" to "*Tiere / Vektor, Epidemiologie / Zoonose / Epidemie*Geschichte der Medizin ; HISTORY / Social History ; Zoonosen ; Tiere",
            "Volltext:" to "http://erf.sbb.spk-berlin.de/han/1035289881/doi.org/10.7788/9783412525729",
        )

        assertEquals("Animals and Epidemics : interspecies entanglements in historical perspective", record.title)
        assertEquals(
            listOf(
                Creator(Role.EDITOR, lastName = "Hüntelmann", firstName = "Axel C."),
                Creator(Role.EDITOR, lastName = "Jaser", firstName = "Christian"),
            ),
            record.creators,
        )
        assertEquals("Köln", record.place)
        assertEquals("Böhlau", record.publisher)
        assertEquals("2024", record.date)
        assertEquals("307", record.numberOfPages)
        assertEquals("Tiere in der Geschichte | Animals in History", record.series)
        assertEquals("Band 2", record.seriesNumber)
        assertEquals("978-3-412-52572-9", record.isbn)
        assertEquals("10.7788/9783412525729", record.doi)
        assertEquals(
            listOf(
                "Tiere", "Vektor, Epidemiologie", "Zoonose", "Epidemie", "Geschichte der Medizin",
                "HISTORY", "Social History", "Zoonosen",
            ),
            record.tags,
        )
        assertEquals("http://erf.sbb.spk-berlin.de/han/1035289881/doi.org/10.7788/9783412525729", record.url)
        assertEquals("Copyright-Datum: © 2024", record.extra)
    }

    @Test
    fun recordWhenOpacKeywordsHoldLifeDates() {
        val record = record(
            "Schlagwörter:" to "*Foot, Paul *1937-2004* / Großbritannien / Journalismus*Foot, Paul -- 1937-2004 -- DLC",
        )

        assertEquals(
            listOf("Foot, Paul", "Großbritannien", "Journalismus", "Foot, Paul -- 1937-2004 -- DLC"),
            record.tags,
        )
    }

    @Test
    fun recordWhenPersonHasNoGivenNameAndTwoRoles() {
        val record = record("Person/en:" to "Janosch *1931-* [VerfasserIn] [KünstlerIn]")

        assertEquals(listOf(Creator(Role.AUTHOR, lastName = "Janosch")), record.creators)
    }

    @Test
    fun recordWhenPlaceIsUnknown() {
        val record = record(
            "Veröffentlichungsangabe:" to "[Erscheinungsort nicht ermittelbar] : Taylor & Francis, 2023",
        )

        assertNull(record.place)
        assertEquals("Taylor & Francis", record.publisher)
        assertEquals("2023", record.date)
    }

    @Test
    fun recordWhenSeveralPlaces() {
        val record = record("Veröffentlichungsangabe:" to "London ; New York : Verso, 2024")

        assertEquals("London ; New York", record.place)
        assertEquals("Verso", record.publisher)
        assertEquals("2024", record.date)
    }

    @Test
    fun recordWhenExtentHasRomanPages() {
        val record = record("Umfang:" to "vi, 371 pages")

        assertEquals("371", record.numberOfPages)
        assertNull(record.extra)
    }

    @Test
    fun recordWhenExtentHasNoPages() {
        val record = record("Umfang:" to "1 CD (74 min)")

        assertNull(record.numberOfPages)
        assertEquals("Umfang: 1 CD (74 min)", record.extra)
    }

    // K10plus

    @Test
    fun recordWhenK10plus() {
        val record = record(
            "Titel" to "Trauriger Tiger / Neige Sinno ; aus dem Französischen von Michaela Meßner",
            "Verfasser" to "Sinno, Neige",
            "Weitere Personen" to "Meßner, Michaela; Mustermann, Erika",
            "Ausgabe" to "2. Auflage",
            "Veröffentlicht" to "München : dtv, 2024",
            "Umfang" to "299 Seiten",
            "ISBN" to "9783423284226, 3423284226",
            "Sprache" to "ger",
            "Schlagwörter" to "Sexueller Missbrauch; Autobiografie",
            "Signatur" to "10 A 186926",
            "PPN" to "1869120094",
            "Inhaltsverzeichnis" to "https://www.gbv.de/dms/toc.pdf",
            "DOI" to "https://doi.org/10.1000/182",
            "Katalog" to "https://stabikat.de/Record/1869120094",
        )

        assertEquals("Trauriger Tiger", record.title)
        assertEquals(
            listOf(
                Creator(Role.AUTHOR, lastName = "Sinno", firstName = "Neige"),
                Creator(Role.CONTRIBUTOR, lastName = "Meßner", firstName = "Michaela"),
                Creator(Role.CONTRIBUTOR, lastName = "Mustermann", firstName = "Erika"),
            ),
            record.creators,
        )
        assertEquals("2. Auflage", record.edition)
        assertEquals("München", record.place)
        assertEquals("dtv", record.publisher)
        assertEquals("2024", record.date)
        assertEquals("299", record.numberOfPages)
        assertEquals("9783423284226", record.isbn)
        assertEquals("ger", record.language)
        assertEquals(listOf("Sexueller Missbrauch", "Autobiografie"), record.tags)
        assertEquals("10 A 186926", record.callNumber)
        assertEquals("10.1000/182", record.doi)
        assertEquals("https://stabikat.de/Record/1869120094", record.url)
        assertEquals("PPN: 1869120094\nInhaltsverzeichnis: https://www.gbv.de/dms/toc.pdf", record.extra)
    }

    @Test
    fun recordPrefersCatalogPageOverFullText() {
        val record = record(
            "Volltext" to "https://example.com/fulltext",
            "Katalog" to "https://stabikat.de/Record/1",
        )

        assertEquals("https://stabikat.de/Record/1", record.url)
    }

    // Bücherhallen Hamburg

    @Test
    fun recordWhenHamburgPublic() {
        val record = record(
            "Titel:" to "Triceratops, T-Rex, Supersaurus : die Welt der Dinosaurier / Virginie Aladjidi & Emmanuelle Tchoukriel",
            "Originaltitel:" to "Inventaire illustré des dinosaures",
            "Person(en):" to "Aladjidi, Virginie [Verfasser*in] ; Tchoukriel, Emmanuelle [Illustration] ; Panzacchi, Cornelia [Übersetzung]",
            "Organisation(en):" to "Gebrüder Gerstenberg [Verlag]",
            "Sprache:" to "Deutsch",
            "Umfang:" to "circa 64 Seiten Tafeln : Illustrationen ; 31 cm",
            "Erschienen:" to "Hildesheim : Gerstenberg Verlag, 2022",
            "ISBN/Preis:" to "978-3-8369-6159-2 Festeinband : EUR 16.00 (DE), EUR 16.50 (AT), CHF 21.50 (freier Preis)",
            "Schlagwörter:" to "Fossil ; Reptilien ; Vor- und Frühgeschichte ; Kindersachbuch",
            "Link(s):" to "Inhaltsverzeichnis",
            "Signatur:" to "Kinder > Sachmedien > Tiere Dinosaurier",
            "Inhalt:" to "Paläontologisch interessierte Kinder erfahren viel Wissenswertes.",
        )

        assertEquals("Triceratops, T-Rex, Supersaurus : die Welt der Dinosaurier", record.title)
        assertEquals(
            listOf(
                Creator(Role.AUTHOR, lastName = "Aladjidi", firstName = "Virginie"),
                Creator(Role.CONTRIBUTOR, lastName = "Tchoukriel", firstName = "Emmanuelle"),
                Creator(Role.TRANSLATOR, lastName = "Panzacchi", firstName = "Cornelia"),
            ),
            record.creators,
        )
        assertEquals("Deutsch", record.language)
        assertEquals("64", record.numberOfPages)
        assertEquals("Hildesheim", record.place)
        assertEquals("Gerstenberg Verlag", record.publisher)
        assertEquals("2022", record.date)
        assertEquals("978-3-8369-6159-2", record.isbn)
        assertEquals(listOf("Fossil", "Reptilien", "Vor- und Frühgeschichte", "Kindersachbuch"), record.tags)
        assertEquals("Kinder > Sachmedien > Tiere Dinosaurier", record.callNumber)
        assertEquals("Paläontologisch interessierte Kinder erfahren viel Wissenswertes.", record.abstract)
        assertEquals(
            "Originaltitel: Inventaire illustré des dinosaures\nOrganisation(en): Gebrüder Gerstenberg [Verlag]",
            record.extra,
        )
    }

    @Test
    fun recordWhenYearIsUncertainAndPlaceHasAComma() {
        val record = record(
            "Erschienen:" to "Rheinbreitbach, Deutschland : Ullmann Medien GmbH, 2022?",
        )

        assertEquals("Rheinbreitbach, Deutschland", record.place)
        assertEquals("Ullmann Medien GmbH", record.publisher)
        assertEquals("2022", record.date)
    }

    // Bookmarks of older versions

    @Test
    fun recordWhenLegacyLabels() {
        val record = record(
            "data titel-lang" to "Neuromancer / William Gibson",
            "data personen" to "Gibson, William [Verfasser]",
            "data erschienen" to "München : Heyne, 1987",
            "data isbn-ean" to "3-453-31389-5",
            "data sprache" to "Deutsch",
            "data umfang" to "363 S.",
            "data schlagwoerter" to "Cyberpunk",
            "data signatur" to "SF Gib",
            "data preis" to "DM 9.80",
        )

        assertEquals("Neuromancer", record.title)
        assertEquals(listOf(Creator(Role.AUTHOR, lastName = "Gibson", firstName = "William")), record.creators)
        assertEquals("München", record.place)
        assertEquals("Heyne", record.publisher)
        assertEquals("1987", record.date)
        assertEquals("3-453-31389-5", record.isbn)
        assertEquals("Deutsch", record.language)
        assertEquals("363", record.numberOfPages)
        assertEquals(listOf("Cyberpunk"), record.tags)
        assertEquals("SF Gib", record.callNumber)
        assertEquals("Preis: DM 9.80", record.extra)
    }

    // Fallbacks

    @Test
    fun recordUsesFallbacksWhenNoFields() {
        val record = record(
            title = "Neuromancer",
            author = "Gibson, William",
            isbn = "9783453313897",
            callNumber = "SF Gib",
        )

        assertEquals("Neuromancer", record.title)
        assertEquals(listOf(Creator(Role.AUTHOR, lastName = "Gibson", firstName = "William")), record.creators)
        assertEquals("9783453313897", record.isbn)
        assertEquals("SF Gib", record.callNumber)
        assertNull(record.extra)
    }

    @Test
    fun recordPrefersFieldsOverFallbacks() {
        val record = record(
            "Titel:" to "Neuromancer : Roman / William Gibson",
            "Person/en:" to "Gibson, William [VerfasserIn]",
            "ISBN:" to "978-3-453-31389-7",
            "Signatur:" to "SF Gib",
            title = "Neuromancer",
            author = "Somebody Else",
            isbn = "9780000000000",
            callNumber = "X 1",
        )

        assertEquals("Neuromancer : Roman", record.title)
        assertEquals(listOf(Creator(Role.AUTHOR, lastName = "Gibson", firstName = "William")), record.creators)
        assertEquals("978-3-453-31389-7", record.isbn)
        assertEquals("SF Gib", record.callNumber)
    }

    @Test
    fun recordIgnoresFallbackIsbnWhenItIsAnItemNumber() {
        val record = record(title = "Neuromancer", isbn = "T020861691")

        assertNull(record.isbn)
    }

    @Test
    fun recordSkipsEmptyLabelsAndValues() {
        val record = record("" to "Tiere Dinosaurier", "Anmerkung:" to "  ")

        assertEquals(BibliographicRecord(), record)
    }

    // Bookmarks and search results

    @Test
    fun aBookmarkIsMappedFromItsInformationWithItsOtherDataAsFallbacks() {
        val bookmark = Bookmark(
            id = 1,
            identifier = "T1",
            libraryIdentifier = "BERLIN",
            title = "Neuromancer",
            author = "Gibson, William",
            barcode = null,
            isbn = "9783453313897",
            shelfMark = "SF Gib",
            imageUrl = null,
            createdAt = java.time.Instant.EPOCH,
            source = BookmarkSource.SEARCH_RESULT,
            infos = listOf(CatalogEntry("Verlag:", "Heyne")),
        )

        val record = bookmark.toBibliographicRecord(libraryName = "Berlin")

        assertEquals("Neuromancer", record.title)
        assertEquals(listOf(Creator(Role.AUTHOR, lastName = "Gibson", firstName = "William")), record.creators)
        assertEquals("9783453313897", record.isbn)
        assertEquals("SF Gib", record.callNumber)
        assertEquals("Berlin", record.libraryCatalog)
        assertEquals("Verlag: Heyne", record.extra)
    }

    @Test
    fun aSearchResultIsMappedFromTheCataloguesEntriesWithTitleAndNumberAsFallbacks() {
        val result = SearchResult("r1", "Neuromancer", "Gibson, William", "9783453313897", "detail/1", null)
        val detail = SearchResultDetail(
            title = null,
            author = null,
            fullTitle = null,
            coverUrl = null,
            shelfMark = null,
            entries = listOf(CatalogEntry("Signatur:", "SF Gib"), CatalogEntry("Verlag:", "Heyne")),
            hint = null,
            availabilities = emptyList(),
            status = AvailabilityStatus.NONE_AVAILABLE,
        )

        val record = detail.toBibliographicRecord(result, libraryName = "Berlin")

        assertEquals("Neuromancer", record.title)
        // As on iOS, the list's author isn't used for search results
        assertEquals(emptyList<Creator>(), record.creators)
        assertEquals("9783453313897", record.isbn)
        assertEquals("SF Gib", record.callNumber)
        assertEquals("Berlin", record.libraryCatalog)
        assertEquals("Verlag: Heyne", record.extra)
    }
}
