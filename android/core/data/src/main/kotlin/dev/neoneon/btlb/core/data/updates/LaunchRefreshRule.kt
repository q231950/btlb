package dev.neoneon.btlb.core.data.updates

import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Whether the app updates all active accounts when it starts, the rule of
 * `BTLBAppViewModel.refresh()` on iOS: when there is an active account and the last successful
 * update, by people or by the app, is more than 12 hours ago.
 *
 * Unlike iOS, accounts that were never updated since this version (for example after upgrading
 * from a version without update dates) are updated too; iOS skips them until a first update.
 *
 * @param maxAge how old the last update may be before the app updates at launch
 */
class LaunchRefreshRule(
    private val clock: Clock,
    private val maxAge: Duration = Duration.ofHours(12),
) {

    /**
     * @param lastSuccessfulUpdate when the accounts were last updated successfully, see
     * [lastSuccessfulUpdate]
     * @param activeAccounts how many accounts are active
     */
    fun isDue(lastSuccessfulUpdate: Instant?, activeAccounts: Int): Boolean {
        if (activeAccounts == 0) return false
        if (lastSuccessfulUpdate == null) return true

        return Duration.between(lastSuccessfulUpdate, clock.instant()) > maxAge
    }
}
