package dev.neoneon.btlb.background

import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import java.time.Clock

/**
 * What the background work needs from the app's container (manual dependency injection, ADR 0004):
 * the same repository and settings as the screens. The app's `AppContainer` implements it; tests
 * pass their own with fakes.
 */
interface BackgroundDependencies {

    val accountRepository: AccountRepository

    val reminderSettings: ReminderSettingsStore

    val clock: Clock

    val notifier: Notifier

    val reminderPoster: ReminderPoster

    val backgroundWork: BackgroundWork
}
