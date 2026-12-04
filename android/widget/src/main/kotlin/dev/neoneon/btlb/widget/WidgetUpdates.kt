package dev.neoneon.btlb.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dev.neoneon.btlb.core.model.SignedInAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** The state of the widgets now, read from Room */
suspend fun WidgetDependencies.currentWidgetState(): WidgetState =
    WidgetState.of(accountRepository.observeAccounts().first(), LocalDate.now(clock))

/**
 * The state of the widgets every time it changes: after an update of the accounts, a renewal,
 * adding, activating, deactivating or deleting an account, and when the day changes.
 *
 * Everything that changes loans writes to Room, whoever does it (screens, the background refresh,
 * the buttons of notifications), so following Room covers refreshes and renewals from everywhere.
 */
fun widgetStates(accounts: Flow<List<SignedInAccount>>, clock: Clock): Flow<WidgetState> =
    accounts
        .map { WidgetState.of(it, LocalDate.now(clock)) }
        .distinctUntilChanged()

/**
 * Updates all of BTLB's widgets whenever [widgetStates] changes, until cancelled. Called once, when
 * the process starts (BtlbApplication). A widget that can't be updated is left as it was; the next
 * change tries again.
 */
suspend fun WidgetDependencies.updateWidgetsOnChanges(context: Context) {
    widgetStates(accountRepository.observeAccounts(), clock).collect {
        try {
            BtlbWidget().updateAll(context.applicationContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Widgets are a nicety; the accounts are stored all the same.
        }
    }
}
