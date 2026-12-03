package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * [ReminderPlanner]: the cases of iOS's `NotificationSchedulerTests.swift` (which notifications
 * the settings allow), and the reminder rules of `NotificationSynchronisation.swift`.
 */
class ReminderPlannerTest {

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val today: LocalDate = LocalDate.of(2026, 11, 3)
    private val settings = ReminderSettings()

    /** Today at the given time in Berlin */
    private fun at(hour: Int, minute: Int = 0, day: LocalDate = today): Instant =
        ZonedDateTime.of(day, LocalTime.of(hour, minute), zone).toInstant()

    private fun loan(
        id: Long = 1,
        title: String = "Effi Briest",
        dueInDays: Long?,
        canRenew: Boolean = true,
    ) = Loan(
        title = title,
        author = "Theodor Fontane",
        barcode = "M$id",
        dueDate = dueInDays?.let { today.plusDays(it) },
        canRenew = canRenew,
        renewalsCount = 0,
        renewalToken = null,
        lockedByPreorder = false,
        id = id,
    )

    private fun due(
        loans: List<Loan>,
        settings: ReminderSettings = this.settings,
        now: Instant = at(6),
    ) = ReminderPlanner.dueReminders(loans, settings, now, zone)

    // NotificationSchedulerTests.swift: account update notifications

    @Test
    fun accountUpdatesAreNotifiedWhenBothSettingsAreOn() {
        val settings = ReminderSettings(notificationsEnabled = true, accountUpdateNotifications = true)

        assertTrue(ReminderPlanner.notifiesAccountUpdates(settings))
    }

    @Test
    fun accountUpdatesAreNotNotifiedWhenNotificationsAreOff() {
        val settings = ReminderSettings(notificationsEnabled = false, accountUpdateNotifications = true)

        assertFalse(ReminderPlanner.notifiesAccountUpdates(settings))
    }

    @Test
    fun accountUpdatesAreNotNotifiedWhenTheirSettingIsOff() {
        val settings = ReminderSettings(notificationsEnabled = true, accountUpdateNotifications = false)

        assertFalse(ReminderPlanner.notifiesAccountUpdates(settings))
    }

    @Test
    fun accountUpdatesAreNotNotifiedByDefaultAsOnIos() {
        assertFalse(ReminderPlanner.notifiesAccountUpdates(ReminderSettings()))
    }

    // NotificationSchedulerTests.swift: renewal notifications

    @Test
    fun renewalsAreNotifiedWhenNotificationsAreOn() {
        assertTrue(ReminderPlanner.notifiesRenewals(ReminderSettings(notificationsEnabled = true)))
    }

    @Test
    fun renewalsAreNotNotifiedWhenNotificationsAreOff() {
        assertFalse(ReminderPlanner.notifiesRenewals(ReminderSettings(notificationsEnabled = false)))
    }

    // Reminder days

    @Test
    fun withTheDefaultOf3DaysLoansDueIn1To3DaysAreRemindedOf() {
        val loans = (1L..4L).map { loan(id = it, dueInDays = it) }

        val reminders = due(loans)

        assertEquals(listOf(1L, 2L, 3L), reminders.map { it.loanId })
        assertTrue(reminders.all { it.kind == ReminderKind.DUE_SOON })
    }

    @Test
    fun withTheThresholdOf2OnlyTheLast2DaysRemind() {
        val loans = (1L..3L).map { loan(id = it, dueInDays = it) }

        val reminders = due(loans, ReminderSettings(reminderDays = 2))

        assertEquals(listOf(1L, 2L), reminders.map { it.loanId })
    }

    @Test
    fun withTheThresholdOf7TheLast7DaysRemind() {
        val loans = (6L..8L).map { loan(id = it, dueInDays = it) }

        val reminders = due(loans, ReminderSettings(reminderDays = 7))

        assertEquals(listOf(6L, 7L), reminders.map { it.loanId })
    }

    @Test
    fun theReminderDaysStayWithin2And7() {
        assertThrows { ReminderSettings(reminderDays = 1) }
        assertThrows { ReminderSettings(reminderDays = 8) }
    }

    // The preferred hour

    @Test
    fun beforeThePreferredHourNothingIsDue() {
        val loans = listOf(loan(id = 1, dueInDays = 0), loan(id = 2, dueInDays = 2))

        assertTrue(due(loans, now = at(5, 59)).isEmpty())
    }

    @Test
    fun aLoanDueTodayIsRemindedOfAtThePreferredHour() {
        val reminders = due(listOf(loan(dueInDays = 0)), now = at(6))

        assertEquals(ReminderKind.DUE_TODAY, reminders.single().kind)
    }

    @Test
    fun aLoanDueTodayIsStillRemindedOfAfterThePreferredHour() {
        // iOS's five-minute fallback: the update in the evening still reminds of it
        val reminders = due(listOf(loan(dueInDays = 0)), now = at(21, 30))

        assertEquals(ReminderKind.DUE_TODAY, reminders.single().kind)
    }

    @Test
    fun anotherPreferredHourMovesTheReminders() {
        val settings = ReminderSettings(preferredHour = 9)
        val loans = listOf(loan(dueInDays = 1))

        assertTrue(due(loans, settings, now = at(8, 59)).isEmpty())
        assertEquals(1, due(loans, settings, now = at(9)).size)
    }

    // Overdue, not renewable, no due date

