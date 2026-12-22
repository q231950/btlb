package dev.neoneon.btlb

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import kotlinx.coroutines.launch

/**
 * The app's only activity, drawn edge to edge (ADR 0002). It shows the app's screens through
 * [BtlbNavigation]: the accounts with their loans, adding and editing accounts, a loan's details,
 * and the search. `btlb://` links open the search with their text (`btlb://search?query=...`), a loan
 * or the accounts, which the home screen widgets open.
 */
class MainActivity : ComponentActivity() {

    /** The link to open, until the navigation has opened it */
    private var link by mutableStateOf<AppLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as BtlbApplication).container
        if (savedInstanceState == null) {
            // A launch, not a rotation, as BTLBAppViewModel counts them on iOS (AppReviewRule)
            container.applicationScope.launch { runCatching { container.appReview.recordLaunch() } }
            // Not after a rotation: the navigation has opened the link before, and keeps its back stack
            link = intent.appLink()
        }
        setContent {
            BtlbTheme {
                BtlbNavigation(
                    container = container,
                    link = link,
                    onLinkOpened = { link = null },
                )
            }
        }
    }

    /** A link while BTLB is open (launchMode singleTask) */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        link = intent.appLink()
    }
}
