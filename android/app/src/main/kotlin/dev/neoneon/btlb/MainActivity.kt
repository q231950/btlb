package dev.neoneon.btlb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.AccountsRoot

/**
 * The app's only activity, drawn edge to edge (ADR 0002). In Step 1 it shows the sign-in form or
 * the account with its loans.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as BtlbApplication).container
        setContent {
            BtlbTheme {
                AccountsRoot(dependencies = container)
            }
        }
    }
}
