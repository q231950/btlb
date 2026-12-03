package dev.neoneon.btlb.feature.more.about

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.more.LinkItem
import dev.neoneon.btlb.feature.more.MoreDependencies
import dev.neoneon.btlb.feature.more.MoreLinks
import dev.neoneon.btlb.feature.more.Paragraph
import dev.neoneon.btlb.feature.more.R
import dev.neoneon.btlb.feature.more.SectionTitle
import dev.neoneon.btlb.feature.more.openPlayStore
import dev.neoneon.btlb.feature.more.openUrl
import dev.neoneon.btlb.core.ui.R as UiR

/** About with its view model, which reads the supported libraries from paper */
@Composable
fun AboutRoute(
    dependencies: MoreDependencies,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: AboutViewModel = viewModel(factory = AboutViewModel.factory(dependencies))
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AboutScreen(
        libraries = libraries,
        onBack = onBack,
        onRate = context::openPlayStore,
        onPrivacyPolicy = { context.openUrl(MoreLinks.PRIVACY_POLICY) },
        modifier = modifier,
    )
}

/**
 * About, the counterpart of iOS's `AboutSectionView`, with its texts: what BTLB is, "Rate BTLB",
 * the libraries' contents, privacy (with a note that all data stays on this device and isn't
 * backed up, ADR 0010, and the privacy policy), the supported libraries and security. iOS's
 * Shortcuts link comes with the launcher shortcuts (Step 10 of the plan).
 *
 * @param onRate opens BTLB in the Play Store, iOS's "Write a review"
 */
@Composable
fun AboutScreen(
    libraries: SupportedLibraries,
    onBack: () -> Unit,
    onRate: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_arrow_back),
                            contentDescription = stringResource(UiR.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            item {
                Text(
                    text = stringResource(R.string.about_made_with_love),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(16.dp)
                        .semantics { heading() },
                )
                Paragraph(stringResource(R.string.about_text))
                Button(
                    onClick = onRate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text(stringResource(R.string.about_rate))
                }
            }
            item {
                SectionTitle(stringResource(R.string.about_contents_title))
                Paragraph(stringResource(R.string.about_contents_text))
            }
            item {
                SectionTitle(stringResource(R.string.about_privacy_title))
                Paragraph(stringResource(R.string.about_privacy_text))
                Paragraph(stringResource(R.string.about_privacy_on_device))
                LinkItem(
                    title = stringResource(R.string.about_privacy_policy),
                    onClick = onPrivacyPolicy,
                    external = true,
                )
            }
            item {
                SectionTitle(stringResource(R.string.about_libraries_title))
            }
            when (libraries) {
                SupportedLibraries.Loading -> item { Box(modifier = Modifier.padding(16.dp)) }
                SupportedLibraries.Unavailable -> Unit
                is SupportedLibraries.Loaded -> items(libraries.libraries, key = { it.identifier }) { library ->
                    LibraryItem(library)
                }
            }
            item {
                Paragraph(stringResource(R.string.about_libraries_text))
            }
            item {
                SectionTitle(stringResource(R.string.about_security_title))
                Paragraph(stringResource(R.string.about_security_text), modifier = Modifier.padding(bottom = 16.dp))
            }
        }
    }
}

/** A supported library, read by TalkBack as one item */
@Composable
private fun LibraryItem(library: Library) {
    val subtitle: (@Composable () -> Unit)? = if (library.subtitle.isNotBlank()) {
        { Text(library.subtitle) }
    } else {
        null
    }
    ListItem(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        headlineContent = { Text(library.name) },
        supportingContent = subtitle,
    )
}

@Preview(showBackground = true)
@Composable
private fun AboutScreenPreview() {
    BtlbTheme(dynamicColor = false) {
        AboutScreen(
            libraries = SupportedLibraries.Loaded(
                listOf(
                    Library(
                        identifier = "HAMBURGPUBLIC",
                        name = "Hamburg",
                        subtitle = "Bücherhallen Hamburg",
                        enabledForLogin = true,
                        enabledForSearch = true,
                    ),
                ),
            ),
            onBack = {},
            onRate = {},
            onPrivacyPolicy = {},
        )
    }
}
