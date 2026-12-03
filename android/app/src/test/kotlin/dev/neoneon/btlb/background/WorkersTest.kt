package dev.neoneon.btlb.background

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.core.model.RenewedLoan
import dev.neoneon.btlb.core.testing.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The workers, built by [BtlbWorkerFactory] with fakes and an in-memory database, and the test
 * WorkManager of WorkManagerTestInitHelper for what they enqueue (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class WorkersTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var dependencies: TestBackgroundDependencies

    private val loans = listOf(
        TestData.loan(title = "Effi Briest", barcode = "M1", dueDate = testToday, canRenew = true),
        TestData.loan(title = "Der Process", barcode = "M2", dueDate = testToday.plusDays(20)),
    )

    @Before
    fun setUp() {
        dependencies = TestBackgroundDependencies(context)
        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setClock { testClock.millis() }
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
    }

    @After
    fun tearDown() {
        dependencies.close()
    }

    private inline fun <reified W : ListenableWorker> worker(vararg input: Pair<String, Any?>): W =
        TestListenableWorkerBuilder<W>(context, inputData = workDataOf(*input))
            .setWorkerFactory(BtlbWorkerFactory(dependencies))
            .build()

    // RefreshAccountsWorker

    @Test
    fun theBackgroundUpdateUpdatesTheAccountsAndRecordsAnAutomaticUpdate() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))
        val newLoans = loans + TestData.loan(title = "Faust", barcode = "M3")
        dependencies.libraryHas(TestData.account(loans = newLoans))

        val result = worker<RefreshAccountsWorker>().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        val stored = dependencies.accountRepository.observeAccounts().first().single().account.loans
        assertEquals(3, stored.size)
        assertEquals(testClock.instant(), dependencies.updateDates.automatic)
    }

    @Test
    fun aBackgroundUpdateThatChangedSomethingSaysSoWhenAllowed() = runTest {
        dependencies.reminderSettings.value = ReminderSettings(accountUpdateNotifications = true)
        dependencies.addAccount(TestData.account(loans = loans))
        dependencies.libraryHas(TestData.account(loans = loans.drop(1)))

        worker<RefreshAccountsWorker>().doWork()

        assertEquals(1, dependencies.notifier.accountsUpdated)
    }

    @Test
    fun aBackgroundUpdateThatChangedNothingSaysNothing() = runTest {
        dependencies.reminderSettings.value = ReminderSettings(accountUpdateNotifications = true)
        dependencies.addAccount(TestData.account(loans = loans))

        worker<RefreshAccountsWorker>().doWork()

        assertEquals(0, dependencies.notifier.accountsUpdated)
    }

    @Test
    fun withAccountUpdateNotificationsOffChangesAreNotTold() = runTest {
        dependencies.reminderSettings.value = ReminderSettings(accountUpdateNotifications = false)
        dependencies.addAccount(TestData.account(loans = loans))
        dependencies.libraryHas(TestData.account(loans = loans.drop(1)))

        worker<RefreshAccountsWorker>().doWork()

        assertEquals(0, dependencies.notifier.accountsUpdated)
    }

    @Test
    fun aFailedBackgroundUpdateSaysNothingAndRecordsNothing() = runTest {
        dependencies.reminderSettings.value = ReminderSettings(accountUpdateNotifications = true)
        dependencies.addAccount(TestData.account(loans = loans))
        dependencies.gateway.error = LibraryError.Network(details = "offline")

        val result = worker<RefreshAccountsWorker>().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(0, dependencies.notifier.accountsUpdated)
        assertEquals(null, dependencies.updateDates.automatic)
    }

    @Test
    fun theBackgroundUpdatePostsTheRemindersAndSchedulesTheDailyOnes() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))

        worker<RefreshAccountsWorker>().doWork()

        assertEquals(listOf("M1"), dependencies.notifier.reminders.map { it.barcode })
        val reminderWork = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(BackgroundWork.REMINDER_WORK).first()
        assertEquals(WorkInfo.State.ENQUEUED, reminderWork.single().state)
    }

    // ReminderWorker

    @Test
    fun theReminderWorkerPostsTheRemindersOfToday() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))

        val result = worker<ReminderWorker>().doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(listOf("M1"), dependencies.notifier.reminders.map { it.barcode })
    }

    // RenewLoanWorker

    @Test
    fun renewingFromAReminderSaysItWorkedWithTheNewDueDate() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))
        val newDueDate = testToday.plusDays(28)
        dependencies.gateway.addRenewal(
            TestData.berlin.identifier,
            "M1",
            RenewedLoan(dueDate = newDueDate, renewalsCount = 1, canRenew = true),
        )

        val result = worker<RenewLoanWorker>(RenewLoanWorker.KEY_ITEM to "M1").doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(listOf(Triple("M1", "Effi Briest", newDueDate)), dependencies.notifier.renewed)
        assertTrue("M1" in dependencies.notifier.cancelledReminders)
        val stored = dependencies.accountRepository.observeAccounts().first().single().account.loans
        assertEquals(newDueDate, stored.single { it.barcode == "M1" }.dueDate)
    }

    @Test
    fun renewingFromAReminderFindsTheLoanAfterAnUpdateGaveItANewId() = runTest {
        val id = dependencies.addAccount(TestData.account(loans = loans))
        dependencies.accountRepository.refresh(id)
        dependencies.gateway.addRenewal(
            TestData.berlin.identifier,
            "M1",
            RenewedLoan(dueDate = testToday.plusDays(28), renewalsCount = 1, canRenew = true),
        )

        worker<RenewLoanWorker>(RenewLoanWorker.KEY_ITEM to "M1", RenewLoanWorker.KEY_LOAN_ID to 1L)
            .doWork()

        assertEquals(1, dependencies.notifier.renewed.size)
    }

    @Test
    fun aFailedRenewalFromAReminderSaysSo() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))
        dependencies.gateway.renewError = LibraryError.RenewalRefused(reason = null)

        worker<RenewLoanWorker>(RenewLoanWorker.KEY_ITEM to "M1").doWork()

        assertEquals(listOf("M1" to "Effi Briest"), dependencies.notifier.renewalFailures)
        assertTrue(dependencies.notifier.renewed.isEmpty())
    }

    @Test
    fun withNotificationsOffARenewalFromAReminderPostsNothing() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))
        dependencies.reminderSettings.value = ReminderSettings(notificationsEnabled = false)

        worker<RenewLoanWorker>(RenewLoanWorker.KEY_ITEM to "M1").doWork()

        assertTrue(dependencies.notifier.renewed.isEmpty())
        assertTrue(dependencies.notifier.renewalFailures.isEmpty())
        assertEquals(1, dependencies.gateway.renewCalls.size)
    }

    @Test
    fun aLoanThatIsGoneIsNotRenewed() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))

        val result = worker<RenewLoanWorker>(RenewLoanWorker.KEY_ITEM to "M9").doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(dependencies.gateway.renewCalls.isEmpty())
        assertTrue(dependencies.notifier.renewalFailures.isEmpty())
    }
}
