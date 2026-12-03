package dev.neoneon.btlb.background

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.Reminder
import dev.neoneon.btlb.core.model.ReminderAction
import dev.neoneon.btlb.core.model.ReminderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * [AndroidNotifier] on Robolectric's notification manager, on Android 14, where posting needs the
 * notification permission.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class AndroidNotifierTest {

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val manager = application.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val notifier = AndroidNotifier(application)

    private val reminder = Reminder(
        loanId = 42,
        barcode = "M1",
        title = "Effi Briest",
        dueDate = testToday,
        kind = ReminderKind.DUE_TODAY,
        actions = listOf(ReminderAction.REFRESH_ACCOUNTS, ReminderAction.TRY_TO_RENEW),
    )

    @Before
    fun setUp() {
        notifier.createChannels()
    }

    private fun allow() = shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun deny() = shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun thereIsAChannelForRemindersRenewalsAndAccountUpdates() {
        val channels = manager.notificationChannels.map { it.id }.toSet()

        assertEquals(
            setOf(
                AndroidNotifier.CHANNEL_REMINDERS,
                AndroidNotifier.CHANNEL_RENEWALS,
                AndroidNotifier.CHANNEL_ACCOUNT_UPDATES,
            ),
            channels,
        )
    }

    @Test
    fun aReminderIsPostedWithItsButtons() {
        allow()

        notifier.postReminder(reminder)

        val notification = shadowOf(manager).getNotification(AndroidNotifier.reminderTag("M1"), AndroidNotifier.NOTIFICATION_ID)
        assertNotNull(notification)
        assertEquals(AndroidNotifier.CHANNEL_REMINDERS, notification.channelId)
        assertEquals("Effi Briest", notification.extras.getCharSequence(NotificationCompat.EXTRA_TITLE).toString())
        assertEquals("is due today; potentially renewable.", notification.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString())
        assertEquals(listOf("Refresh accounts", "Try to renew"), notification.actions.map { it.title.toString() })
    }

    @Test
    fun withoutThePermissionNothingIsPosted() {
        deny()

        notifier.postReminder(reminder)
        notifier.postAccountsUpdated()
        notifier.postRenewed("M1", "Effi Briest", testToday.plusDays(28))

        assertFalse(notifier.canPost())
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test
    fun aRenewalsResultStaysWhenTheReminderGoes() {
        allow()
        notifier.postReminder(reminder)

        notifier.cancelReminder("M1")
        notifier.postRenewed("M1", "Effi Briest", testToday.plusDays(28))

        assertNull(shadowOf(manager).getNotification(AndroidNotifier.reminderTag("M1"), AndroidNotifier.NOTIFICATION_ID))
        val renewed = shadowOf(manager).getNotification(AndroidNotifier.renewalTag("M1"), AndroidNotifier.NOTIFICATION_ID)
        assertEquals(AndroidNotifier.CHANNEL_RENEWALS, renewed.channelId)
        assertEquals("Successfully renewed", renewed.extras.getCharSequence(NotificationCompat.EXTRA_TITLE).toString())
    }
}
