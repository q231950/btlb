package dev.neoneon.btlb.core.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * A filled button that shows a spinner next to its label while what it started is running, the
 * counterpart of LibraryUI's `RoundedButton(loading:)` on iOS. It can't be pressed again meanwhile,
 * and TalkBack says "In progress".
 *
 * @param text the label, which stays while the button is in progress
 * @param inProgress whether what the button started is running
 * @param enabled whether the button can be pressed when it isn't in progress
 */
@Composable
fun ProgressButton(
    text: String,
    onClick: () -> Unit,
    inProgress: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val inProgressDescription = stringResource(R.string.progress_button_in_progress)

    Button(
        onClick = onClick,
        enabled = enabled && !inProgress,
        modifier = modifier.semantics {
            if (inProgress) stateDescription = inProgressDescription
        },
    ) {
        if (inProgress) {
            CircularProgressIndicator(
                // The button's state says it, so the spinner isn't read on its own.
                modifier = Modifier
                    .size(ButtonDefaults.IconSize)
                    .clearAndSetSemantics {},
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        }
        Text(text)
    }
}
