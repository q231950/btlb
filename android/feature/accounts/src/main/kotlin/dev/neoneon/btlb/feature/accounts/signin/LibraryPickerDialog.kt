package dev.neoneon.btlb.feature.accounts.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The libraries people can sign in to, one to choose; choosing one closes the dialog, as the
 * library sheet on iOS does.
 */
@Composable
internal fun LibraryPickerDialog(
    libraries: List<Library>,
    selected: Library?,
    onSelect: (Library) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sign_in_libraries)) },
        text = {
            LazyColumn(modifier = Modifier.selectableGroup()) {
                items(libraries) { library ->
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
