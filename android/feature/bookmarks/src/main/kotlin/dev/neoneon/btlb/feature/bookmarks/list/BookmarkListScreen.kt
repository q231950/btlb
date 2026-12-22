package dev.neoneon.btlb.feature.bookmarks.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.toBibliographicRecord
import dev.neoneon.btlb.core.ui.export.ExportMenu
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.bookmarks.BookmarksDependencies
import dev.neoneon.btlb.feature.bookmarks.R
import java.time.Instant
import dev.neoneon.btlb.core.ui.R as UiR

/** The test tag of the swipeable row of the bookmark with the given ID */
fun bookmarkRowTestTag(bookmarkId: Long): String = "bookmarkRow-$bookmarkId"

/**
 * The bookmarks destination with its own view model.
 *
 * @param onBookmarkClick opens the saved details of the bookmark with the given ID
 */
@Composable
fun BookmarkListRoute(
    dependencies: BookmarksDependencies,
    onBookmarkClick: (bookmarkId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: BookmarkListViewModel = viewModel(factory = BookmarkListViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BookmarkListScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onBookmarkClick = onBookmarkClick,
        onDeleteRequested = viewModel::onDeleteRequested,
        onDeleteCancelled = viewModel::onDeleteCancelled,
        onDeleteConfirmed = viewModel::onDeleteConfirmed,
        modifier = modifier,
    )
}

/**
 * The bookmarks, the counterpart of iOS's bookmark list: each with its title, author (or shelf
 * mark, or barcode), library and where it comes from, filtered by what is typed. Swiping a
 * bookmark away asks for a confirmation first; TalkBack offers "Delete Bookmark" as an action of
 * the row instead of the swipe. The top bar exports the bookmarks in the list, that is, those that
 * match the filter (Text, Markdown, RIS).
 */
@Composable
fun BookmarkListScreen(
    state: BookmarkListUiState,
    onQueryChange: (String) -> Unit,
    onBookmarkClick: (bookmarkId: Long) -> Unit,
    onDeleteRequested: (Bookmark) -> Unit,
    onDeleteCancelled: () -> Unit,
    onDeleteConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            val title = stringResource(R.string.bookmarks_title)
            TopAppBar(
                title = { Text(title) },
                actions = {
                    if (state.hasBookmarks) {
                        val records = remember(state.bookmarks, state.libraryNames) {
                            state.bookmarks.map { it.toBibliographicRecord(state.libraryNames[it.libraryIdentifier]) }
                        }
                        ExportMenu(name = title, records = records)
                    }
                },
            )
        },
    ) { padding ->
        val content = Modifier
            .fillMaxSize()
            .padding(padding)

        when {
            // Reading the database takes a moment; an empty screen avoids flashing the hint.
            state.isLoading -> Box(content)
            !state.hasBookmarks -> Text(
                text = stringResource(R.string.bookmarks_empty_hint),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = content.padding(32.dp),
            )
            else -> Column(modifier = content) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    label = { Text(stringResource(R.string.bookmarks_filter)) },
                    singleLine = true,
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    painter = painterResource(UiR.drawable.ic_close),
                                    contentDescription = stringResource(R.string.bookmarks_filter_clear),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (state.bookmarks.isEmpty()) {
                    NoMatches()
                } else {
                    BookmarkList(
                        state = state,
                        onBookmarkClick = onBookmarkClick,
                        onDeleteRequested = onDeleteRequested,
                    )
                }
            }
        }
    }

    state.pendingDeletion?.let {
        AlertDialog(
            onDismissRequest = onDeleteCancelled,
            title = { Text(stringResource(R.string.bookmark_delete_confirmation_title)) },
            confirmButton = {
                TextButton(onClick = onDeleteConfirmed) { Text(stringResource(R.string.bookmark_delete)) }
            },
            dismissButton = {
                TextButton(onClick = onDeleteCancelled) { Text(stringResource(UiR.string.cancel)) }
            },
        )
    }
}

