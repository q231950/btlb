package dev.neoneon.btlb.feature.more.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.data.updates.AccountUpdateDates
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.feature.more.MoreDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** What Settings shows. */
sealed interface SettingsUiState {

    /** The settings haven't been read yet. */
    data object Loading : SettingsUiState

    /**
     * @property notificationsAllowed whether Android lets BTLB post notifications
     * @property lastAutomaticUpdate when the app last updated the accounts by itself
     * @property lastManualUpdate when people last updated the accounts
     * @property zone the time zone the update dates are shown in
     */
    data class Loaded(
        val settings: ReminderSettings,
        val notificationsAllowed: Boolean,
        val lastAutomaticUpdate: Instant?,
        val lastManualUpdate: Instant?,
        val version: String,
        val zone: ZoneId,
    ) : SettingsUiState {

        /** Whether the reminder days and the other notification settings are shown, as on iOS */
        val showsNotificationDetails: Boolean
            get() = settings.notificationsEnabled && notificationsAllowed

        /** Whether to say that Android doesn't allow notifications, though they are switched on */
        val showsNotAllowed: Boolean
            get() = settings.notificationsEnabled && !notificationsAllowed
    }
}

/**
 * Settings (ADR 0004), the counterpart of iOS's `SettingsViewModel`: notifications on or off, the
 * reminder days, account update notifications, and when the accounts were last updated. Changes
 * are stored right away; the app follows them (reminders and background work, ADR 0009).
 *
 * @param notificationsAllowed whether Android lets BTLB post notifications now; asked again with
 * [refreshNotificationsAllowed] when the screen shows again, for example after the system settings
 */
class SettingsViewModel(
    private val reminderSettings: ReminderSettingsStore,
    updateDates: AccountUpdateDates,
    private val notificationsAllowed: () -> Boolean,
    private val version: String,
    private val zone: ZoneId,
) : ViewModel() {

    private val allowed = MutableStateFlow(notificationsAllowed())

    val uiState: StateFlow<SettingsUiState> = combine(
        reminderSettings.settings,
        allowed,
        updateDates.lastAutomaticUpdate,
        updateDates.lastManualUpdate,
    ) { settings, allowed, automatic, manual ->
        SettingsUiState.Loaded(
            settings = settings,
            notificationsAllowed = allowed,
            lastAutomaticUpdate = automatic,
            lastManualUpdate = manual,
            version = version,
            zone = zone,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = SettingsUiState.Loading,
    )

    /**
     * Switches notifications on or off. Switching them on doesn't ask Android for the permission;
     * the screen does, as only it can.
     */
    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { reminderSettings.setNotificationsEnabled(enabled) }
    }

    /** @param days from 2 to 7, other values are brought into that range */
    fun setReminderDays(days: Int) {
        val inRange = days.coerceIn(ReminderSettings.MIN_REMINDER_DAYS, ReminderSettings.MAX_REMINDER_DAYS)
        viewModelScope.launch { reminderSettings.setReminderDays(inRange) }
    }

    fun setAccountUpdateNotifications(enabled: Boolean) {
        viewModelScope.launch { reminderSettings.setAccountUpdateNotifications(enabled) }
    }

    /** Asks Android again whether notifications are allowed, for example after a permission request. */
    fun refreshNotificationsAllowed() {
        allowed.value = notificationsAllowed()
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: MoreDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    reminderSettings = dependencies.reminderSettings,
                    updateDates = dependencies.updateDates,
                    notificationsAllowed = dependencies::notificationsAllowed,
                    version = dependencies.appVersion,
                    zone = dependencies.clock.zone,
                )
            }
        }
    }
}
