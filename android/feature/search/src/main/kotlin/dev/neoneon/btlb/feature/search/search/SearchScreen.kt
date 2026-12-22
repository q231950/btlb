package dev.neoneon.btlb.feature.search.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.SearchHistoryEntry
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.search.R
import dev.neoneon.btlb.feature.search.SearchDependencies
import dev.neoneon.btlb.feature.search.searchText
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * A search that was asked for from outside the screen, for example by a `btlb://search?query=...`
 * link. A new link has a new [id], so the same text can be searched again.
 */
data class SearchLaunchQuery(val text: String, val id: Long)

/**
 * The search destination with its own view model.
 *
 * @param launchQuery a search to start when the screen is shown, once per [SearchLaunchQuery.id]
 * @param onResultClick opens a result's details; gets the result and the identifier of the library
 * it was found in
 */
@Composable
fun SearchRoute(
    dependencies: SearchDependencies,
    onResultClick: (result: SearchResult, libraryIdentifier: String) -> Unit,
    modifier: Modifier = Modifier,
    launchQuery: SearchLaunchQuery? = null,
) {
    val viewModel: SearchViewModel = viewModel(factory = SearchViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Once per link, also across rotation and process death
    var handledLaunchId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(launchQuery) {
        if (launchQuery != null && handledLaunchId != launchQuery.id) {
            handledLaunchId = launchQuery.id
            viewModel.search(launchQuery.text)
        }
    }

    SearchScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onSearch = viewModel::onSearch,
        onSuggestionClick = { viewModel.search(it.term) },
        onDeleteSuggestion = viewModel::onDeleteSuggestion,
        onLibrarySelected = viewModel::onLibrarySelected,
        onLoadMore = viewModel::onLoadMore,
        onResultClick = onResultClick,
        modifier = modifier,
    )
}

/**
 * Search, the counterpart of iOS's search tab: a Material 3 search bar with the recent searches as
 * suggestions, a button to choose the library, and below the results, which load page by page as
 * the list is scrolled.
 *
 * TalkBack reads how many results were found when they appear, as VoiceOver announces them on iOS.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSuggestionClick: (SearchHistoryEntry) -> Unit,
    onDeleteSuggestion: (SearchHistoryEntry) -> Unit,
    onLibrarySelected: (Library) -> Unit,
    onLoadMore: () -> Unit,
    onResultClick: (result: SearchResult, libraryIdentifier: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showsLibraries by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.search_title)) },
                actions = {
                    IconButton(onClick = { showsLibraries = true }, enabled = state.libraries.isNotEmpty()) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_account_balance),
                            contentDescription = stringResource(R.string.search_library_button),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SearchBar(
                inputField = {
                    SearchBarDefaults.InputField(
                        query = state.query,
                        onQueryChange = onQueryChange,
                        onSearch = {
                            expanded = false
                            onSearch()
                        },
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        placeholder = {
                            Text(stringResource(R.string.search_placeholder, state.library?.name.orEmpty()))
                        },
                        leadingIcon = {
                            Icon(painterResource(UiR.drawable.ic_search), contentDescription = null)
                        },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(
                                        painter = painterResource(UiR.drawable.ic_close),
                                        contentDescription = stringResource(R.string.search_clear),
                                    )
                                }
                            }
                        },
                    )
                },
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Suggestions(
                    suggestions = state.suggestions,
                    onClick = {
                        expanded = false
                        onSuggestionClick(it)
                    },
                    onDelete = onDeleteSuggestion,
                )
            }

            when (val results = state.results) {
                SearchResultsState.Idle -> if (state.hasHistory) {
                    Suggestions(
                        suggestions = state.suggestions,
                        onClick = onSuggestionClick,
                        onDelete = onDeleteSuggestion,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.search_welcome),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    )
                }
                SearchResultsState.Searching -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val description = stringResource(R.string.search_searching)
                    CircularProgressIndicator(
                        modifier = Modifier.semantics { contentDescription = description },
                    )
                }
                is SearchResultsState.Failed -> SearchFailure(results, onRetry = onSearch)
                is SearchResultsState.Loaded -> SearchResults(
                    results = results,
                    onLoadMore = onLoadMore,
                    onResultClick = { onResultClick(it, results.libraryIdentifier) },
                )
            }
        }
    }

    if (showsLibraries) {
        LibraryChoiceDialog(
            libraries = state.libraries,
            selected = state.library,
            onSelect = {
                showsLibraries = false
                onLibrarySelected(it)
            },
            onDismiss = { showsLibraries = false },
        )
    }
}

/** The recent searches, newest first; each can be searched again or deleted. */
@Composable
private fun Suggestions(
    suggestions: List<SearchHistoryEntry>,
    onClick: (SearchHistoryEntry) -> Unit,
    onDelete: (SearchHistoryEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        if (suggestions.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.search_recent_searches),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .semantics { heading() },
                )
            }
        }
        items(suggestions, key = { it.term }) { entry ->
            ListItem(
                modifier = Modifier.clickable { onClick(entry) },
                leadingContent = {
                    Icon(painterResource(UiR.drawable.ic_history), contentDescription = null)
                },
                headlineContent = { Text(entry.term, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = {
                    Text(pluralStringResource(R.plurals.search_hits, entry.resultCount, entry.resultCount))
                },
                trailingContent = {
                    IconButton(onClick = { onDelete(entry) }) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_close),
                            contentDescription = stringResource(R.string.search_delete_history_entry, entry.term),
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun SearchFailure(failure: SearchResultsState.Failed, onRetry: () -> Unit) {
    val text = failure.error.searchText()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(text.title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(text.message), style = MaterialTheme.typography.bodyMedium)
    }
    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.search_try_again))
    }
}

