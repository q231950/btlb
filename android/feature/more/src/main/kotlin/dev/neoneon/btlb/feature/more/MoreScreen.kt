package dev.neoneon.btlb.feature.more

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.neoneon.btlb.core.ui.theme.BtlbTheme

/**
 * The More tab, iOS's `MoreList`: Settings, About and Open Source.
 */
@Composable
fun MoreScreen(
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onOpenSource: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.more_title)) }) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LinkItem(title = stringResource(R.string.settings_title), onClick = onSettings, external = false)
            LinkItem(title = stringResource(R.string.about_title), onClick = onAbout, external = false)
            LinkItem(title = stringResource(R.string.open_source_title), onClick = onOpenSource, external = false)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MoreScreenPreview() {
    BtlbTheme(dynamicColor = false) {
        MoreScreen(onSettings = {}, onAbout = {}, onOpenSource = {})
    }
}
