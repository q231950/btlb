package dev.neoneon.btlb

import android.content.Context
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.credentials.CredentialStore
import dev.neoneon.btlb.core.data.credentials.TinkCredentialStore
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.settings.DataStoreReminderSettings
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.data.updates.AccountUpdateDates
import dev.neoneon.btlb.core.data.updates.DataStoreAccountUpdateDates
import dev.neoneon.btlb.background.canPostNotifications
import dev.neoneon.btlb.core.paper.NativePaperGateway
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.core.ui.nameRes
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import dev.neoneon.btlb.feature.loans.LoansDependencies
import java.time.Clock

/**
 * The app's dependencies, created once per process, when they are first needed (manual dependency
 * injection, ADR 0004). Screens get them through their view models' factories; workers and widgets
 * will get them from here too.
 */
class AppContainer(context: Context) : AccountsDependencies, LoansDependencies {

    private val applicationContext = context.applicationContext

    /** Room allows one instance per database file. */
    private val database: BtlbDatabase by lazy { BtlbDatabase.create(applicationContext) }

    /** DataStore allows one instance per file (ADR 0008). */
    private val credentialStore: CredentialStore by lazy {
        TinkCredentialStore.create(applicationContext)
    }

    /** DataStore allows one instance per file (ADR 0007). */
    private val updateDates: AccountUpdateDates by lazy {
        DataStoreAccountUpdateDates.create(applicationContext)
    }

    /** DataStore allows one instance per file (ADR 0007). */
    override val reminderSettings: ReminderSettingsStore by lazy {
        DataStoreReminderSettings.create(applicationContext)
    }

    override val paperGateway: PaperGateway by lazy { NativePaperGateway() }

    override val clock: Clock = Clock.systemDefaultZone()

    override fun notificationsAllowed(): Boolean = applicationContext.canPostNotifications()

    override val accountRepository: AccountRepository by lazy {
        AccountRepository(
            accountDao = database.accountDao(),
            paperGateway = paperGateway,
            credentialStore = credentialStore,
            updateDates = updateDates,
            // In the app's language when the account is added, as on iOS
            suggestedName = { avatar -> applicationContext.getString(avatar.nameRes) },
            clock = clock,
        )
    }
}
