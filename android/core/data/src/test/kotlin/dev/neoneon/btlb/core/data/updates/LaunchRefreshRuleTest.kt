package dev.neoneon.btlb.core.data.updates

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class LaunchRefreshRuleTest {

    private val now: Instant = Instant.parse("2026-11-03T11:00:00Z")
    private val rule = LaunchRefreshRule(Clock.fixed(now, ZoneId.of("Europe/Berlin")))

    @Test
    fun anUpdateOlderThan12HoursIsDue() {
        val lastUpdate = now.minus(Duration.ofHours(12)).minusSeconds(1)

        assertTrue(rule.isDue(lastSuccessfulUpdate = lastUpdate, activeAccounts = 1))
    }

    @Test
    fun anUpdateOfExactly12HoursAgoIsNotDueYet() {
        val lastUpdate = now.minus(Duration.ofHours(12))

        assertFalse(rule.isDue(lastSuccessfulUpdate = lastUpdate, activeAccounts = 1))
    }

    @Test
    fun anUpdateYoungerThan12HoursIsNotDue() {
        val lastUpdate = now.minus(Duration.ofHours(11))

        assertFalse(rule.isDue(lastSuccessfulUpdate = lastUpdate, activeAccounts = 3))
    }

    @Test
    fun withoutActiveAccountsNothingIsDue() {
        val lastUpdate = now.minus(Duration.ofDays(3))

        assertFalse(rule.isDue(lastSuccessfulUpdate = lastUpdate, activeAccounts = 0))
        assertFalse(rule.isDue(lastSuccessfulUpdate = null, activeAccounts = 0))
    }

    @Test
    fun accountsThatWereNeverUpdatedAreDue() {
        assertTrue(rule.isDue(lastSuccessfulUpdate = null, activeAccounts = 1))
    }

    @Test
    fun anUpdateInTheFutureIsNotDueAsOnIos() {
        // For example after the phone's clock was put back
        val lastUpdate = now.plus(Duration.ofDays(1))

        assertFalse(rule.isDue(lastSuccessfulUpdate = lastUpdate, activeAccounts = 1))
    }
}
