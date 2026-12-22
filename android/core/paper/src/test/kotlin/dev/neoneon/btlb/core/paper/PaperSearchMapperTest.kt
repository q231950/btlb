package dev.neoneon.btlb.core.paper

import dev.neoneon.btlb.core.model.Availability
import dev.neoneon.btlb.core.model.AvailabilityState
import dev.neoneon.btlb.core.model.AvailabilityStatus
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultPage
import dev.neoneon.paper.Api
import dev.neoneon.paper.DataEntry
import dev.neoneon.paper.ItemAvailability
import dev.neoneon.paper.Location
import dev.neoneon.paper.SearchDetailScraper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import dev.neoneon.paper.Availability as PaperAvailability
import dev.neoneon.paper.AvailabilityStatus as PaperAvailabilityStatus
import dev.neoneon.paper.SearchResultDetail as PaperSearchResultDetail
import dev.neoneon.paper.SearchResultList as PaperSearchResultList
import dev.neoneon.paper.SearchResultListItem as PaperSearchResultListItem

/**
 * Maps search records built in the test. Only the availability status comes from libpaper (its
 * `status` is local, no network), as its Kotlin type is paper's to define.
 */
class PaperSearchMapperTest {

    @Test
    fun mapsAPageOfResults() {
        val page = PaperSearchResultList(
            text = "effi briest",
            nextPageUrl = "https://example.com/search?page=2",
            resultCount = 42u,
            items = listOf(
                PaperSearchResultListItem(
                    identifier = "1",
                    title = " Effi Briest ",
                    subtitle = "Fontane, Theodor",
                    itemNumber = "T020861691",
                    detailUrl = "suchergebnis-detail/medium/T020861691.html",
                    coverImageUrl = "https://example.com/cover.jpg",
                ),
            ),
        )

        assertEquals(
            SearchResultPage(
                text = "effi briest",
                nextPageUrl = "https://example.com/search?page=2",
                resultCount = 42,
                results = listOf(
                    SearchResult(
                        identifier = "1",
                        title = "Effi Briest",
                        subtitle = "Fontane, Theodor",
                        number = "T020861691",
                        detailUrl = "suchergebnis-detail/medium/T020861691.html",
                        coverUrl = "https://example.com/cover.jpg",
                    ),
                ),
            ),
            page.toModel(),
        )
    }

    @Test
    fun missingTextsAreEmptyAndMissingAddressesAreNone() {
        val page = PaperSearchResultList(
            text = "x",
            nextPageUrl = "",
            resultCount = 1u,
            items = listOf(
                PaperSearchResultListItem(
                    identifier = "1",
                    title = null,
                    subtitle = null,
                    itemNumber = null,
                    detailUrl = " ",
                    coverImageUrl = null,
                ),
            ),
        ).toModel()

        assertNull(page.nextPageUrl)
        assertEquals(
            SearchResult("1", title = "", subtitle = "", number = "", detailUrl = null, coverUrl = null),
            page.results.single(),
        )
    }

    @Test
    fun mapsADetailWithItsAvailabilityAndStatus() {
        val detail = PaperSearchResultDetail(
            mediumTitle = "Effi Briest",
            mediumAuthor = "Theodor Fontane",
            fullTitle = " ",
            smallImageUrl = "https://example.com/small.jpg",
            signature = "DE 5 FON",
            dataEntries = listOf(
                DataEntry(label = "Verlag", value = "Insel"),
                DataEntry(label = "Anmerkung", value = " "),
            ),
            hint = null,
            availability = ItemAvailability(
                availabilities = listOf(
                    PaperAvailability.Available(Location(name = "Freihand")),
                    PaperAvailability.NotAvailable(Location(name = "Magazin")),
                    PaperAvailability.Unknown(Location(name = "Lesesaal")),
                ),
            ),
        ).toModel(status = someAvailable())

        assertEquals("Effi Briest", detail.title)
        assertEquals("Theodor Fontane", detail.author)
        assertNull(detail.fullTitle)
        assertEquals("https://example.com/small.jpg", detail.coverUrl)
        assertEquals("DE 5 FON", detail.shelfMark)
        assertEquals(listOf(CatalogEntry("Verlag", "Insel")), detail.entries)
        assertNull(detail.hint)
        assertEquals(
            listOf(
                Availability("Freihand", AvailabilityState.AVAILABLE),
                Availability("Magazin", AvailabilityState.NOT_AVAILABLE),
                Availability("Lesesaal", AvailabilityState.UNKNOWN),
            ),
            detail.availabilities,
        )
        assertEquals(AvailabilityStatus.SOME_AVAILABLE, detail.status)
    }


    /** paper's own status for one available and one unavailable copy, from libpaper */
    private fun someAvailable(): PaperAvailabilityStatus = SearchDetailScraper(Api.HamburgPublic).use {
        it.status(
            listOf(
                PaperAvailability.Available(Location(name = "Freihand")),
                PaperAvailability.NotAvailable(Location(name = "Magazin")),
            ),
        )
    }
}
