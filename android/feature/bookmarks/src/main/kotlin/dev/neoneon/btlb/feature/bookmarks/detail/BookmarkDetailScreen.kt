package dev.neoneon.btlb.feature.bookmarks.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.toBibliographicRecord
import dev.neoneon.btlb.core.ui.export.ExportMenu
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.bookmarks.BookmarksDependencies
import dev.neoneon.btlb.feature.bookmarks.R
import java.time.Instant
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The saved details of the bookmark with the given ID, with its own view model.
 *
 * @param onBack goes back to the list; also when the bookmark was removed
 */
@Composable
fun BookmarkDetailRoute(
    bookmarkId: Long,
    dependencies: BookmarksDependencies,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: BookmarkDetailViewModel =
        viewModel(factory = BookmarkDetailViewModel.factory(bookmarkId, dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Once the bookmark that was shown is gone (removed here), there is nothing left to show
    var wasShown by rememberSaveable { mutableStateOf(false) }
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(state) {
        when (state) {
            is BookmarkDetailUiState.Loaded -> wasShown = true
            BookmarkDetailUiState.NotFound -> if (wasShown) currentOnBack()
            BookmarkDetailUiState.Loading -> Unit
        }
    }

    BookmarkDetailScreen(
        state = state,
        onBack = onBack,
        onDeleteRequested = viewModel::onDeleteRequested,
        onDeleteCancelled = viewModel::onDeleteCancelled,
        onDeleteConfirmed = viewModel::onDeleteConfirmed,
        modifier = modifier,
    )
}

/**
 * A bookmark as it was saved, the counterpart of iOS's `BookmarkDetailView`: the cover, title and
 * author, the library, and what the library said about the item. The top bar exports the bookmark
 * (Text, Markdown, RIS) and "Delete Bookmark" asks for a confirmation first.
 */
@Composable
fun BookmarkDetailScreen(
    state: BookmarkDetailUiState,
    onBack: () -> Unit,
    onDeleteRequested: () -> Unit,
    onDeleteCancelled: () -> Unit,
    onDeleteConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded = state as? BookmarkDetailUiState.Loaded

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    if (loaded != null) {
                        Text(loaded.bookmark.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_arrow_back),
                            contentDescription = stringResource(UiR.string.back),
                        )
                    }
                },
                actions = {
                    if (loaded != null) {
                        val records = remember(loaded.bookmark, loaded.libraryName) {
                            listOf(loaded.bookmark.toBibliographicRecord(loaded.libraryName))
                        }
                        ExportMenu(name = loaded.bookmark.title, records = records)
                        IconButton(onClick = onDeleteRequested) {
                            Icon(
                                painter = painterResource(UiR.drawable.ic_delete),
                                contentDescription = stringResource(R.string.bookmark_delete),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (state) {
            // Reading the bookmark takes a moment.
            BookmarkDetailUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
            BookmarkDetailUiState.NotFound -> Text(
                text = stringResource(R.string.bookmark_not_found),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .padding(padding)
                    .padding(16.dp),
            )
            is BookmarkDetailUiState.Loaded -> BookmarkDetails(
                state = state,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        }
    }

    if (loaded?.showsDeleteConfirmation == true) {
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

@Composable
private fun BookmarkDetails(state: BookmarkDetailUiState.Loaded, modifier: Modifier = Modifier) {
    val bookmark = state.bookmark

    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        bookmark.imageUrl?.let { url ->
            // Decoration, the title follows; TalkBack would otherwise read the cover as "image".
            AsyncImage(
                model = url,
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
                text = bookmark.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            bookmark.author?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HorizontalDivider()

        state.libraryName?.let { DetailRow(label = stringResource(R.string.bookmark_library), value = it) }
        // What the library said, in its order; then what the bookmark knows beyond it, unless the
        // library said it already
        bookmark.infos.filter { it.value.isNotBlank() }.forEach { DetailRow(label = it.label, value = it.value) }
        listOf(
            R.string.bookmark_shelf_mark to bookmark.shelfMark,
            R.string.bookmark_barcode to bookmark.barcode,
            R.string.bookmark_isbn to bookmark.isbn,
        ).forEach { (label, value) ->
            if (!value.isNullOrBlank() && bookmark.infos.none { it.value == value }) {
                DetailRow(label = stringResource(label), value = value)
            }
        }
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
private fun BookmarkDetailScreenPreview() {
    BtlbTheme(dynamicColor = false) {
        BookmarkDetailScreen(
            state = BookmarkDetailUiState.Loaded(
                bookmark = Bookmark(
                    id = 1,
                    identifier = "M1",
                    libraryIdentifier = "BERLIN",
                    title = "Effi Briest",
                    author = "Theodor Fontane",
                    barcode = "M1",
                    isbn = null,
                    shelfMark = "DE 5 FON",
                    imageUrl = null,
                    createdAt = Instant.EPOCH,
                    source = BookmarkSource.LOAN,
                    infos = listOf(CatalogEntry("Standort", "Freihand")),
                ),
                libraryName = "Berlin",
            ),
            onBack = {},
            onDeleteRequested = {},
            onDeleteCancelled = {},
            onDeleteConfirmed = {},
        )
    }
}
