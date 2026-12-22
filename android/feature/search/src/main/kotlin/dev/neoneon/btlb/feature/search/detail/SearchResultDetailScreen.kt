package dev.neoneon.btlb.feature.search.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.neoneon.btlb.core.model.Availability
import dev.neoneon.btlb.core.model.AvailabilityState
import dev.neoneon.btlb.core.model.AvailabilityStatus
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultDetail
import dev.neoneon.btlb.core.model.toBibliographicRecord
import dev.neoneon.btlb.core.ui.export.ExportMenu
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.search.R
import dev.neoneon.btlb.feature.search.SearchDependencies
import dev.neoneon.btlb.feature.search.searchText
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The details of a search result with its own view model.
 *
 * @param libraryIdentifier the library the result was found in
 * @param onBack goes back to the results
 */
@Composable
fun SearchResultDetailRoute(
    result: SearchResult,
    libraryIdentifier: String,
    dependencies: SearchDependencies,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SearchResultDetailViewModel = viewModel(
        factory = SearchResultDetailViewModel.factory(result, libraryIdentifier, dependencies),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SearchResultDetailScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::onRetry,
        modifier = modifier,
        onToggleBookmark = viewModel::onToggleBookmark,
    )
}

/**
 * A search result with all the catalogue knows about it, the counterpart of iOS's
 * `SearchResultDetailView`: the cover, title and author from the list at once, then the
 * catalogue's entries and where the item is available. The top bar bookmarks the result and, once
 * the details are loaded, exports it (Text, Markdown, RIS).
 */
@Composable
fun SearchResultDetailScreen(
    state: SearchResultDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleBookmark: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(state.result.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_arrow_back),
                            contentDescription = stringResource(UiR.string.back),
                        )
                    }
                },
                actions = {
                    // Without the catalogue's entries there is little to export, as on iOS
                    val records = remember(state.detail, state.result, state.libraryName) {
                        listOfNotNull(state.detail?.toBibliographicRecord(state.result, state.libraryName))
                    }
                    ExportMenu(name = state.result.title, records = records)
                    // The label says what the button does now, as a toggle's state changes
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(
                                if (state.isBookmarked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                            )
                            onToggleBookmark()
                        },
                    ) {
                        Icon(
                            painter = painterResource(
                                if (state.isBookmarked) UiR.drawable.ic_bookmark else UiR.drawable.ic_bookmark_border,
                            ),
                            contentDescription = stringResource(
                                if (state.isBookmarked) R.string.search_remove_bookmark else R.string.search_add_bookmark,
                            ),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            val coverUrl = state.detail?.coverUrl ?: state.result.coverUrl
            if (coverUrl != null) {
                // Decoration, the title follows; TalkBack would otherwise read the cover as "image".
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .padding(top = 16.dp),
                )
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = state.result.title,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                if (state.result.subtitle.isNotBlank()) {
                    Text(
                        text = state.result.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider()

            when {
                state.isLoading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val description = stringResource(R.string.search_detail_loading)
                    CircularProgressIndicator(
                        modifier = Modifier.semantics { contentDescription = description },
                    )
                }
                state.error != null -> {
                    val text = state.error.searchText()
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(stringResource(text.title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(text.message), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(stringResource(R.string.search_try_again))
                    }
                }
                state.detail != null -> SearchResultDetails(state.detail)
                else -> Text(
                    text = stringResource(R.string.search_detail_unavailable),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchResultDetails(detail: SearchResultDetail) {
    detail.hint?.let { hint ->
        ListItem(headlineContent = { Text(hint) })
    }
    detail.entries.forEach { entry ->
        DetailRow(label = entry.label, value = entry.value)
    }

    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
    AvailabilitySection(detail = detail)
}

/** Whether copies are available, and where each copy stands. */
@Composable
private fun AvailabilitySection(detail: SearchResultDetail) {
    Text(
        text = stringResource(R.string.search_detail_availability),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
    )

    if (detail.availabilities.isEmpty()) {
        Text(
            text = stringResource(R.string.search_availability_no_information),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        return
    }

    Text(
        text = stringResource(
            when (detail.status) {
                AvailabilityStatus.ALL_AVAILABLE -> R.string.search_availability_all
                AvailabilityStatus.SOME_AVAILABLE -> R.string.search_availability_some
                AvailabilityStatus.NONE_AVAILABLE -> R.string.search_availability_none
            },
        ),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    detail.availabilities.forEach { availability ->
        // The words say it, not a colour: "Freihand: available"
        ListItem(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            headlineContent = {
                Text(
                    stringResource(
                        when (availability.state) {
                            AvailabilityState.AVAILABLE -> R.string.search_availability_location_available
                            AvailabilityState.NOT_AVAILABLE -> R.string.search_availability_location_not_available
                            AvailabilityState.UNKNOWN -> R.string.search_availability_location_unknown
                        },
                        availability.location,
                    ),
                )
            },
        )
    }
}

/** A label and its value, read by TalkBack as one item, for example "Verlag, Insel". */
@Composable
private fun DetailRow(label: String, value: String) {
    val overline: (@Composable () -> Unit)? = if (label.isNotBlank()) {
        { Text(label) }
    } else {
        null
    }

    ListItem(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        overlineContent = overline,
        headlineContent = { Text(value) },
    )
}

@Preview(showBackground = true)
@Composable
private fun SearchResultDetailScreenPreview() {
    BtlbTheme(dynamicColor = false) {
        SearchResultDetailScreen(
            state = SearchResultDetailUiState(
                result = SearchResult("1", "Effi Briest", "Fontane, Theodor", "T1", "detail/1", null),
                detail = SearchResultDetail(
                    title = "Effi Briest",
                    author = "Theodor Fontane",
                    fullTitle = null,
                    coverUrl = null,
                    shelfMark = "DE 5 FON",
                    entries = listOf(CatalogEntry("Verlag", "Insel")),
                    hint = null,
                    availabilities = listOf(
                        Availability("Freihand", AvailabilityState.AVAILABLE),
                        Availability("Magazin", AvailabilityState.NOT_AVAILABLE),
                    ),
                    status = AvailabilityStatus.SOME_AVAILABLE,
                ),
            ),
            onBack = {},
            onRetry = {},
        )
    }
}