/** The results with how many there are on top; the next page loads when the end is near. */
@Composable
private fun SearchResults(
    results: SearchResultsState.Loaded,
    onLoadMore: () -> Unit,
    onResultClick: (SearchResult) -> Unit,
) {
    val listState = rememberLazyListState()
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)

    // iOS loads more when the fifth item from the end shows
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - LOAD_MORE_THRESHOLD
        }
    }
    // A page that failed is only tried again with the button, not over and over
    LaunchedEffect(nearEnd, results.results.size, results.canLoadMore, results.loadMoreFailed) {
        if (nearEnd && results.canLoadMore && !results.loadMoreFailed) currentOnLoadMore()
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item {
            val header = if (results.results.isEmpty() && results.resultCount == 0) {
                stringResource(R.string.search_no_results, results.text)
            } else {
                pluralStringResource(
                    R.plurals.search_results_header,
                    results.resultCount,
                    results.resultCount,
                    results.text,
                )
            }
            Text(
                text = header,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        items(results.results, key = { it.identifier }) { result ->
            SearchResultRow(result = result, onClick = { onResultClick(result) })
            HorizontalDivider()
        }
        if (results.isLoadingMore) {
            item {
                val description = stringResource(R.string.search_loading_more)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(32.dp)
                            .semantics { contentDescription = description },
                    )
                }
            }
        }
        if (results.loadMoreFailed) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.search_load_more_failed))
                    Button(onClick = onLoadMore) { Text(stringResource(R.string.search_try_again)) }
                }
            }
        }
    }
}

/** A result: its cover if there is one, its title and its author. */
@Composable
private fun SearchResultRow(result: SearchResult, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cover: (@Composable () -> Unit)? = if (result.coverUrl != null) {
        {
            // Decoration; the title follows.
            AsyncImage(
                model = result.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 48.dp, height = 64.dp),
            )
        }
    } else {
        null
    }
    val author: (@Composable () -> Unit)? = if (result.subtitle.isNotBlank()) {
        { Text(result.subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    } else {
        null
    }

    ListItem(
        modifier = modifier.clickable(onClick = onClick),
        leadingContent = cover,
        headlineContent = { Text(result.title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        supportingContent = author,
    )
}

/** The libraries that can be searched, one to choose; choosing one closes the dialog. */
@Composable
private fun LibraryChoiceDialog(
    libraries: List<Library>,
    selected: Library?,
    onSelect: (Library) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_libraries)) },
        text = {
            LazyColumn(modifier = Modifier.selectableGroup()) {
                items(libraries, key = { it.identifier }) { library ->
                    val isSelected = library.identifier == selected?.identifier
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelect(library) },
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // The row is the radio button for TalkBack; this only shows it.
                        RadioButton(selected = isSelected, onClick = null)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(library.name, style = MaterialTheme.typography.bodyLarge)
                            if (library.subtitle.isNotBlank()) {
                                Text(
                                    text = library.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(UiR.string.cancel)) }
        },
    )
}

/** How near the end of the list the next page is loaded, in items, like iOS */
private const val LOAD_MORE_THRESHOLD = 5

@Preview(showBackground = true)
@Composable
private fun SearchScreenPreview() {
    val berlin = Library("BERLIN", "Berlin", "Staatsbibliothek Preußischer Kulturbesitz", true, true)
    BtlbTheme(dynamicColor = false) {
        SearchScreen(
            state = SearchUiState(
                query = "effi briest",
                libraries = listOf(berlin),
                library = berlin,
                hasHistory = true,
                results = SearchResultsState.Loaded(
                    text = "effi briest",
                    libraryIdentifier = "BERLIN",
                    results = listOf(
                        SearchResult("1", "Effi Briest", "Fontane, Theodor", "T1", "detail/1", null),
                        SearchResult("2", "Effi Briest : Roman", "Fontane, Theodor", "T2", "detail/2", null),
                    ),
                    resultCount = 42,
                    canLoadMore = true,
                ),
            ),
            onQueryChange = {},
            onSearch = {},
            onSuggestionClick = {},
            onDeleteSuggestion = {},
            onLibrarySelected = {},
            onLoadMore = {},
            onResultClick = { _, _ -> },
        )
    }
}
