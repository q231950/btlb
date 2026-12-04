package dev.neoneon.btlb.feature.accounts

import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.paper.PaperGateway
import java.time.Clock

/**
 * What the accounts screens need from the app's container (manual dependency injection, ADR 0004).
 * The app's `AppContainer` implements it; tests pass their own with fakes.
 */
interface AccountsDependencies {

    /** The accounts on this device; the screens follow it */
    val accountRepository: AccountRepository

    /** The bookmarks, which the loans of the accounts can be bookmarked in */
    val bookmarkRepository: BookmarkRepository

    /** For paper's library list; everything else goes through [accountRepository] */
    val paperGateway: PaperGateway

    /** The clock that says which day it is, for the due status of loans */
    val clock: Clock

    /** The reminder days, within which loans count as due soon after updating */
    val reminderSettings: ReminderSettingsStore
}
