package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * The recent searches: newest first, no duplicates, at most 15, like iOS's `SearchHistoryController`.
 */
class SearchHistoryTest {

    private val now = Instant.parse("2026-12-04T10:00:00Z")

    private fun entry(term: String, minutesAgo: Long = 0, resultCount: Int = 1) =
        SearchHistoryEntry(term, now.minusSeconds(minutesAgo * 60), resultCount)

    @Test
    fun aNewSearchGoesToTheFront() {
        val history = listOf(entry("faust", minutesAgo = 5))

        val recorded = SearchHistory.record(history, "effi briest", resultCount = 42, now = now)

        assertEquals(listOf("effi briest", "faust"), recorded.map { it.term })
        assertEquals(SearchHistoryEntry("effi briest", now, 42), recorded.first())
    }

    @Test
    fun aSearchMadeAgainMovesToTheFrontWithItsNewCount() {
        val history = listOf(entry("faust", 1), entry("effi briest", 2), entry("der process", 3))

        val recorded = SearchHistory.record(history, "effi briest", resultCount = 7, now = now)

        assertEquals(listOf("effi briest", "faust", "der process"), recorded.map { it.term })
        assertEquals(7, recorded.first().resultCount)
    }

    @Test
    fun onlyTheLast15SearchesAreKept() {
        var history = emptyList<SearchHistoryEntry>()
        for (number in 1..20) {
            history = SearchHistory.record(history, "search $number", resultCount = number, now = now)
        }

        assertEquals(15, history.size)
        assertEquals("search 20", history.first().term)
        assertEquals("search 6", history.last().term)
    }

    @Test
    fun aSearchMadeAgainWhenTheListIsFullDropsNothing() {
        val full = (1..15).map { entry("search $it", minutesAgo = it.toLong()) }

        val recorded = SearchHistory.record(full, "search 15", resultCount = 3, now = now)

        assertEquals(15, recorded.size)
        assertEquals("search 15", recorded.first().term)
        assertEquals("search 14", recorded.last().term)
    }

    @Test
    fun deletingRemovesOnlyThatSearch() {
        val history = listOf(entry("faust"), entry("effi briest"))

        assertEquals(listOf("faust"), SearchHistory.delete(history, "effi briest").map { it.term })
        assertEquals(history, SearchHistory.delete(history, "unknown"))
    }

    @Test
    fun suggestionsAreAllSearchesWhileTheFieldIsEmpty() {
        val history = listOf(entry("faust"), entry("effi briest"))

        assertEquals(history, SearchHistory.suggestions(history, ""))
    }

    @Test
    fun suggestionsContainWhatIsTypedIgnoringCase() {
        val history = listOf(entry("Faust"), entry("effi briest"), entry("Der Process"))

        assertEquals(listOf("Faust"), SearchHistory.suggestions(history, "fau").map { it.term })
        assertEquals(listOf("effi briest"), SearchHistory.suggestions(history, "BRIE").map { it.term })
        assertEquals(emptyList<SearchHistoryEntry>(), SearchHistory.suggestions(history, "zzz"))
    }
}