/** The filter finds nothing; TalkBack says so when it appears, as VoiceOver does on iOS. */
@Composable
private fun NoMatches() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 16.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.bookmarks_no_matches),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.bookmarks_no_match_hint),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun BookmarkList(
    state: BookmarkListUiState,
    onBookmarkClick: (bookmarkId: Long) -> Unit,
    onDeleteRequested: (Bookmark) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(state.bookmarks, key = { it.id }) { bookmark ->
            SwipeToDelete(
                onSwiped = { onDeleteRequested(bookmark) },
                modifier = Modifier.testTag(bookmarkRowTestTag(bookmark.id)),
            ) {
                BookmarkRow(
                    bookmark = bookmark,
                    libraryName = state.libraryNames[bookmark.libraryIdentifier],
                    onClick = { onBookmarkClick(bookmark.id) },
                    onDelete = { onDeleteRequested(bookmark) },
                )
            }
            HorizontalDivider()
        }
    }
}

/**
 * Swiping the row from the end asks to delete it; the row itself stays, as the confirmation comes
 * first.
 */
@Composable
private fun SwipeToDelete(
    onSwiped: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val currentOnSwiped by rememberUpdatedState(onSwiped)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) currentOnSwiped()
            // Never dismissed here: the list drops the row once the bookmark is removed
            false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                // The row's action says it; this is for the swipe
                Icon(
                    painter = painterResource(UiR.drawable.ic_delete),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) { content() }
    }
}

/**
 * A bookmark in the list: its cover if it has one, title, author (or shelf mark, or barcode),
 * library and a badge that says where it comes from, read by TalkBack as one item.
 */
@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    libraryName: String?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deleteLabel = stringResource(R.string.bookmark_delete)
    val sourceText = stringResource(
        when (bookmark.source) {
            BookmarkSource.LOAN -> R.string.bookmark_from_loan
            BookmarkSource.SEARCH_RESULT -> R.string.bookmark_from_search
        },
    )
    val cover: (@Composable () -> Unit)? = if (bookmark.imageUrl != null) {
        {
            // Decoration; the title follows.
            AsyncImage(
                model = bookmark.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 48.dp, height = 64.dp),
            )
        }
    } else {
        null
    }

    ListItem(
        modifier = modifier
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(label = deleteLabel) {
                        onDelete()
                        true
                    },
                )
            }
            .clickable(onClick = onClick),
        leadingContent = cover,
        headlineContent = { Text(bookmark.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column {
                bookmark.description?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                libraryName?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        },
        trailingContent = {
            // The badge says where the bookmark comes from, in words for TalkBack
            Icon(
                painter = painterResource(
                    when (bookmark.source) {
                        BookmarkSource.LOAN -> UiR.drawable.ic_book
                        BookmarkSource.SEARCH_RESULT -> UiR.drawable.ic_search
                    },
                ),
                contentDescription = sourceText,
            )
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun BookmarkListScreenPreview() {
    val bookmarks = listOf(
        Bookmark(
            id = 1, identifier = "M1", libraryIdentifier = "BERLIN", title = "Effi Briest",
            author = "Theodor Fontane", barcode = "M1", isbn = null, shelfMark = "DE 5 FON",
            imageUrl = null, createdAt = Instant.EPOCH, source = BookmarkSource.LOAN, infos = emptyList(),
        ),
        Bookmark(
            id = 2, identifier = "T2", libraryIdentifier = "BERLIN", title = "Faust",
            author = "Johann Wolfgang von Goethe", barcode = null, isbn = "T2", shelfMark = null,
            imageUrl = null, createdAt = Instant.EPOCH, source = BookmarkSource.SEARCH_RESULT, infos = emptyList(),
        ),
    )
    BtlbTheme(dynamicColor = false) {
        BookmarkListScreen(
            state = BookmarkListUiState(
                isLoading = false,
                bookmarks = bookmarks,
                hasBookmarks = true,
                libraryNames = mapOf("BERLIN" to "Berlin"),
            ),
            onQueryChange = {},
            onBookmarkClick = {},
            onDeleteRequested = {},
            onDeleteCancelled = {},
            onDeleteConfirmed = {},
        )
    }
}
