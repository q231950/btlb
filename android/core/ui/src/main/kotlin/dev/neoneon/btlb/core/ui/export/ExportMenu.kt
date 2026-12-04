package dev.neoneon.btlb.core.ui.export

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.neoneon.btlb.core.model.BibliographicRecord
import dev.neoneon.btlb.core.model.ExportFormat
import dev.neoneon.btlb.core.ui.R

/**
 * The export button of the top app bar, like iOS's `BibliographyExportMenu`: it offers Text,
 * Markdown and "RIS (Citavi, Zotero)", and then Android's share sheet with the records in that
 * format. It is disabled without records.
 *
 * @param name what is exported, which names the share and the RIS file
 * @param records what is exported
 */
@Composable
fun ExportMenu(
    name: String,
    records: List<BibliographicRecord>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val exporter = remember(context) { BibliographyExporter(context) }

    ExportMenuButton(
        onExport = { format -> exporter.share(format, name, records) },
        modifier = modifier,
        enabled = records.isNotEmpty(),
    )
}

/**
 * The button and its menu without the sharing, for [ExportMenu] and for tests.
 *
 * @param onExport the format that was chosen
 */
@Composable
fun ExportMenuButton(
    onExport: (ExportFormat) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(onClick = { isExpanded = true }, enabled = enabled) {
            Icon(
                painter = painterResource(R.drawable.ic_share),
                contentDescription = stringResource(R.string.export_menu),
            )
        }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export_format_text)) },
                onClick = {
                    isExpanded = false
                    onExport(ExportFormat.TEXT)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export_format_markdown)) },
                onClick = {
                    isExpanded = false
                    onExport(ExportFormat.MARKDOWN)
                },
            )

            // iOS gives RIS an accessibility hint: what it imports into
            val ris = stringResource(R.string.export_format_ris)
            val hint = stringResource(R.string.export_format_ris_hint)
            DropdownMenuItem(
                text = { Text(ris) },
                onClick = {
                    isExpanded = false
                    onExport(ExportFormat.RIS)
                },
                modifier = Modifier.semantics { contentDescription = "$ris. $hint" },
            )
        }
    }
}
