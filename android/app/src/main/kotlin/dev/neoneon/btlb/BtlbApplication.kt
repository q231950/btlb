package dev.neoneon.btlb

import android.app.Application
import androidx.work.Configuration
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.widget.WidgetDependencies
import dev.neoneon.btlb.widget.WidgetDependenciesProvider
import dev.neoneon.btlb.widget.updateWidgetsOnChanges
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * BTLB's application, which owns the [AppContainer] (ADR 0004) and gives WorkManager its
 * configuration with the app's worker factory. WorkManager initialises itself on first use with it,
 * so its default initialiser is removed in the manifest.
 *
 * When the process starts, the background work is enqueued (again, if it drifted, ADR 0009), and
 * from then on the reminders of today follow changes of the loans (updates, renewals, accounts
 * added or deleted) and of the settings, and the home screen widgets follow changes of the accounts
 * and loans, whoever makes them: screens, background refreshes and the buttons of notifications.
 */
class BtlbApplication : Application(), Configuration.Provider, WidgetDependenciesProvider {

    /** The app's dependencies, made on first use, so starting the process stays quick */
    val container: AppContainer by lazy { AppContainer(this) }

    /** What home screen widgets read, which Android makes without the app's help */
    override val widgetDependencies: WidgetDependencies get() = container

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(container.workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        container.notifier.createChannels()
        followSettingsAndLoans()
    }

    private fun followSettingsAndLoans() {
        val scope = container.applicationScope
        val settings = container.reminderSettings.settings

        scope.launch {
            settings.map { it.preferredHour }.distinctUntilChanged().collect { hour ->
                container.backgroundWork.schedule(hour)
            }
        }
        scope.launch {
            settings.drop(1).collect { container.backgroundWork.postRemindersSoon() }
        }
        scope.launch {
            container.accountRepository.observeAccounts()
                .map { accounts ->
                    accounts.filter { it.isActive }.flatMap { it.account.loans }.map(Loan::remindedOf)
                }
                .distinctUntilChanged()
                .drop(1)
                .collect { container.backgroundWork.postRemindersSoon() }
        }
        scope.launch { container.updateWidgetsOnChanges(this@BtlbApplication) }
    }
}

/** What a loan's reminders depend on */
private data class RemindedOf(val title: String, val dueDate: LocalDate?, val canRenew: Boolean)

private fun Loan.remindedOf() = RemindedOf(title, dueDate, canRenew)
