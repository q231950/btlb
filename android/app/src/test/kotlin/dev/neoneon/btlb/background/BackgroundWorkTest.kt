package dev.neoneon.btlb.background

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * [BackgroundWork] with the test WorkManager of WorkManagerTestInitHelper, whose clock is the
 * test's: the periodic work is enqueued with the delays that aim it at the preferred hour, kept
 * while it is on time, and enqueued again when it drifted or the hour changed.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class BackgroundWorkTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** 3 November 2026, 3:30 in Berlin: before the morning */
    private val now = LocalDateTime.of(2026, 11, 3, 3, 30).atZone(testZone).toInstant()
    private val clock: Clock = Clock.fixed(now, testZone)

    private lateinit var workManager: WorkManager
    private lateinit var work: BackgroundWork

    @Before
    fun setUp() {
        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setClock { now.toEpochMilli() }
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        work = BackgroundWork(workManager, clock)
    }

    private suspend fun info(name: String): WorkInfo =
        workManager.getWorkInfosForUniqueWorkFlow(name).first().single { !it.state.isFinished }

    @Test
    fun theUpdateRunsEvery12HoursWithANetworkFirstAnHourBeforeTheReminders() = runTest {
        work.schedule(preferredHour = 6)

        val refresh = info(BackgroundWork.REFRESH_WORK)
        assertEquals(WorkInfo.State.ENQUEUED, refresh.state)
        assertEquals(Duration.ofMinutes(90).toMillis(), refresh.initialDelayMillis)
        assertEquals(Duration.ofHours(12).toMillis(), refresh.periodicityInfo?.repeatIntervalMillis)
        assertEquals(NetworkType.CONNECTED, refresh.constraints.requiredNetworkType)
        assertTrue(BackgroundWork.hourTag(6) in refresh.tags)
        assertEquals(now.plus(Duration.ofMinutes(90)).toEpochMilli(), refresh.nextScheduleTimeMillis)
    }

    @Test
    fun theRemindersArePostedDailyAtThePreferredHour() = runTest {
        work.schedule(preferredHour = 6)

        val reminders = info(BackgroundWork.REMINDER_WORK)
        assertEquals(Duration.ofMinutes(150).toMillis(), reminders.initialDelayMillis)
        assertEquals(Duration.ofDays(1).toMillis(), reminders.periodicityInfo?.repeatIntervalMillis)
        assertEquals(NetworkType.NOT_REQUIRED, reminders.constraints.requiredNetworkType)
    }

    @Test
    fun workOnTimeIsKept() = runTest {
        work.schedule(preferredHour = 6)
        val first = info(BackgroundWork.REFRESH_WORK).id

        work.schedule(preferredHour = 6)

        assertEquals(first, info(BackgroundWork.REFRESH_WORK).id)
    }

    @Test
    fun aChangedHourEnqueuesTheWorkAgain() = runTest {
        work.schedule(preferredHour = 6)
        val first = info(BackgroundWork.REFRESH_WORK).id

        work.schedule(preferredHour = 9)

        val refresh = info(BackgroundWork.REFRESH_WORK)
        assertNotEquals(first, refresh.id)
        // 8:00 is the next time an hour before 9
        assertEquals(Duration.ofMinutes(270).toMillis(), refresh.initialDelayMillis)
        assertTrue(BackgroundWork.hourTag(9) in refresh.tags)
    }

    @Test
    fun workThatDriftedIsEnqueuedAgainOnTime() = runTest {
        // As if the runs had moved to 11:00 and 23:00
        val drifted = PeriodicWorkRequest.Builder(RefreshAccountsWorker::class.java, 12, TimeUnit.HOURS)
            .setInitialDelay(Duration.ofMinutes(450).toMillis(), TimeUnit.MILLISECONDS)
            .addTag(BackgroundWork.hourTag(6))
            .build()
        workManager.enqueueUniquePeriodicWork(
            BackgroundWork.REFRESH_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            drifted,
        ).await()

        work.scheduleRefresh(preferredHour = 6)

        val refresh = info(BackgroundWork.REFRESH_WORK)
        assertNotEquals(drifted.id, refresh.id)
        assertEquals(Duration.ofMinutes(90).toMillis(), refresh.initialDelayMillis)
    }

    @Test
    fun theRemindersOfTodayArePostedAgainSoon() = runTest {
        work.postRemindersSoon()

        val reminders = workManager.getWorkInfosForUniqueWorkFlow(BackgroundWork.REMINDERS_NOW_WORK).first()
        assertEquals(ReminderWorker::class.java.name, reminders.single().workerClassName)
    }
}
