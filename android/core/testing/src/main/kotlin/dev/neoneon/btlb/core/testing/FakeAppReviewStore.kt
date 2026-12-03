package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.data.review.AppReviewStore
import dev.neoneon.btlb.core.model.AppReviewCounts
import java.time.Instant

/**
 * [AppReviewStore] in memory.
 */
class FakeAppReviewStore(var value: AppReviewCounts = AppReviewCounts()) : AppReviewStore {

    override suspend fun counts(): AppReviewCounts = value

    override suspend fun recordRenewal() {
        value = value.copy(renewals = value.renewals + 1)
    }

    override suspend fun recordLaunch() {
        value = value.copy(launches = value.launches + 1)
    }

    override suspend fun recordRequest(instant: Instant) {
        value = AppReviewCounts(lastRequest = instant)
    }
}
