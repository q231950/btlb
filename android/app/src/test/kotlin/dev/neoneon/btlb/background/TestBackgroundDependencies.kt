package dev.neoneon.btlb.background

import android.content.Context
import androidx.room3.Room
import androidx.work.WorkManager
import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.testing.FakeAccountUpdateDates
import dev.neoneon.btlb.core.testing.FakeCredentialStore
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.FakePostedReminders
import dev.neoneon.btlb.core.testing.FakeReminderSettings
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Tuesday, 3 November 2026, at noon in Berlin: after the preferred hour */
val testZone: ZoneId = ZoneId.of("Europe/Berlin")
val testToday: LocalDate = LocalDate.of(2026, 11, 3)
val testClock: Clock = Clock.fixed(ZonedDateTime.of(testToday.atTime(12, 0), testZone).toInstant(), testZone)

/**
 * [BackgroundDependencies] with fakes, an in-memory database and the [FakeNotifier]. The test
 * WorkManager must be initialised before [backgroundWork] is used.
 */
class TestBackgroundDependencies(
    private val context: Context,
    override val clock: Clock = testClock,
) : BackgroundDependencies {

    val database: BtlbDatabase = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
    val gateway = FakePaperGateway()
    val credentialStore = FakeCredentialStore()
    val updateDates = FakeAccountUpdateDates()
    val postedReminders = FakePostedReminders()

    override val accountRepository: AccountRepository = testAccountRepository(
        database.accountDao(),
        gateway,
        credentialStore,
        clock,
        updateDates,
    )

    override val reminderSettings = FakeReminderSettings()

    override val notifier = FakeNotifier()

    override val reminderPoster = ReminderPoster(
        accountRepository = accountRepository,
        reminderSettings = reminderSettings,
        postedReminders = postedReminders,
        notifier = notifier,
        clock = clock,
    )

    override val backgroundWork: BackgroundWork by lazy {
        BackgroundWork(WorkManager.getInstance(context), clock)
    }

    /** Adds an account at Berlin with the test credentials and the given account; returns its ID */
    suspend fun addAccount(account: Account = TestData.account()): Long {
        gateway.addAccount(TestData.berlin.identifier, TestData.credentials, account)
        return accountRepository.addAccount(TestData.berlin.identifier, TestData.credentials)
    }

    /** Makes the library send the given account at the next update */
    fun libraryHas(account: Account) {
        gateway.addAccount(TestData.berlin.identifier, TestData.credentials, account)
    }

    fun close() {
        database.close()
    }
}
