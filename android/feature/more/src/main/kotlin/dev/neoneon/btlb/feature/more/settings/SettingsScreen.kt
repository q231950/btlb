package dev.neoneon.btlb.feature.more.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.more.MoreDependencies
import dev.neoneon.btlb.feature.more.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * Settings with its view model. Android is asked again whether notifications are allowed whenever
 * the screen shows, for example after people changed it in the system settings.
 */
@Composable
fun SettingsRoute(
    dependencies: MoreDependencies,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshNotificationsAllowed()
        onPauseOrDispose {}
    }
    val permission = rememberNotificationPermission(onResult = viewModel::refreshNotificationsAllowed)
    val context = LocalContext.current

    SettingsScreen(
        state = state,
        onBack = onBack,
        onNotificationsEnabledChange = { enabled ->
            viewModel.setNotificationsEnabled(enabled)
            if (enabled && permission.canRequest) permission.request()
        },
        onAllowNotifications = {
            if (permission.canRequest) permission.request() else context.openNotificationSettings()
        },
        canRequestPermission = permission.canRequest,
        onReminderDaysChange = viewModel::setReminderDays,
        onAccountUpdateNotificationsChange = viewModel::setAccountUpdateNotifications,
        modifier = modifier,
    )
}

/**
 * Settings, the counterpart of iOS's `SettingsSectionView`: notifications on or off with a hint
 * when Android doesn't allow them, and, while they are on and allowed, the reminder days, account
 * update notifications and when the accounts were last updated; then the app's version.
 *
 * @param onAllowNotifications asks Android for the permission, or opens the system settings when
 * it can't be asked for any more
 * @param canRequestPermission whether [onAllowNotifications] asks for the permission (Android 13
 * and later, before people denied it for good) or opens the system settings
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onAllowNotifications: () -> Unit,
    canRequestPermission: Boolean,
    onReminderDaysChange: (Int) -> Unit,
    onAccountUpdateNotificationsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_arrow_back),
                            contentDescription = stringResource(UiR.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        when (state) {
            SettingsUiState.Loading -> Box(modifier = Modifier.fillMaxSize().padding(padding))
            is SettingsUiState.Loaded -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState()),
            ) {
                SwitchItem(
                    title = stringResource(R.string.settings_notifications_title),
                    text = stringResource(R.string.settings_notifications_text),
                    checked = state.settings.notificationsEnabled,
                    onCheckedChange = onNotificationsEnabledChange,
                )
                if (state.showsNotAllowed) {
                    NotAllowedCard(canRequestPermission = canRequestPermission, onAllow = onAllowNotifications)
                }
                if (state.showsNotificationDetails) {
                    ReminderDays(days = state.settings.reminderDays, onDaysChange = onReminderDaysChange)
                    SwitchItem(
                        title = stringResource(R.string.settings_account_updates_title),
                        text = stringResource(R.string.settings_account_updates_text),
                        checked = state.settings.accountUpdateNotifications,
                        onCheckedChange = onAccountUpdateNotificationsChange,
                    )
                    UpdateDates(state)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = stringResource(R.string.settings_version, state.version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

/** A setting that is on or off, the whole row a switch for TalkBack, like iOS's `DescriptiveToggle` */
@Composable
private fun SwitchItem(
    title: String,
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        headlineContent = { Text(title) },
        supportingContent = { Text(text) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    )
}

/** iOS's hint when notifications aren't allowed, with a way to allow them */
@Composable
private fun NotAllowedCard(canRequestPermission: Boolean, onAllow: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_notifications_not_allowed),
                style = MaterialTheme.typography.titleSmall,
            )
            if (!canRequestPermission) {
                Text(
                    text = stringResource(R.string.settings_notifications_not_allowed_text),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            OutlinedButton(onClick = onAllow) {
                Text(
                    stringResource(
                        if (canRequestPermission) {
                            R.string.settings_allow_notifications
                        } else {
                            R.string.settings_open_system_settings
                        },
                    ),
                )
            }
        }
    }
}

/**
 * The reminder days, from 2 to 7, iOS's `DescriptiveSlider`. The slider moves freely and stores its
 * day when let go; TalkBack reads it as "3 days".
 */
@Composable
private fun ReminderDays(days: Int, onDaysChange: (Int) -> Unit) {
    var position by remember(days) { mutableFloatStateOf(days.toFloat()) }
    val shownDays = position.roundToInt()
    val daysText = pluralStringResource(R.plurals.settings_reminder_days_value, shownDays, shownDays)

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.settings_reminder_days_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.settings_reminder_days_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = daysText, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Slider(
            value = position,
            onValueChange = { position = it },
            onValueChangeFinished = { onDaysChange(position.roundToInt()) },
            valueRange = ReminderSettings.MIN_REMINDER_DAYS.toFloat()..ReminderSettings.MAX_REMINDER_DAYS.toFloat(),
            steps = ReminderSettings.MAX_REMINDER_DAYS - ReminderSettings.MIN_REMINDER_DAYS - 1,
            modifier = Modifier.semantics { stateDescription = daysText },
        )
    }
}

/** When the accounts were last updated by the app and by people, as on iOS */
@Composable
private fun UpdateDates(state: SettingsUiState.Loaded) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = state.lastAutomaticUpdate
                ?.let { stringResource(R.string.settings_last_automatic_update, formatUpdate(it, state.zone, locale)) }
                ?: stringResource(R.string.settings_last_automatic_update_never),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = state.lastManualUpdate
                ?.let { stringResource(R.string.settings_last_manual_update, formatUpdate(it, state.zone, locale)) }
                ?: stringResource(R.string.settings_last_manual_update_never),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/**
 * The date and time of an update, for example "3 November 2026, 10:15", iOS's long date with a
 * short time
 */
internal fun formatUpdate(instant: Instant, zone: ZoneId, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
        .withLocale(locale)
        .format(instant.atZone(zone))

/** Asking Android for the notification permission, from Android 13 on */
private class NotificationPermission(val canRequest: Boolean, val request: () -> Unit)

/**
 * The notification permission request. Android shows its dialog until people deny the permission
 * for good (usually twice); from then on only the system settings can allow notifications, so
 * [NotificationPermission.canRequest] is false. Before Android 13 there is no permission to ask
 * for.
 */
@Composable
private fun rememberNotificationPermission(onResult: () -> Unit): NotificationPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var deniedForGood by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null) {
            deniedForGood = !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        onResult()
    }
    val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    val canRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !granted && !deniedForGood

    return NotificationPermission(canRequest = canRequest) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Opens BTLB's notification settings in the system settings, as iOS opens the Settings app. */
private fun Context.openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    BtlbTheme(dynamicColor = false) {
        SettingsScreen(
            state = SettingsUiState.Loaded(
                settings = ReminderSettings(),
                notificationsAllowed = true,
                lastAutomaticUpdate = Instant.parse("2026-11-03T04:02:00Z"),
                lastManualUpdate = null,
                version = "1.0.0-beta.5",
                zone = ZoneId.of("Europe/Berlin"),
            ),
            onBack = {},
            onNotificationsEnabledChange = {},
            onAllowNotifications = {},
            canRequestPermission = false,
            onReminderDaysChange = {},
            onAccountUpdateNotificationsChange = {},
        )
    }
}
