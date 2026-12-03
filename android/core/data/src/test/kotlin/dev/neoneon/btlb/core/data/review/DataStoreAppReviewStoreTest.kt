package dev.neoneon.btlb.core.data.review

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.AppReviewCounts
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant

/**
 * [DataStoreAppReviewStore] with its file in a temporary folder.
 */
@RunWith(AndroidJUnit4::class)
class DataStoreAppReviewStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store() = DataStoreAppReviewStore(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "app_review.preferences_pb")
        },
    )

    @Test
    fun renewalsAndLaunchesAreCounted() = runTest {
        val store = store()

        store.recordRenewal()
        store.recordRenewal()
        store.recordLaunch()

        assertEquals(AppReviewCounts(renewals = 2, launches = 1), store.counts())
    }

    @Test
    fun askingForARatingStartsTheCountsAgain() = runTest {
        val store = store()
        store.recordRenewal()
        store.recordLaunch()
        val now = Instant.parse("2026-11-03T11:00:00Z")

        store.recordRequest(now)

        assertEquals(AppReviewCounts(renewals = 0, launches = 0, lastRequest = now), store.counts())
    }
}
