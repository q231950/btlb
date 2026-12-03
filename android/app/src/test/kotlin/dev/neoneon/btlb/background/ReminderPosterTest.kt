package dev.neoneon.btlb.background

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.ReminderKind
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.core.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * [ReminderPoster] with an in-memory database and the [FakeNotifier]: each reminder of a day is
 * posted once, follows the loans, and nothing is posted without Android's permission.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ReminderPosterTest {

    private val dependencies = TestBackgroundDependencies(ApplicationProvider.getApplicationContext())
    private val notifier = dependencies.notifier
    private val poster = dependencies.reminderPoster

    private val loans = listOf(
        TestData.loan(title = "Today", barcode = "M1", dueDate = testToday, canRenew = true),
        TestData.loan(title = "In 2 days", barcode = "M2", dueDate = testToday.plusDays(2)),
        TestData.loan(title = "In 10 days", barcode = "M3", dueDate = testToday.plusDays(10)),
    )

    @After
    fun tearDown() {
        dependencies.close()
    }

    @Test
    fun theRemindersOfTodayArePostedOnce() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))

        poster.post()
        poster.post()

        assertEquals(listOf("M1", "M2"), notifier.reminders.map { it.barcode })
        assertEquals(listOf(ReminderKind.DUE_TODAY, ReminderKind.DUE_SOON), notifier.reminders.map { it.kind })
    }

    @Test
    fun anUpdateThatChangesNothingDoesntRemindAgain() = runTest {
        val id = dependencies.addAccount(TestData.account(loans = loans))
        poster.post()

        // The update stores the loans again, with new IDs
        dependencies.accountRepository.refresh(id)
        poster.post()

        assertEquals(2, notifier.reminders.size)
        assertTrue(notifier.cancelledReminders.isEmpty())
    }

    @Test
    fun theReminderOfARenewedLoanIsTakenAway() = runTest {
        val id = dependencies.addAccount(TestData.account(loans = loans))
        poster.post()

        val renewed = loans.first().copy(dueDate = testToday.plusDays(28))
        dependencies.libraryHas(TestData.account(loans = listOf(renewed) + loans.drop(1)))
        dependencies.accountRepository.refresh(id)
        poster.post()

        assertEquals(listOf("M1"), notifier.cancelledReminders)
        assertEquals(2, notifier.reminders.size)
    }

    @Test
    fun aLoanWhoseDueDateChangedIsRemindedOfAgain() = runTest {
        val id = dependencies.addAccount(TestData.account(loans = loans))
        poster.post()

        // Renewed, but still due within the reminder days
        val renewed = loans[1].copy(dueDate = testToday.plusDays(3))
        dependencies.libraryHas(TestData.account(loans = listOf(loans[0], renewed, loans[2])))
        dependencies.accountRepository.refresh(id)
        poster.post()

        assertEquals(listOf("M1", "M2", "M2"), notifier.reminders.map { it.barcode })
        assertEquals(testToday.plusDays(3), notifier.reminders.last().dueDate)
        assertTrue(notifier.cancelledReminders.isEmpty())
    }

    @Test
    fun withoutAndroidsPermissionNothingIsPostedNorRemembered() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))
        notifier.allowed = false

        poster.post()

        assertTrue(notifier.reminders.isEmpty())
        assertTrue(dependencies.postedReminders.keys.isEmpty())

        // Once allowed, the reminders of the day follow
        notifier.allowed = true
        poster.post()

        assertEquals(2, notifier.reminders.size)
    }

    @Test
    fun switchingNotificationsOffTakesTodaysRemindersAway() = runTest {
        dependencies.addAccount(TestData.account(loans = loans))
        poster.post()

        dependencies.reminderSettings.value = ReminderSettings(notificationsEnabled = false)
        poster.post()

        assertEquals(listOf("M1", "M2"), notifier.cancelledReminders.sorted())
        assertTrue(dependencies.postedReminders.keys.isEmpty())
    }

    @Test
    fun loansOfInactiveAccountsAreNotRemindedOf() = runTest {
        val id = dependencies.addAccount(TestData.account(loans = loans))
        dependencies.accountRepository.deactivate(id)

        poster.post()

        assertTrue(notifier.reminders.isEmpty())
    }
}
