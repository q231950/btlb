package dev.neoneon.btlb.core.model

import java.time.Instant

/**
 * A search that was made, offered as a suggestion the next time, like `SearchViewModel` on iOS.
 */
data class SearchHistoryEntry(
    val term: String,
    val searchedAt: Instant,
    /** How many hits the library said there were */
    val resultCount: Int,
)

/**
 * The recent searches, newest first, as `SearchHistoryController` keeps them on iOS: a search
 * made again moves to the front instead of being listed twice, and only the last
 * [MAX_ENTRIES] are kept. The functions return the new list.
 */
object SearchHistory {

    const val MAX_ENTRIES = 15

    /** The history after [term] was searched, with [resultCount] hits, at [now] */
    fun record(
        history: List<SearchHistoryEntry>,
        term: String,
        resultCount: Int,
        now: Instant,
    ): List<SearchHistoryEntry> =
        (listOf(SearchHistoryEntry(term, now, resultCount)) + history.filter { it.term != term })
            .take(MAX_ENTRIES)

    /** The history without the search for [term] */
    fun delete(history: List<SearchHistoryEntry>, term: String): List<SearchHistoryEntry> =
        history.filter { it.term != term }

    /**
     * The searches to suggest for what is typed: all of them while the field is empty, otherwise
     * those that contain the text, ignoring case, in their order.
     */
    fun suggestions(history: List<SearchHistoryEntry>, text: String): List<SearchHistoryEntry> =
        if (text.isEmpty()) {
            history
        } else {
            history.filter { it.term.contains(text, ignoreCase = true) }
        }
}

/**
 * The library searches start in when none was chosen: the Staatsbibliothek zu Berlin (iOS made
 * Berlin the default search library in #45).
 */
const val DEFAULT_SEARCH_LIBRARY_IDENTIFIER = "BERLIN"
