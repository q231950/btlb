package dev.neoneon.btlb

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `btlb://search?query=...` links, as iOS's `BTLBApp.handleIncomingURL` reads them.
 */
@RunWith(AndroidJUnit4::class)
class SearchLinkTest {

    private fun query(url: String): String? = searchQueryFrom(Uri.parse(url))

    @Test
    fun aSearchLinkHasTheTextToSearchFor() {
        assertEquals("effi briest", query("btlb://search?query=effi%20briest"))
        assertEquals("effi briest", query("btlb://search?query=effi+briest"))
        assertEquals("Größe & Ärger", query("btlb://search?query=Gr%C3%B6%C3%9Fe%20%26%20%C3%84rger"))
    }

    @Test
    fun theTextIsTrimmed() {
        assertEquals("faust", query("btlb://search?query=%20faust%20"))
    }

    @Test
    fun otherLinksOpenNoSearch() {
        assertNull(query("https://search?query=faust"))
        assertNull(query("btlb://accounts?query=faust"))
        assertNull(query("btlb://search"))
        assertNull(query("btlb://search?other=faust"))
    }

    @Test
    fun aBlankQueryIsNoSearch() {
        assertNull(query("btlb://search?query="))
        assertNull(query("btlb://search?query=%20%20"))
    }

    @Test
    fun theSearchShortcutsLinkOpensTheSearchWithoutText() {
        // btlb://search alone, and with a blank query, are links that search nothing (the iOS rule
        // above) but still open the Search tab, which the launcher shortcut needs
        assertEquals(SearchLink(query = null, id = 3), Intent(Intent.ACTION_VIEW, Uri.parse("btlb://search")).searchLink(id = 3))
        assertEquals(SearchLink(query = null, id = 3), Intent(Intent.ACTION_VIEW, Uri.parse("btlb://search?query=")).searchLink(id = 3))
    }

    @Test
    fun anIntentOpensTheSearchOnlyToViewTheLink() {
        val link = Intent(Intent.ACTION_VIEW, Uri.parse("btlb://search?query=faust")).searchLink(id = 7)

        assertEquals(SearchLink(query = "faust", id = 7), link)
        assertNull(Intent(Intent.ACTION_MAIN, Uri.parse("btlb://search?query=faust")).searchLink())
        assertNull(Intent(Intent.ACTION_VIEW, Uri.parse("btlb://accounts?query=faust")).searchLink())
        assertNull(Intent(Intent.ACTION_VIEW).searchLink())
    }
}
