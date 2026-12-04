package dev.neoneon.btlb.core.model

import java.time.Instant

/** Where a bookmark comes from, iOS's `BookmarkType`. */
enum class BookmarkSource { LOAN, SEARCH_RESULT }

/**
 * What makes a bookmark the same bookmark: the item's [identifier] at its library. Loans and search
 * results are looked up by it to tell whether they are bookmarked.
 */
data class BookmarkKey(val libraryIdentifier: String, val identifier: String)

/**
 * A loan or a search result someone wants to keep, with what was known about it when it was
 * bookmarked (the counterpart of iOS's Core Data `EDItem` and its `InfoPair`s). A bookmark stays
 * as it was saved: it doesn't follow the loan, which gets new IDs with every update, nor the
 * catalogue.
 */
data class Bookmark(
    /** The ID of the bookmark on this device */
    val id: Long,
    /**
     * What tells the item apart within its library: a loan's barcode, a search result's number
     * (iOS's `identifier`)
     */
    val identifier: String,
    /** paper's identifier of the library the item is from, `""` if unknown */
    val libraryIdentifier: String,
    val title: String,
    val author: String?,
    val barcode: String?,
    val isbn: String?,
    /** Where the item stands in the library, for example `DE 5 FON` */
    val shelfMark: String?,
    /** The address of a picture of the cover */
    val imageUrl: String?,
    val createdAt: Instant,
    val source: BookmarkSource,
    /** What the library said about the item, in the library's order and language */
    val infos: List<CatalogEntry>,
) {

    val key: BookmarkKey get() = BookmarkKey(libraryIdentifier, identifier)

    /**
     * What the list shows below the title: the author, otherwise the shelf mark, otherwise the
     * barcode, as iOS's `bookmarkDescription` does, `null` if there is none of them
     */
    val description: String?
        get() = listOf(author, shelfMark, barcode).firstOrNull { !it.isNullOrBlank() }
}

/**
 * A bookmark that is about to be saved: what it is and where it comes from, see [Bookmark].
 */
data class BookmarkDraft(
    val identifier: String,
    val libraryIdentifier: String,
    val title: String,
    val author: String?,
    val barcode: String?,
    val isbn: String?,
    val shelfMark: String?,
    val imageUrl: String?,
    val source: BookmarkSource,
    val infos: List<CatalogEntry>,
) {

    val key: BookmarkKey get() = BookmarkKey(libraryIdentifier, identifier)

    companion object {

        /**
         * The draft of a bookmark of a loan, as iOS's `addFavourite(forLoan:)` makes it: identified
         * by its barcode, with its shelf mark, cover and extra information. Unlike iOS it also keeps
         * the author, so bookmarks can be found by it.
         *
         * @param libraryIdentifier the library of the account the loan is on
         */
        fun fromLoan(loan: Loan, libraryIdentifier: String): BookmarkDraft = BookmarkDraft(
            identifier = identifierOf(loan.barcode, loan.title),
            libraryIdentifier = libraryIdentifier,
            title = loan.title,
            author = loan.author.takeIf { it.isNotBlank() },
            barcode = loan.barcode.takeIf { it.isNotBlank() },
            isbn = null,
            shelfMark = loan.shelfMark?.takeIf { it.isNotBlank() },
            imageUrl = loan.coverUrl,
            source = BookmarkSource.LOAN,
            infos = loan.extraInfo.map { CatalogEntry(label = it.label, value = it.value) },
        )

        /**
         * The draft of a bookmark of a search result, as iOS's `bookmark(content:...)` makes it:
         * identified by the result's number, which also is its ISBN where it looks like one, with
         * the catalogue's entries if they were loaded ([detail]). Unlike iOS it also keeps the
         * author the list showed.
         */
        fun fromSearchResult(
            result: SearchResult,
            libraryIdentifier: String,
            detail: SearchResultDetail?,
        ): BookmarkDraft = BookmarkDraft(
            identifier = identifierOf(result.number, result.title),
            libraryIdentifier = libraryIdentifier,
            title = result.title,
            author = result.subtitle.takeIf { it.isNotBlank() },
            barcode = null,
            isbn = result.number.takeIf { it.isNotBlank() },
            shelfMark = detail?.shelfMark,
            imageUrl = detail?.coverUrl ?: result.coverUrl,
            source = BookmarkSource.SEARCH_RESULT,
            infos = detail?.entries.orEmpty(),
        )

        /**
         * The identifier of an item with the given number (a barcode or a catalogue's number):
         * the number, or the title for items without one, so such items aren't taken for each
         * other (iOS compares empty identifiers).
         */
        fun identifierOf(number: String, title: String): String =
            number.trim().ifEmpty { "title:${title.trim()}" }
    }
}

/**
 * The filter of the list of bookmarks, as iOS's `FilterPredicateBuilder` makes it: every word of
 * the text must be found, ignoring case, in the title, the author or the shelf mark.
 */
object BookmarkFilter {

    /** Whether the bookmark matches the text; every bookmark matches an empty text. */
    fun matches(bookmark: Bookmark, text: String): Boolean =
        text.split(' ')
            .filter { it.isNotEmpty() }
            .all { word ->
                listOf(bookmark.title, bookmark.author, bookmark.shelfMark)
                    .any { it?.contains(word, ignoreCase = true) == true }
            }

    /** The bookmarks that match the text, in their order. */
    fun filter(bookmarks: List<Bookmark>, text: String): List<Bookmark> =
        bookmarks.filter { matches(it, text) }
}

/**
 * The order of the list of bookmarks as iOS sorts it: by author, then by title, ignoring case;
 * bookmarks without an author come first.
 */
val bookmarkOrder: Comparator<Bookmark> =
    compareBy<Bookmark>({ it.author.orEmpty().lowercase() }, { it.title.lowercase() })