    @Test
    fun overdueLoansAreRemindedOfEveryDayWithoutButtons() {
        val loans = listOf(loan(id = 1, dueInDays = -1), loan(id = 2, dueInDays = -30))

        val reminders = due(loans)

        assertEquals(listOf(2L, 1L), reminders.map { it.loanId })
        assertTrue(reminders.all { it.kind == ReminderKind.OVERDUE && it.actions.isEmpty() })
    }

    @Test
    fun renewableLoansDueSoonCanBeRenewedFromTheReminder() {
        val reminder = due(listOf(loan(dueInDays = 2, canRenew = true))).single()

        assertEquals(listOf(ReminderAction.RENEW), reminder.actions)
    }

    @Test
    fun renewableLoansDueTodayOfferToRefreshAndToTryToRenew() {
        val reminder = due(listOf(loan(dueInDays = 0, canRenew = true))).single()

        assertEquals(
            listOf(ReminderAction.REFRESH_ACCOUNTS, ReminderAction.TRY_TO_RENEW),
            reminder.actions,
        )
    }

    @Test
    fun loansThatCantBeRenewedAreRemindedOfWithoutButtons() {
        val loans = listOf(loan(id = 1, dueInDays = 2, canRenew = false), loan(id = 2, dueInDays = 0, canRenew = false))

        val reminders = due(loans)

        assertEquals(2, reminders.size)
        assertTrue(reminders.all { it.actions.isEmpty() })
    }

    @Test
    fun loansWithoutDueDateAreNotRemindedOf() {
        assertTrue(due(listOf(loan(dueInDays = null))).isEmpty())
    }

    @Test
    fun withNotificationsOffNothingIsDue() {
        val loans = listOf(loan(id = 1, dueInDays = 0), loan(id = 2, dueInDays = -2), loan(id = 3, dueInDays = 1))

        assertTrue(due(loans, ReminderSettings(notificationsEnabled = false)).isEmpty())
    }

    @Test
    fun aReminderIsKnownByItsKindBarcodeAndDueDate() {
        val reminder = due(listOf(loan(id = 7, dueInDays = 2))).single()

        assertEquals("M7", reminder.item)
        assertEquals("due_soon|M7|2026-11-05", reminder.key)
        assertEquals("M7", Reminder.itemOfKey(reminder.key))
    }

    @Test
    fun aLoanWithoutBarcodeIsKnownByItsId() {
        val reminder = due(listOf(loan(id = 7, dueInDays = 2).copy(barcode = ""))).single()

        assertEquals("#7", reminder.item)
        assertEquals("#7", Reminder.itemOfKey(reminder.key))
    }

    @Test
    fun barcodesWithSeparatorsAreKeptWhole() {
        assertEquals("A|B-1", Reminder.itemOfKey("overdue|A|B-1|2026-11-01"))
        assertNull(Reminder.itemOfKey("nonsense"))
    }

    // The next reminder of a loan

    private fun next(loan: Loan, now: Instant = at(12), settings: ReminderSettings = this.settings) =
        ReminderPlanner.nextReminder(loan, settings, now, zone)

    @Test
    fun theNextReminderOfALoanDueLaterIsOnItsFirstReminderDay() {
        val next = next(loan(dueInDays = 10))

        assertEquals(ZonedDateTime.of(today.plusDays(7), LocalTime.of(6, 0), zone), next?.at)
        assertEquals(ReminderKind.DUE_SOON, next?.kind)
    }

    @Test
    fun theNextReminderOfALoanDueSoonIsTomorrowWhenTodaysHasPassed() {
        val next = next(loan(dueInDays = 2), now = at(12))

        assertEquals(ZonedDateTime.of(today.plusDays(1), LocalTime.of(6, 0), zone), next?.at)
    }

    @Test
    fun theNextReminderOfALoanDueSoonIsTodayBeforeThePreferredHour() {
        val next = next(loan(dueInDays = 2), now = at(5))

        assertEquals(ZonedDateTime.of(today, LocalTime.of(6, 0), zone), next?.at)
    }

    @Test
    fun theNextReminderOfALoanDueTomorrowAfterTheHourIsTheOneOnItsDueDate() {
        val next = next(loan(dueInDays = 1), now = at(12))

        assertEquals(ReminderKind.DUE_TODAY, next?.kind)
        assertEquals(today.plusDays(1), next?.at?.toLocalDate())
    }

    @Test
    fun aLoanDueTodayHasTodaysReminder() {
        val next = next(loan(dueInDays = 0), now = at(20))

        assertEquals(NextReminder(ZonedDateTime.of(today, LocalTime.of(6, 0), zone), ReminderKind.DUE_TODAY), next)
    }

    @Test
    fun anOverdueLoanIsRemindedOfAgainTomorrow() {
        val next = next(loan(dueInDays = -3), now = at(12))

        assertEquals(ReminderKind.OVERDUE, next?.kind)
        assertEquals(today.plusDays(1), next?.at?.toLocalDate())
    }

    @Test
    fun withoutNotificationsOrDueDateThereIsNoNextReminder() {
        assertNull(next(loan(dueInDays = 2), settings = ReminderSettings(notificationsEnabled = false)))
        assertNull(next(loan(dueInDays = null)))
    }

    private fun assertThrows(block: () -> Unit) {
        try {
            block()
        } catch (e: IllegalArgumentException) {
            return
        }
        throw AssertionError("Expected an IllegalArgumentException")
    }
}
