package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.data.settings.PostedReminders
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.model.ReminderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * [ReminderSettingsStore] in memory, for tests that aren't about DataStore.
 */
class FakeReminderSettings(initial: ReminderSettings = ReminderSettings()) : ReminderSettingsStore {

    private val state = MutableStateFlow(initial)

    override val settings: Flow<ReminderSettings> = state

    /** The settings as stored */
    var value: ReminderSettings
        get() = state.value
        set(value) {
            state.value = value
        }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        state.update { it.copy(notificationsEnabled = enabled) }
    }

    override suspend fun setReminderDays(days: Int) {
        state.update { it.copy(reminderDays = days) }
    }

    override suspend fun setAccountUpdateNotifications(enabled: Boolean) {
        state.update { it.copy(accountUpdateNotifications = enabled) }
    }

    override suspend fun setPreferredHour(hour: Int) {
        state.update { it.copy(preferredHour = hour) }
    }
}

/**
 * [PostedReminders] in memory.
 */
class FakePostedReminders : PostedReminders {

    /** The day stored last, `null` before anything was stored */
    var day: LocalDate? = null
        private set

    /** The keys stored last */
    var keys: Set<String> = emptySet()
        private set

    override suspend fun postedOn(day: LocalDate): Set<String> =
        if (day == this.day) keys else emptySet()

    override suspend fun setPosted(day: LocalDate, keys: Set<String>) {
        this.day = day
        this.keys = keys
    }
}
