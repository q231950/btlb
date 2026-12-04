package dev.neoneon.btlb.core.data.search

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.SearchHistoryEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant

/**
 * [DataStoreSearchStore] with its file in a temporary folder.
 */
@RunWith(AndroidJUnit4::class)
class DataStoreSearchStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val now = Instant.parse("2026-12-04T10:00:00Z")

    private fun TestScope.store() = DataStoreSearchStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "search.preferences_pb")
        },
    )

    @Test
    fun withoutSearchesThereIsNoHistoryAndNoChosenLibrary() = runTest {
        val store = store()

        assertEquals(emptyList<SearchHistoryEntry>(), store.history.first())
        assertNull(store.libraryIdentifier.first())
    }

    @Test
    fun searchesAreRememberedNewestFirstAndOnlyOnce() = runTest {
        val store = store()

        store.recordSearch("faust", resultCount = 120, at = now)
        store.recordSearch("effi briest", resultCount = 42, at = now.plusSeconds(60))
        store.recordSearch("faust", resultCount = 121, at = now.plusSeconds(120))

        assertEquals(
            listOf(
                SearchHistoryEntry("faust", now.plusSeconds(120), 121),
                SearchHistoryEntry("effi briest", now.plusSeconds(60), 42),
            ),
            store.history.first(),
        )
    }

    @Test
    fun onlyTheLast15SearchesAreRemembered() = runTest {
        val store = store()

        for (number in 1..20) {
            store.recordSearch("search $number", resultCount = number, at = now.plusSeconds(number.toLong()))
        }

        val history = store.history.first()
        assertEquals(15, history.size)
        assertEquals("search 20", history.first().term)
    }

    @Test
    fun aSearchCanBeDeleted() = runTest {
        val store = store()
        store.recordSearch("faust", resultCount = 1, at = now)
        store.recordSearch("effi briest", resultCount = 2, at = now)

        store.deleteSearch("faust")

        assertEquals(listOf("effi briest"), store.history.first().map { it.term })
    }

    @Test
    fun theChosenLibraryIsRemembered() = runTest {
        val store = store()

        store.setLibraryIdentifier("HAMBURGPUBLIC")

        assertEquals("HAMBURGPUBLIC", store.libraryIdentifier.first())
    }

    @Test
    fun aHistoryThatCantBeReadIsEmpty() {
        assertEquals(emptyList<SearchHistoryEntry>(), DataStoreSearchStore.historyFromJson("{not json"))
        assertEquals(emptyList<SearchHistoryEntry>(), DataStoreSearchStore.historyFromJson(null))
    }
}
