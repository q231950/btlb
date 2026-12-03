package dev.neoneon.btlb.core.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.ReminderSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * [DataStoreReminderSettings] and [DataStorePostedReminders] with their files in a temporary folder.
 */
@RunWith(AndroidJUnit4::class)
class DataStoreReminderSettingsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.settings() = DataStoreReminderSettings(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "settings.preferences_pb")
        },
    )

    private fun TestScope.posted() = DataStorePostedReminders(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "posted_reminders.preferences_pb")
        },
    )

    @Test
    fun withoutChangesTheSettingsAreIosDefaults() = runTest {
        val settings = settings().settings.first()

        assertEquals(ReminderSettings(), settings)
        assertTrue(settings.notificationsEnabled)
        assertEquals(3, settings.reminderDays)
        assertEquals(6, settings.preferredHour)
    }

    @Test
    fun everySettingIsKept() = runTest {
        val store = settings()

        store.setNotificationsEnabled(false)
        store.setReminderDays(7)
        store.setAccountUpdateNotifications(true)
        store.setPreferredHour(8)

        assertEquals(
            ReminderSettings(
                notificationsEnabled = false,
                reminderDays = 7,
                accountUpdateNotifications = true,
                preferredHour = 8,
            ),
            store.settings.first(),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun reminderDaysOutsideTheRangeAreRefused() = runTest {
        settings().setReminderDays(1)
    }

    @Test
    fun theRemindersOfTodayAreRemembered() = runTest {
        val posted = posted()
        val today = LocalDate.of(2026, 11, 3)

        posted.setPosted(today, setOf("due_today-1-2026-11-03"))

        assertEquals(setOf("due_today-1-2026-11-03"), posted.postedOn(today))
    }

    @Test
    fun theRemindersOfAnotherDayDontCount() = runTest {
        val posted = posted()
        val today = LocalDate.of(2026, 11, 3)

        posted.setPosted(today.minusDays(1), setOf("overdue-1-2026-10-30"))

        assertTrue(posted.postedOn(today).isEmpty())
    }
}
