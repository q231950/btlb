package dev.neoneon.btlb.feature.more.settings

import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.core.testing.FakeAccountUpdateDates
import dev.neoneon.btlb.core.testing.FakeReminderSettings
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * [SettingsViewModel] with fake settings and update dates (ADR 0013).
 */
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")
    private val settings = FakeReminderSettings()
    private val updateDates = FakeAccountUpdateDates()
    private var allowed = true

    private fun TestScope.viewModel(): SettingsViewModel {
        val viewModel = SettingsViewModel(settings, updateDates, { allowed }, "1.0.0-beta.5", zone)
        backgroundScope.launch { viewModel.uiState.collect {} }
        return viewModel
    }

    private suspend fun SettingsViewModel.loaded(
        predicate: (SettingsUiState.Loaded) -> Boolean = { true },
    ): SettingsUiState.Loaded =
        uiState.first { it is SettingsUiState.Loaded && predicate(it) } as SettingsUiState.Loaded

    @Test
    fun showsTheSettingsAndTheDatesOfTheLastUpdates() = runTest {
        val automatic = Instant.parse("2026-11-03T04:02:00Z")
        val manual = Instant.parse("2026-11-02T18:30:00Z")
        updateDates.setLastUpdate(UpdateTrigger.AUTOMATIC, automatic)
        updateDates.setLastUpdate(UpdateTrigger.MANUAL, manual)

        val state = viewModel().loaded()

        assertEquals(ReminderSettings(), state.settings)
        assertTrue(state.notificationsAllowed)
        assertEquals(automatic, state.lastAutomaticUpdate)
        assertEquals(manual, state.lastManualUpdate)
        assertEquals("1.0.0-beta.5", state.version)
        assertTrue(state.showsNotificationDetails)
        assertFalse(state.showsNotAllowed)
    }

    @Test
    fun withoutUpdatesThereAreNoDates() = runTest {
        val state = viewModel().loaded()

        assertNull(state.lastAutomaticUpdate)
        assertNull(state.lastManualUpdate)
    }

    @Test
    fun switchingNotificationsOffIsStoredAndHidesTheirDetails() = runTest {
        val viewModel = viewModel()

        viewModel.setNotificationsEnabled(false)

        val state = viewModel.loaded { !it.settings.notificationsEnabled }
        assertFalse(settings.value.notificationsEnabled)
        assertFalse(state.showsNotificationDetails)
        assertFalse(state.showsNotAllowed)
    }

    @Test
    fun whenAndroidDoesntAllowNotificationsSettingsSaySo() = runTest {
        allowed = false

        val state = viewModel().loaded()

        assertTrue(state.showsNotAllowed)
        assertFalse(state.showsNotificationDetails)
    }

    @Test
    fun allowingNotificationsIsNoticedWhenAskedAgain() = runTest {
        allowed = false
        val viewModel = viewModel()
        viewModel.loaded()

        allowed = true
        viewModel.refreshNotificationsAllowed()

        assertTrue(viewModel.loaded { it.notificationsAllowed }.showsNotificationDetails)
    }

    @Test
    fun theReminderDaysAreStoredWithin2And7() = runTest {
        val viewModel = viewModel()

        viewModel.setReminderDays(7)
        assertEquals(7, viewModel.loaded { it.settings.reminderDays == 7 }.settings.reminderDays)

        viewModel.setReminderDays(12)
        assertEquals(7, settings.value.reminderDays)

        viewModel.setReminderDays(1)
        assertEquals(2, viewModel.loaded { it.settings.reminderDays == 2 }.settings.reminderDays)
    }

    @Test
    fun accountUpdateNotificationsAreStored() = runTest {
        val viewModel = viewModel()

        viewModel.setAccountUpdateNotifications(true)

        assertTrue(viewModel.loaded { it.settings.accountUpdateNotifications }.settings.accountUpdateNotifications)
        assertTrue(settings.value.accountUpdateNotifications)
    }

    @Test
    fun updateDatesAreShownWithTheLongDateAndTheTimeInTheirZone() {
        val text = formatUpdate(Instant.parse("2026-11-03T04:02:00Z"), zone, Locale.UK)

        // The words between date and time depend on the JDK's locale data
        assertTrue(text, text.startsWith("3 November 2026"))
        assertTrue(text, text.endsWith("05:02"))
    }
}
