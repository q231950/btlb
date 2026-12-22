package dev.neoneon.btlb.core.model

/**
 * A hit in a library's catalogue, as the list of results shows it. Search results aren't stored:
 * opening one loads its [SearchResultDetail], and a bookmark keeps what it needs (Step 7).
 */
data class SearchResult(
    /** Identifies the hit within its page of results */
    val identifier: String,
    val title: String,
    /** Usually the author, `""` if the catalogue has none */
    val subtitle: String,
    /**
     * What the catalogue calls the item (a PPN, an ISBN or the library's own number), `""` if it
     * has none. Bookmarks of search results are identified by it, as on iOS.
     */
    val number: String,
    /** Where the details are, `null` if the catalogue gave no address, so there are none */
    val detailUrl: String?,
    /** The address of a picture of the cover */
    val coverUrl: String?,
)

/**
 * A page of results.
 *
 * @property text what was searched for
 * @property nextPageUrl the address of the next page, `null` on the last page
 * @property resultCount how many hits the catalogue says there are in all pages
 */
data class SearchResultPage(
    val text: String,
    val nextPageUrl: String?,
    val resultCount: Int,
    val results: List<SearchResult>,
)

/**
 * A hit with all the catalogue knows about it, loaded from its [SearchResult.detailUrl].
 */
data class SearchResultDetail(
    val title: String?,
    val author: String?,
    val fullTitle: String?,
    val coverUrl: String?,
    /** Where the item stands in the library, for example `DE 5 FON` */
    val shelfMark: String?,
    /** The catalogue's data about the item, in the catalogue's order and language */
    val entries: List<CatalogEntry>,
    /** A hint the catalogue gives for the item, for example how to order it */
    val hint: String?,
    /** Where the item is, and whether it can be borrowed there */
    val availabilities: List<Availability>,
    /** [availabilities] summed up, as paper's `SearchDetailScraper.status` does */
    val status: AvailabilityStatus,
)

/** A label and a value of a catalogue entry, for example "Verlag" and "dtv". */
data class CatalogEntry(
    val label: String,
    val value: String,
)

/** Whether an item can be borrowed at a location of a library. */
data class Availability(
    /** For example "Zentralbibliothek, Freihand" */
    val location: String,
    val state: AvailabilityState,
)

enum class AvailabilityState { AVAILABLE, NOT_AVAILABLE, UNKNOWN }

/** The availability of all copies of an item together. */
enum class AvailabilityStatus { ALL_AVAILABLE, SOME_AVAILABLE, NONE_AVAILABLE }
