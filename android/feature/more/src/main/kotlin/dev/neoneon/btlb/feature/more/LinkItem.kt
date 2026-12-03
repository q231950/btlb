package dev.neoneon.btlb.feature.more

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * A row that opens [onClick], with the icon of a link that leaves the app ([external]) or of a
 * screen in the app.
 */
@Composable
internal fun LinkItem(
    title: String,
    onClick: () -> Unit,
    external: Boolean,
    supporting: String? = null,
) {
    val supportingContent: (@Composable () -> Unit)? = if (supporting != null) {
        { Text(supporting) }
    } else {
        null
    }
    ListItem(
        modifier = Modifier.clickable(
            role = if (external) Role.Button else null,
            onClick = onClick,
        ),
        headlineContent = { Text(title) },
        supportingContent = supportingContent,
        trailingContent = {
            // Decoration: the row's text says where it goes.
            Icon(
                painter = painterResource(if (external) UiR.drawable.ic_open_in_new else UiR.drawable.ic_chevron_right),
                contentDescription = null,
            )
        },
    )
}

/** A section's title, a heading for TalkBack */
@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

/** A paragraph of text in a section */
@Composable
internal fun Paragraph(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Opens the address in the browser or the app that handles it; does nothing if there is none. */
internal fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // No browser; nothing to open it with.
    }
}

/**
 * Opens BTLB in the Play Store app to rate it, or on the Play Store's website without the app,
 * as iOS opens the App Store's review page.
 */
internal fun Context.openPlayStore() {
    try {
        startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                .setPackage("com.android.vending")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (e: ActivityNotFoundException) {
        openUrl(MoreLinks.PLAY_STORE)
    }
}
