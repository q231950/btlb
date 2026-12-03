package dev.neoneon.btlb.background

import android.app.Application
import android.app.Notification
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import dev.neoneon.btlb.core.model.Reminder
import dev.neoneon.btlb.core.model.ReminderAction
import dev.neoneon.btlb.core.model.ReminderKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * [NotificationActionReceiver] with the test WorkManager: each button enqueues its work, which
 * waits for a network and, once it has one, runs with what the button carried.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class NotificationActionReceiverTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val receiver = NotificationActionReceiver()

    /** The workers WorkManager created, by class name, with their input */
    private val created = mutableListOf<Pair<String, Data>>()

    private val reminder = Reminder(
        loanId = 42,
        barcode = "M1",
        title = "Effi Briest",
        dueDate = testToday,
        kind = ReminderKind.DUE_TODAY,
        actions = listOf(ReminderAction.REFRESH_ACCOUNTS, ReminderAction.TRY_TO_RENEW),
    )

    /** A worker that does nothing, in place of the real ones */
    class NothingWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result = Result.success()

        @Suppress("DEPRECATION")
        override suspend fun getForegroundInfo(): ForegroundInfo = ForegroundInfo(1, Notification())
    }

    @Before
    fun setUp() {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker {
                created += workerClassName to workerParameters.inputData
                return NothingWorker(appContext, workerParameters)
            }
        }
        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(factory)
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
    }

    /** The work of the given name, run once its network is there */
    private suspend fun runWork(name: String): WorkInfo {
        val workManager = WorkManager.getInstance(context)
        val info = workManager.getWorkInfosForUniqueWorkFlow(name).first().single()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(NetworkType.CONNECTED, info.constraints.requiredNetworkType)
        WorkManagerTestInitHelper.getTestDriver(context)!!.setAllConstraintsMet(info.id)
        return workManager.getWorkInfosForUniqueWorkFlow(name).first().single()
    }

    @Test
    fun renewRenewsTheLoanOfTheReminder() = runTest {
        receiver.onReceive(context, NotificationActionReceiver.intent(context, ReminderAction.RENEW, reminder))

        val info = runWork(BackgroundWork.renewWorkName("M1"))

        assertEquals(WorkInfo.State.SUCCEEDED, info.state)
        val (worker, input) = created.single()
        assertEquals(RenewLoanWorker::class.java.name, worker)
        assertEquals("M1", input.getString(RenewLoanWorker.KEY_ITEM))
        assertEquals(42L, input.getLong(RenewLoanWorker.KEY_LOAN_ID, -1))
    }

    @Test
    fun tryToRenewRenewsTheLoanOfTheReminderToo() = runTest {
        receiver.onReceive(
            context,
            NotificationActionReceiver.intent(context, ReminderAction.TRY_TO_RENEW, reminder),
        )

        runWork(BackgroundWork.renewWorkName("M1"))

        assertEquals(RenewLoanWorker::class.java.name, created.single().first)
    }

    @Test
    fun refreshAccountsUpdatesAllAccounts() = runTest {
        receiver.onReceive(
            context,
            NotificationActionReceiver.intent(context, ReminderAction.REFRESH_ACCOUNTS, reminder),
        )

        val info = runWork(BackgroundWork.REFRESH_NOW_WORK)

        assertEquals(WorkInfo.State.SUCCEEDED, info.state)
        assertEquals(RefreshAccountsWorker::class.java.name, created.single().first)
    }

    @Test
    fun otherIntentsDoNothing() = runTest {
        receiver.onReceive(context, Intent("dev.neoneon.btlb.action.SOMETHING_ELSE"))
        receiver.onReceive(context, Intent(NotificationActionReceiver.ACTION_RENEW))

        val workManager = WorkManager.getInstance(context)
        assertTrue(workManager.getWorkInfosForUniqueWorkFlow(BackgroundWork.REFRESH_NOW_WORK).first().isEmpty())
        assertTrue(created.isEmpty())
    }
}
