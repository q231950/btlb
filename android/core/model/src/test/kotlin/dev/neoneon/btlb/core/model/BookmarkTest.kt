package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Bookmarks: the drafts of loans and search results, the description, the filter and the order, as
 * iOS has them.
 */
class BookmarkTest {

    private fun bookmark(
        title: String = "Effi Briest",
        author: String? = "Theodor Fontane",
        shelfMark: String? = "DE 5 FON",
        barcode: String? = "M1",
    ) = Bookmark(
        id = 1,
        identifier = barcode ?: title,
        libraryIdentifier = "BERLIN",
        title = title,
        author = author,
        barcode = barcode,
        isbn = null,
        shelfMark = shelfMark,
        imageUrl = null,
        createdAt = Instant.parse("2026-12-04T10:00:00Z"),
        source = BookmarkSource.LOAN,
        infos = emptyList(),
    )

    // Drafts

    @Test
    fun aLoanIsBookmarkedByItsBarcodeWithItsDetails() {
        val loan = Loan(
            title = "Effi Briest",
            author = "Theodor Fontane",
            barcode = "M12345",
            dueDate = null,
            canRenew = true,
            renewalsCount = 0,
            renewalToken = null,
            lockedByPreorder = false,
            shelfMark = "DE 5 FON",
            coverUrl = "https://example.com/cover.jpg",
            extraInfo = listOf(LoanInfo("Standort", "Freihand")),
        )

        assertEquals(
            BookmarkDraft(
                identifier = "M12345",
                libraryIdentifier = "BERLIN",
                title = "Effi Briest",
                author = "Theodor Fontane",
                barcode = "M12345",
                isbn = null,
                shelfMark = "DE 5 FON",
                imageUrl = "https://example.com/cover.jpg",
                source = BookmarkSource.LOAN,
                infos = listOf(CatalogEntry("Standort", "Freihand")),
            ),
            BookmarkDraft.fromLoan(loan, libraryIdentifier = "BERLIN"),
        )
    }

    @Test
    fun aLoanWithoutAuthorOrBarcodeKeepsNoneAndIsIdentifiedByItsTitle() {
        val loan = Loan(
            title = "Effi Briest",
            author = " ",
            barcode = "",
            dueDate = null,
            canRenew = false,
            renewalsCount = 0,
            renewalToken = null,
            lockedByPreorder = false,
        )

        val draft = BookmarkDraft.fromLoan(loan, libraryIdentifier = "BERLIN")

        assertNull(draft.author)
        assertNull(draft.barcode)
        assertEquals("title:Effi Briest", draft.identifier)
    }

    @Test
    fun aSearchResultIsBookmarkedByItsNumberWithTheCataloguesEntries() {
        val result = SearchResult(
            identifier = "r1",
            title = "Effi Briest",
            subtitle = "Fontane, Theodor",
            number = "9783423284226",
            detailUrl = "detail/1",
            coverUrl = "https://example.com/list.jpg",
        )
        val detail = SearchResultDetail(
            title = "Effi Briest",
            author = null,
            fullTitle = null,
            coverUrl = "https://example.com/detail.jpg",
            shelfMark = "DE 5 FON",
            entries = listOf(CatalogEntry("Verlag", "Insel")),
            hint = null,
            availabilities = emptyList(),
            status = AvailabilityStatus.NONE_AVAILABLE,
        )

        assertEquals(
            BookmarkDraft(
                identifier = "9783423284226",
                libraryIdentifier = "BERLIN",
                title = "Effi Briest",
                author = "Fontane, Theodor",
                barcode = null,
                isbn = "9783423284226",
                shelfMark = "DE 5 FON",
                imageUrl = "https://example.com/detail.jpg",
                source = BookmarkSource.SEARCH_RESULT,
                infos = listOf(CatalogEntry("Verlag", "Insel")),
            ),
            BookmarkDraft.fromSearchResult(result, libraryIdentifier = "BERLIN", detail = detail),
        )
    }

    @Test
    fun aSearchResultWithoutDetailsIsBookmarkedWithWhatTheListKnew() {
        val result = SearchResult("r1", "Effi Briest", "", "T1", detailUrl = null, coverUrl = "https://example.com/list.jpg")

        val draft = BookmarkDraft.fromSearchResult(result, libraryIdentifier = "BERLIN", detail = null)

        assertNull(draft.author)
        assertEquals("https://example.com/list.jpg", draft.imageUrl)
        assertEquals(emptyList<CatalogEntry>(), draft.infos)
    }

    // Description

    @Test
    fun theDescriptionIsTheAuthorThenTheShelfMarkThenTheBarcode() {
        assertEquals("Theodor Fontane", bookmark().description)
        assertEquals("DE 5 FON", bookmark(author = " ").description)
        assertEquals("M1", bookmark(author = null, shelfMark = null).description)
        assertNull(bookmark(author = null, shelfMark = null, barcode = null).description)
    }

    // Filter

    @Test
    fun everyBookmarkMatchesAnEmptyText() {
        assertTrue(BookmarkFilter.matches(bookmark(), ""))
        assertTrue(BookmarkFilter.matches(bookmark(), "  "))
    }

    @Test
    fun theTextIsLookedUpInTheTitleTheAuthorAndTheShelfMarkIgnoringCase() {
        val bookmark = bookmark()

        assertTrue(BookmarkFilter.matches(bookmark, "EFFI"))
        assertTrue(BookmarkFilter.matches(bookmark, "fontane"))
        assertTrue(BookmarkFilter.matches(bookmark, "de 5"))
        assertFalse(BookmarkFilter.matches(bookmark, "faust"))
        // The barcode isn't searched, as on iOS
        assertFalse(BookmarkFilter.matches(bookmark, "M1"))
    }

    @Test
    fun everyWordMustBeFoundButNotInTheSameField() {
        val bookmark = bookmark()

        assertTrue(BookmarkFilter.matches(bookmark, "briest fontane"))
        assertTrue(BookmarkFilter.matches(bookmark, "fontane  briest"))
        assertFalse(BookmarkFilter.matches(bookmark, "briest faust"))
    }

    @Test
    fun bookmarksWithoutAnAuthorOrShelfMarkAreFilteredByWhatTheyHave() {
        val bookmark = bookmark(author = null, shelfMark = null)

        assertTrue(BookmarkFilter.matches(bookmark, "effi"))
        assertFalse(BookmarkFilter.matches(bookmark, "fontane"))
    }

    @Test
    fun filteringKeepsTheOrder() {
        val bookmarks = listOf(bookmark(title = "B"), bookmark(title = "A"), bookmark(title = "C"))

        assertEquals(listOf("B", "A", "C"), BookmarkFilter.filter(bookmarks, "").map { it.title })
        assertEquals(listOf("B"), BookmarkFilter.filter(bookmarks, "b").map { it.title })
    }

    // Order

    @Test
    fun theListIsSortedByAuthorThenTitleIgnoringCaseWithoutAuthorFirst() {
        val bookmarks = listOf(
            bookmark(title = "Zettel", author = "Fontane"),
            bookmark(title = "effi briest", author = "Fontane"),
            bookmark(title = "Anonymous", author = null),
            bookmark(title = "Faust", author = "goethe"),
            bookmark(title = "Aaa", author = "Zweig"),
        )

        assertEquals(
            listOf("Anonymous", "effi briest", "Zettel", "Faust", "Aaa"),
            bookmarks.sortedWith(bookmarkOrder).map { it.title },
        )
    }
}
