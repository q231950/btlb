package dev.neoneon.btlb.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * [AppReviewRule]: the cases of iOS's `AppReviewServiceTests`, and the 8 months between requests.
 */
class AppReviewRuleTest {

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val now: Instant = LocalDateTime.of(2026, 11, 3, 12, 0).atZone(zone).toInstant()

    private fun shouldRequest(counts: AppReviewCounts) = AppReviewRule.shouldRequestReview(counts, now, zone)

    @Test
    fun afterTwoRenewalsAndTwoLaunchesARatingIsAskedFor() {
        assertTrue(shouldRequest(AppReviewCounts(renewals = 2, launches = 2)))
    }

    @Test
    fun beforeTheCriteriaAreMetNothingIsAskedFor() {
        assertFalse(shouldRequest(AppReviewCounts(renewals = 1, launches = 1)))
    }

    @Test
    fun launchesAloneDontCount() {
        assertFalse(shouldRequest(AppReviewCounts(renewals = 0, launches = 2)))
    }

    @Test
    fun renewalsAloneDontCount() {
        assertFalse(shouldRequest(AppReviewCounts(renewals = 2, launches = 0)))
    }

    @Test
    fun afterAskingTheCountsStartAgain() {
        // What the store keeps after asking: no renewals and launches since
        assertFalse(shouldRequest(AppReviewCounts(renewals = 0, launches = 0, lastRequest = now)))
    }

    @Test
    fun withinEightMonthsOfTheLastRequestNothingIsAskedFor() {
        val lastRequest = LocalDateTime.of(2026, 3, 4, 12, 0).atZone(zone).toInstant()

        assertFalse(shouldRequest(AppReviewCounts(renewals = 5, launches = 5, lastRequest = lastRequest)))
    }

    @Test
    fun eightMonthsAfterTheLastRequestARatingIsAskedForAgain() {
        val lastRequest = LocalDateTime.of(2026, 3, 3, 11, 59).atZone(zone).toInstant()

        assertTrue(shouldRequest(AppReviewCounts(renewals = 2, launches = 2, lastRequest = lastRequest)))
    }
}
