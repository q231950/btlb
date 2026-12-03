package dev.neoneon.btlb.core.model

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * A periodic background job as it is scheduled.
 *
 * @property nextRun when it is to run next
 * @property preferredHour the preferred reminder hour it was scheduled for
 */
data class ScheduledRun(val nextRun: Instant, val preferredHour: Int)

/**
 * When the background work runs (ADR 0009): the update of all accounts every 12 hours, one run one
 * hour before the preferred reminder hour (5 and 17 o'clock with the default of 6), and the
 * reminders once a day at the preferred hour.
 *
 * Periodic work can't be pinned to a time of day: it is enqueued with a delay up to its first
 * run, and every later run follows the end of the one before by its interval, so runs that start
 * late, for example in Doze, push the schedule later. When the next run is more than [MAX_DRIFT]
 * away from the times it aims at, or the preferred hour changed, it is enqueued again with a new
 * delay ([shouldReanchor]).
 */
object BackgroundSchedule {

    /** How often the accounts are updated in the background */
    val REFRESH_INTERVAL: Duration = Duration.ofHours(12)

    /** How often the reminders are posted */
    val REMINDER_INTERVAL: Duration = Duration.ofDays(1)

    /** How far a run may move from its time before the work is enqueued again */
    val MAX_DRIFT: Duration = Duration.ofHours(2)

    /** The hours the update of the accounts aims at: an hour before the reminders, and 12 later */
    fun refreshHours(preferredHour: Int): List<Int> {
        val morning = (preferredHour + 23) % 24
        return listOf(morning, (morning + 12) % 24)
    }

    /** The hour the reminders are posted at */
    fun reminderHours(preferredHour: Int): List<Int> = listOf(preferredHour)

    /**
     * How long from [now] until the next of the [hours] on the clock, at the full hour, in [zone]:
     * the initial delay of the periodic work. Daylight saving changes are counted in, so the run
     * lands on the hour on the clock, not 24 hours of elapsed time later; an hour a change skips
     * becomes the hour after it.
     */
    fun delayUntilNext(hours: List<Int>, now: Instant, zone: ZoneId): Duration {
        val today = now.atZone(zone).toLocalDate()
        val next = listOf(today, today.plusDays(1))
            .flatMap { day -> hours.map { hour -> ZonedDateTime.of(day, LocalTime.of(hour, 0), zone) } }
            .map { it.toInstant() }
            .filter { !it.isBefore(now) }
            .min()
        return Duration.between(now, next)
    }

    /**
     * Whether the work has to be enqueued (again) with a new delay: it isn't scheduled, it was
     * scheduled for another preferred hour, or its next run has drifted more than [MAX_DRIFT] from
     * the nearest of the [hours] it aims at.
     *
     * @param scheduled the scheduled work, `null` if there is none waiting, for example because it
     * was never enqueued
     */
    fun shouldReanchor(
        scheduled: ScheduledRun?,
        preferredHour: Int,
        hours: List<Int>,
        zone: ZoneId,
    ): Boolean {
        if (scheduled == null || scheduled.preferredHour != preferredHour) return true

        return driftOf(scheduled.nextRun, hours, zone) > MAX_DRIFT
    }

    /** How far [instant] is from the nearest of the [hours] on the clock, in [zone] */
    fun driftOf(instant: Instant, hours: List<Int>, zone: ZoneId): Duration {
        val day = instant.atZone(zone).toLocalDate()
        return listOf(day.minusDays(1), day, day.plusDays(1))
            .flatMap { d -> hours.map { hour -> ZonedDateTime.of(d, LocalTime.of(hour, 0), zone) } }
            .map { Duration.between(it.toInstant(), instant).abs() }
            .min()
    }
}
