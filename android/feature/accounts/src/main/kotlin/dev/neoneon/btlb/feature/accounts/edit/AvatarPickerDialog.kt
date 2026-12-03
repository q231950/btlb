package dev.neoneon.btlb.feature.accounts.edit

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.ui.AvatarImage
import dev.neoneon.btlb.core.ui.nameRes
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.R
import dev.neoneon.btlb.core.ui.R as UiR

/** Avatars per row of the picker; the 12 avatars make 4 full rows */
private const val AVATARS_PER_ROW = 3

/**
 * The avatars in a grid, one to choose, as `AvatarSelectionGridView` on iOS; choosing one closes
 * the dialog. Each avatar is a radio button that TalkBack reads with its name, for example
 * "Reading Cat".
 */
@Composable
internal fun AvatarPickerDialog(
    selected: Avatar,
    onSelect: (Avatar) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.avatars_title)) },
        text = {
            // Not a lazy grid: 12 avatars need no laziness, and the dialog measures its content.
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Avatar.entries.chunked(AVATARS_PER_ROW).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        row.forEach { avatar ->
                            AvatarOption(
                                avatar = avatar,
                                isSelected = avatar == selected,
                                onClick = { onSelect(avatar) },
                            )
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

@Composable
private fun AvatarOption(avatar: Avatar, isSelected: Boolean, onClick: () -> Unit) {
    val name = stringResource(avatar.nameRes)
    val ring = if (isSelected) {
        Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .then(ring)
            .padding(6.dp)
            .semantics { contentDescription = name },
    ) {
        AvatarImage(avatar = avatar, size = 64.dp)
    }
}

@Preview
@Composable
private fun AvatarPickerDialogPreview() {
    BtlbTheme(dynamicColor = false) {
        AvatarPickerDialog(selected = Avatar.FOX, onSelect = {}, onDismiss = {})
    }
}
