package dev.neoneon.btlb

import android.content.Intent
import android.net.Uri

/**
 * A `btlb://search?query=...` link that was opened: the text to search for. A new link has a new
 * [id], so the same text can be searched again.
 */
data class SearchLink(val query: String, override val id: Long) : AppLink

/**
 * The text to search for in a `btlb://search?query=...` link, as iOS reads it (`BTLBApp`):
 * `null` for other links and for links without a query. Blank queries are none.
 */
internal fun searchQueryFrom(uri: Uri): String? {
    if (uri.scheme != "btlb" || uri.host != "search") return null

    return uri.getQueryParameter("query")?.trim()?.takeIf { it.isNotEmpty() }
}

/** The search link this intent opens, `null` if it opens none. */
internal fun Intent.searchLink(id: Long = System.nanoTime()): SearchLink? {
    if (action != Intent.ACTION_VIEW) return null

    return data?.let(::searchQueryFrom)?.let { SearchLink(query = it, id = id) }
}
