package dev.neoneon.btlb.core.data.updates

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant

/**
 * [DataStoreAccountUpdateDates] with its file in a temporary folder.
 */
@RunWith(AndroidJUnit4::class)
class DataStoreAccountUpdateDatesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val earlier: Instant = Instant.parse("2026-11-03T06:00:00Z")
    private val later: Instant = Instant.parse("2026-11-03T11:30:00Z")

    private fun TestScope.dates() = DataStoreAccountUpdateDates(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "account_updates.preferences_pb")
        },
    )

    @Test
    fun withoutUpdatesThereAreNoDates() = runTest {
        val dates = dates()

        assertNull(dates.lastManualUpdate.first())
        assertNull(dates.lastAutomaticUpdate.first())
        assertNull(dates.lastSuccessfulUpdate())
    }

    @Test
    fun manualAndAutomaticUpdatesAreKeptApart() = runTest {
        val dates = dates()

        dates.setLastUpdate(UpdateTrigger.MANUAL, earlier)
        dates.setLastUpdate(UpdateTrigger.AUTOMATIC, later)

        assertEquals(earlier, dates.lastManualUpdate.first())
        assertEquals(later, dates.lastAutomaticUpdate.first())
    }

    @Test
    fun theLastSuccessfulUpdateIsTheLaterOfBoth() = runTest {
        val dates = dates()

        dates.setLastUpdate(UpdateTrigger.AUTOMATIC, earlier)
        assertEquals(earlier, dates.lastSuccessfulUpdate())

        dates.setLastUpdate(UpdateTrigger.MANUAL, later)
        assertEquals(later, dates.lastSuccessfulUpdate())
    }

    @Test
    fun aNewerUpdateReplacesTheOlderOne() = runTest {
        val dates = dates()

        dates.setLastUpdate(UpdateTrigger.MANUAL, earlier)
        dates.setLastUpdate(UpdateTrigger.MANUAL, later)

        assertEquals(later, dates.lastManualUpdate.first())
    }
}
