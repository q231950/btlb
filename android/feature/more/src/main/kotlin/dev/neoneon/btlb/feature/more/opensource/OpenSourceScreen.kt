package dev.neoneon.btlb.feature.more.opensource

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.more.LinkItem
import dev.neoneon.btlb.feature.more.MoreDependencies
import dev.neoneon.btlb.feature.more.MoreLinks
import dev.neoneon.btlb.feature.more.Paragraph
import dev.neoneon.btlb.feature.more.R
import dev.neoneon.btlb.feature.more.SectionTitle
import dev.neoneon.btlb.feature.more.openUrl
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * Open Source, the counterpart of iOS's `OpenSourceSectionView`: what it means that BTLB is open
 * source, its licence, the GitHub repository, and the third-party licences.
 *
 * @param onOpenUrl opens an address outside the app
 * @param onThirdPartyLicenses opens the list of third-party libraries and their licences
 */
@Composable
fun OpenSourceScreen(
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onThirdPartyLicenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { BackTopBar(title = stringResource(R.string.open_source_title), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            Paragraph(stringResource(R.string.open_source_text))
            SectionTitle(stringResource(R.string.open_source_license))
            LinkItem(
                title = stringResource(R.string.open_source_gpl),
                onClick = { onOpenUrl(MoreLinks.GPL_3) },
                external = true,
            )
            SectionTitle(stringResource(R.string.open_source_links))
            LinkItem(
                title = stringResource(R.string.open_source_repository),
                onClick = { onOpenUrl(MoreLinks.REPOSITORY) },
                external = true,
            )
            LinkItem(
                title = stringResource(R.string.open_source_third_party_licenses),
                onClick = onThirdPartyLicenses,
                external = false,
            )
        }
    }
}

/** Open Source, with the browser for its links */
@Composable
fun OpenSourceRoute(onBack: () -> Unit, onThirdPartyLicenses: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    OpenSourceScreen(
        onBack = onBack,
        onOpenUrl = context::openUrl,
        onThirdPartyLicenses = onThirdPartyLicenses,
        modifier = modifier,
    )
}

/** The third-party libraries with their view model */
@Composable
fun ThirdPartyLicensesRoute(dependencies: MoreDependencies, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: ThirdPartyLicensesViewModel =
        viewModel(factory = ThirdPartyLicensesViewModel.factory(dependencies))
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ThirdPartyLicensesScreen(
        libraries = libraries,
        onBack = onBack,
        onOpenUrl = context::openUrl,
        modifier = modifier,
    )
}

/**
 * The third-party libraries BTLB is built with, each with its version and licences; tapping one
 * opens its licence, or its website if the licence has no address.
 *
 * @param libraries `null` while they are read
 */
@Composable
fun ThirdPartyLicensesScreen(
    libraries: List<ThirdPartyLibrary>?,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { BackTopBar(title = stringResource(R.string.open_source_third_party_licenses), onBack = onBack) },
    ) { padding ->
        if (libraries == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding))
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(libraries, key = { it.id }) { library ->
                    val url = library.licenses.firstNotNullOfOrNull { it.url } ?: library.website
                    val title = listOfNotNull(library.name, library.version).joinToString(" ")
                    val licenses = library.licenses.joinToString { it.name }
                    LinkItem(
                        title = title,
                        supporting = licenses.ifBlank { null },
                        onClick = { url?.let(onOpenUrl) },
                        external = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_arrow_back),
                    contentDescription = stringResource(UiR.string.back),
                )
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun OpenSourceScreenPreview() {
    BtlbTheme(dynamicColor = false) {
        OpenSourceScreen(onBack = {}, onOpenUrl = {}, onThirdPartyLicenses = {})
    }
}
