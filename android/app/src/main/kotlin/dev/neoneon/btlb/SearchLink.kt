package dev.neoneon.btlb

import android.content.Intent
import android.net.Uri

/**
 * A `btlb://search?query=...` link that was opened: the text to search for. A new link has a new
 * [id], so the same text can be searched again.
 *
 * @property query the text to search for, `null` for `btlb://search` alone, the launcher shortcut
 * "Search" (Step 10), which opens the Search tab ready for a new search
 */
data class SearchLink(val query: String?, override val id: Long) : AppLink

/**
 * The text to search for in a `btlb://search?query=...` link, as iOS reads it (`BTLBApp`):
 * `null` for other links and for links without a query. Blank queries are none.
 */
internal fun searchQueryFrom(uri: Uri): String? {
    if (uri.scheme != "btlb" || uri.host != "search") return null

    return uri.getQueryParameter("query")?.trim()?.takeIf { it.isNotEmpty() }
}

/** Whether the link is `btlb://search`, with or without a query */
internal fun isSearchLink(uri: Uri): Boolean = uri.scheme == "btlb" && uri.host == "search"

/**
 * The search link this intent opens, `null` if it opens none. Without a query, or with a blank
 * one, the link opens the Search tab without searching.
 */
internal fun Intent.searchLink(id: Long = System.nanoTime()): SearchLink? {
    if (action != Intent.ACTION_VIEW) return null

    val uri = data ?: return null
    return if (isSearchLink(uri)) SearchLink(query = searchQueryFrom(uri), id = id) else null
}
