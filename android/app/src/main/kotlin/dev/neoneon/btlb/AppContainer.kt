package dev.neoneon.btlb

import android.content.Context
import androidx.work.WorkManager
import dev.neoneon.btlb.background.AndroidNotifier
import dev.neoneon.btlb.background.BackgroundDependencies
import dev.neoneon.btlb.background.BackgroundWork
import dev.neoneon.btlb.background.BtlbWorkerFactory
import dev.neoneon.btlb.background.ReminderPoster
import dev.neoneon.btlb.background.canPostNotifications
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.credentials.CredentialStore
import dev.neoneon.btlb.core.data.credentials.TinkCredentialStore
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.data.review.AppReviewStore
import dev.neoneon.btlb.core.data.review.DataStoreAppReviewStore
import dev.neoneon.btlb.core.data.search.DataStoreSearchStore
import dev.neoneon.btlb.core.data.search.SearchStore
import dev.neoneon.btlb.core.data.settings.DataStorePostedReminders
import dev.neoneon.btlb.core.data.settings.DataStoreReminderSettings
import dev.neoneon.btlb.core.data.settings.PostedReminders
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.data.updates.AccountUpdateDates
import dev.neoneon.btlb.core.data.updates.DataStoreAccountUpdateDates
import dev.neoneon.btlb.core.paper.NativePaperGateway
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.core.ui.nameRes
import dev.neoneon.btlb.feature.accounts.AccountsDependencies
import dev.neoneon.btlb.feature.bookmarks.BookmarksDependencies
import dev.neoneon.btlb.feature.loans.LoansDependencies
import dev.neoneon.btlb.feature.more.MoreDependencies
import dev.neoneon.btlb.feature.search.SearchDependencies
import dev.neoneon.btlb.widget.WidgetDependencies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import java.time.Clock

/**
 * The app's dependencies, created once per process, when they are first needed (manual dependency
 * injection, ADR 0004). Screens get them through their view models' factories, workers through
 * [workerFactory], widgets through [WidgetDependencies] (BtlbApplication).
 */
class AppContainer(context: Context) :
    AccountsDependencies,
    BookmarksDependencies,
    LoansDependencies,
    MoreDependencies,
    SearchDependencies,
    WidgetDependencies,
    BackgroundDependencies {

    private val applicationContext = context.applicationContext

    /** Work that lives as long as the process, such as following the settings (BtlbApplication) */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Room allows one instance per database file. */
    private val database: BtlbDatabase by lazy { BtlbDatabase.create(applicationContext) }

    /** DataStore allows one instance per file (ADR 0008). */
    private val credentialStore: CredentialStore by lazy {
        TinkCredentialStore.create(applicationContext)
    }

    /** DataStore allows one instance per file (ADR 0007). */
    override val updateDates: AccountUpdateDates by lazy {
        DataStoreAccountUpdateDates.create(applicationContext)
    }

    /** DataStore allows one instance per file (ADR 0007). */
    override val reminderSettings: ReminderSettingsStore by lazy {
        DataStoreReminderSettings.create(applicationContext)
    }

    /** DataStore allows one instance per file (ADR 0007). */
    private val postedReminders: PostedReminders by lazy {
        DataStorePostedReminders.create(applicationContext)
    }

    /** DataStore allows one instance per file (ADR 0007). */
    override val appReview: AppReviewStore by lazy { DataStoreAppReviewStore.create(applicationContext) }

    /** DataStore allows one instance per file (ADR 0007). */
    override val searchStore: SearchStore by lazy { DataStoreSearchStore.create(applicationContext) }

    override val paperGateway: PaperGateway by lazy { NativePaperGateway() }

    override val clock: Clock = Clock.systemDefaultZone()

    override fun notificationsAllowed(): Boolean = applicationContext.canPostNotifications()

    override val appVersion: String = BuildConfig.VERSION_NAME

    /** Written by the AboutLibraries Gradle plugin when the app is built */
    override suspend fun thirdPartyLibrariesJson(): String? = withContext(Dispatchers.IO) {
        applicationContext.resources.openRawResource(R.raw.aboutlibraries)
            .bufferedReader()
            .use { it.readText() }
    }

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

    override val bookmarkRepository: BookmarkRepository by lazy {
        BookmarkRepository(bookmarkDao = database.bookmarkDao(), clock = clock)
    }

    override val notifier: AndroidNotifier by lazy { AndroidNotifier(applicationContext) }

    override val reminderPoster: ReminderPoster by lazy {
        ReminderPoster(
            accountRepository = accountRepository,
            reminderSettings = reminderSettings,
            postedReminders = postedReminders,
            notifier = notifier,
            clock = clock,
        )
    }

    /** WorkManager initialises itself on first use with the app's configuration (BtlbApplication). */
    override val backgroundWork: BackgroundWork by lazy {
        BackgroundWork(WorkManager.getInstance(applicationContext), clock)
    }

    /** Creates the workers with these dependencies (ADR 0004) */
    val workerFactory: BtlbWorkerFactory by lazy { BtlbWorkerFactory(this) }
}
