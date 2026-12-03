package dev.neoneon.btlb.core.model

import java.time.Instant
import java.time.ZoneId

/**
 * What the request for a rating depends on, iOS's `latestSuccessfulRenewalCount`,
 * `latestAppLaunchCount` and `lastAppReviewDate`.
 *
 * @property renewals successful renewals since the last request
 * @property launches launches of the app since the last request
 * @property lastRequest when a rating was last asked for, `null` if never
 */
data class AppReviewCounts(
    val renewals: Int = 0,
    val launches: Int = 0,
    val lastRequest: Instant? = null,
)

/**
 * When BTLB asks for a rating, the rule of iOS's `AppReviewService.shouldRequestAppReview`: after at
 * least [MIN_RENEWALS] successful renewals and [MIN_LAUNCHES] launches, and at most once every
 * [MONTHS_BETWEEN] months. Asking resets the counts.
 */
object AppReviewRule {

    const val MIN_RENEWALS = 2
    const val MIN_LAUNCHES = 2
    const val MONTHS_BETWEEN = 8L

    /**
     * @param now the moment it is now
     * @param zone the time zone the months are counted in
     */
    fun shouldRequestReview(counts: AppReviewCounts, now: Instant, zone: ZoneId): Boolean {
        if (counts.renewals < MIN_RENEWALS || counts.launches < MIN_LAUNCHES) return false
        val lastRequest = counts.lastRequest ?: return true

        return lastRequest.atZone(zone).plusMonths(MONTHS_BETWEEN).toInstant().isBefore(now)
    }
}
