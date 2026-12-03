package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * [BackgroundSchedule]: the initial delays of the background work and when it is enqueued again.
 */
class BackgroundScheduleTest {

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")

    private fun berlin(text: String): Instant = LocalDateTime.parse(text).atZone(zone).toInstant()

    private val refreshHours = BackgroundSchedule.refreshHours(preferredHour = 6)

    @Test
    fun theUpdateAimsAnHourBeforeTheRemindersAndTwelveHoursLater() {
        assertEquals(listOf(5, 17), BackgroundSchedule.refreshHours(preferredHour = 6))
        assertEquals(listOf(23, 11), BackgroundSchedule.refreshHours(preferredHour = 0))
        assertEquals(listOf(6), BackgroundSchedule.reminderHours(preferredHour = 6))
    }

    // Initial delay

    @Test
    fun beforeTheMorningTheFirstUpdateIsThatMorning() {
        val delay = BackgroundSchedule.delayUntilNext(refreshHours, berlin("2026-11-03T03:30"), zone)

        assertEquals(Duration.ofMinutes(90), delay)
    }

    @Test
    fun afterTheMorningTheFirstUpdateIsInTheEveningAndTheMorningFollowsTwelveHoursLater() {
        val delay = BackgroundSchedule.delayUntilNext(refreshHours, berlin("2026-11-03T09:00"), zone)

        assertEquals(Duration.ofHours(8), delay)
    }

    @Test
    fun afterTheEveningTheFirstUpdateIsTheNextMorning() {
        val delay = BackgroundSchedule.delayUntilNext(refreshHours, berlin("2026-11-03T22:15"), zone)

        assertEquals(Duration.ofHours(6).plusMinutes(45), delay)
    }

    @Test
    fun atTheFullHourTheDelayIsNone() {
        val delay = BackgroundSchedule.delayUntilNext(refreshHours, berlin("2026-11-03T05:00"), zone)

        assertEquals(Duration.ZERO, delay)
    }

    @Test
    fun theRemindersArePostedAtTheNextPreferredHour() {
        val hours = BackgroundSchedule.reminderHours(preferredHour = 6)

        assertEquals(Duration.ofHours(1), BackgroundSchedule.delayUntilNext(hours, berlin("2026-11-03T05:00"), zone))
        assertEquals(Duration.ofHours(23), BackgroundSchedule.delayUntilNext(hours, berlin("2026-11-03T07:00"), zone))
    }

    @Test
    fun whenTheClocksGoForwardTheNightIsAnHourShorter() {
        // On 29 March 2026 Berlin goes from 2:00 to 3:00.
        val hours = BackgroundSchedule.reminderHours(preferredHour = 6)

        val delay = BackgroundSchedule.delayUntilNext(hours, berlin("2026-03-28T22:00"), zone)

        assertEquals(Duration.ofHours(7), delay)
    }

    @Test
    fun whenTheClocksGoBackTheNightIsAnHourLonger() {
        // On 25 October 2026 Berlin goes from 3:00 back to 2:00.
        val hours = BackgroundSchedule.reminderHours(preferredHour = 6)

        val delay = BackgroundSchedule.delayUntilNext(hours, berlin("2026-10-24T22:00"), zone)

        assertEquals(Duration.ofHours(9), delay)
    }

    @Test
    fun anHourTheClocksSkipBecomesTheHourAfterIt() {
        // There is no 2:00 on 29 March 2026 in Berlin; it is 3:00 then.
        val hours = BackgroundSchedule.reminderHours(preferredHour = 2)

        val delay = BackgroundSchedule.delayUntilNext(hours, berlin("2026-03-29T01:00"), zone)

        assertEquals(Duration.ofHours(1), delay)
    }

    @Test
    fun aChangedPreferredHourChangesTheDelay() {
        val now = berlin("2026-11-03T03:00")

        assertEquals(
            Duration.ofHours(2),
            BackgroundSchedule.delayUntilNext(BackgroundSchedule.refreshHours(6), now, zone),
        )
        assertEquals(
            Duration.ofHours(5),
            BackgroundSchedule.delayUntilNext(BackgroundSchedule.refreshHours(9), now, zone),
        )
    }

    // Re-anchoring

    private fun reanchor(nextRun: String, scheduledFor: Int = 6, preferredHour: Int = 6) =
        BackgroundSchedule.shouldReanchor(
            scheduled = ScheduledRun(berlin(nextRun), scheduledFor),
            preferredHour = preferredHour,
            hours = BackgroundSchedule.refreshHours(preferredHour),
            zone = zone,
        )

    @Test
    fun workThatIsntScheduledIsEnqueued() {
        assertTrue(BackgroundSchedule.shouldReanchor(null, 6, refreshHours, zone))
    }

    @Test
    fun aRunOnTimeOrSlightlyLateStaysAsItIs() {
        assertFalse(reanchor("2026-11-04T05:00"))
        assertFalse(reanchor("2026-11-04T06:45"))
        assertFalse(reanchor("2026-11-03T19:00"))
        // With reminders at midnight the update aims at 23:00: the nearest time is the day before
        assertFalse(reanchor("2026-11-04T00:30", scheduledFor = 0, preferredHour = 0))
    }

    @Test
    fun aRunThatDriftedMoreThanTwoHoursIsEnqueuedAgain() {
        assertTrue(reanchor("2026-11-04T07:01"))
        assertTrue(reanchor("2026-11-03T11:00"))
        assertTrue(reanchor("2026-11-03T23:30"))
    }

    @Test
    fun aChangedPreferredHourEnqueuesTheWorkAgain() {
        // Scheduled for 6 o'clock, the run at 5:00 is on time but aims at the wrong hour.
        assertTrue(reanchor("2026-11-04T05:00", scheduledFor = 6, preferredHour = 7))
    }

    @Test
    fun theDriftIsCountedOnTheClockAcrossADaylightSavingChange() {
        // Twelve hours after 17:00 on 28 March 2026 is 6:00 on the clock in Berlin: 1 hour off.
        val nextRun = berlin("2026-03-28T17:00").plus(Duration.ofHours(12))

        assertEquals(Duration.ofHours(1), BackgroundSchedule.driftOf(nextRun, refreshHours, zone))
    }
}
