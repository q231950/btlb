package dev.neoneon.btlb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.neoneon.btlb.core.ui.theme.BtlbTheme

/**
 * The app's only activity, drawn edge to edge (ADR 0002). It shows the app's screens through
 * [BtlbNavigation]: the accounts with their loans, adding and editing accounts, and a loan's
 * details.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as BtlbApplication).container
        setContent {
            BtlbTheme {
                BtlbNavigation(container = container)
            }
        }
    }
}
