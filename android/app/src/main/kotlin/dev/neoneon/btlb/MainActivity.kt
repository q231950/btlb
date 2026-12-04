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
 * and the search. `btlb://search?query=...` links open the search with their text.
 */
class MainActivity : ComponentActivity() {

    /** The search link to open, until the navigation has opened it */
    private var searchLink by mutableStateOf<SearchLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as BtlbApplication).container
        if (savedInstanceState == null) {
            // A launch, not a rotation, as BTLBAppViewModel counts them on iOS (AppReviewRule)
            container.applicationScope.launch { runCatching { container.appReview.recordLaunch() } }
            // Not after a rotation: the navigation has opened the link before, and keeps its back stack
            searchLink = intent.searchLink()
        }
        setContent {
            BtlbTheme {
                BtlbNavigation(
                    container = container,
                    searchLink = searchLink,
                    onSearchLinkOpened = { searchLink = null },
                )
            }
        }
    }

    /** A link while BTLB is open (launchMode singleTask) */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        searchLink = intent.searchLink()
    }
}
