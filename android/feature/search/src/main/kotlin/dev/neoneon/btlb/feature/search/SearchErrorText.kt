package dev.neoneon.btlb.feature.search

import androidx.annotation.StringRes
import dev.neoneon.btlb.core.model.LibraryError

/**
 * The title and message the search screens show for a [LibraryError]; the error's details are for
 * logs, never shown.
 */
internal data class SearchErrorText(@StringRes val title: Int, @StringRes val message: Int)

internal fun LibraryError.searchText(): SearchErrorText = when (this) {
    LibraryError.NotSupported ->
        SearchErrorText(R.string.search_error_not_supported_title, R.string.search_error_not_supported)
    LibraryError.LibraryUnavailable ->
        SearchErrorText(R.string.search_error_title, R.string.search_error_library_unavailable)
    is LibraryError.Network ->
        SearchErrorText(R.string.search_error_title, R.string.search_error_network)
    else -> SearchErrorText(R.string.search_error_title, R.string.search_error_unknown)
}
