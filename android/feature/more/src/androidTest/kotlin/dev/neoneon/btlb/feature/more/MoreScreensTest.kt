package dev.neoneon.btlb.feature.more

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.ReminderSettings
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.more.about.AboutScreen
import dev.neoneon.btlb.feature.more.about.SupportedLibraries
import dev.neoneon.btlb.feature.more.opensource.OpenSourceScreen
import dev.neoneon.btlb.feature.more.opensource.ThirdPartyLibraries
import dev.neoneon.btlb.feature.more.opensource.ThirdPartyLicensesScreen
import dev.neoneon.btlb.feature.more.settings.SettingsScreen
import dev.neoneon.btlb.feature.more.settings.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/**
 * The More screens with their states, with Compose's accessibility checks on Android 14 and later
 * (ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class MoreScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            composeTestRule.enableAccessibilityChecks()
        }
    }

    // More

    @Test
    fun moreLeadsToSettingsAboutAndOpenSource() {
        val opened = mutableListOf<String>()
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                MoreScreen(
                    onSettings = { opened += "settings" },
                    onAbout = { opened += "about" },
                    onOpenSource = { opened += "open source" },
                )
            }
        }

        composeTestRule.onNodeWithText(string(R.string.settings_title)).performClick()
        composeTestRule.onNodeWithText(string(R.string.about_title)).performClick()
        composeTestRule.onNodeWithText(string(R.string.open_source_title)).performClick()

        assertEquals(listOf("settings", "about", "open source"), opened)
    }

    // Settings

    private val loaded = SettingsUiState.Loaded(
        settings = ReminderSettings(),
        notificationsAllowed = true,
        lastAutomaticUpdate = null,
        lastManualUpdate = null,
        version = "1.0.0-beta.5",
        zone = ZoneId.of("Europe/Berlin"),
    )

    private class SettingsEvents {
        val notifications = mutableListOf<Boolean>()
        var allowed = 0
        val accountUpdates = mutableListOf<Boolean>()
    }

    private fun showSettings(state: SettingsUiState, canRequestPermission: Boolean = true): SettingsEvents {
        val events = SettingsEvents()
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onNotificationsEnabledChange = { events.notifications += it },
                    onAllowNotifications = { events.allowed++ },
                    canRequestPermission = canRequestPermission,
                    onReminderDaysChange = {},
                    onAccountUpdateNotificationsChange = { events.accountUpdates += it },
                )
            }
        }
        return events
    }

    @Test
    fun withNotificationsAllowedSettingsShowTheReminderDaysAndUpdates() {
        val events = showSettings(loaded)

        composeTestRule.onNodeWithText(string(R.string.settings_notifications_title)).assertIsOn()
        composeTestRule.onNodeWithText(context.resources.getQuantityString(R.plurals.settings_reminder_days_value, 3, 3))
            .assertExists()
        composeTestRule.onNodeWithText(string(R.string.settings_account_updates_title)).assertIsOff()
        composeTestRule.onNodeWithText(string(R.string.settings_last_automatic_update_never)).performScrollTo()
        composeTestRule.onNodeWithText(string(R.string.settings_last_manual_update_never)).performScrollTo()
        composeTestRule.onNodeWithText(string(R.string.settings_notifications_not_allowed)).assertDoesNotExist()

        composeTestRule.onNodeWithText(string(R.string.settings_account_updates_title)).performClick()
        composeTestRule.onNodeWithText(string(R.string.settings_notifications_title)).performClick()

        assertEquals(listOf(true), events.accountUpdates)
        assertEquals(listOf(false), events.notifications)
    }

    @Test
    fun whenAndroidDoesntAllowNotificationsSettingsOfferToAllowThem() {
        val events = showSettings(loaded.copy(notificationsAllowed = false), canRequestPermission = true)

        composeTestRule.onNodeWithText(string(R.string.settings_notifications_not_allowed)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.settings_reminder_days_title)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.settings_allow_notifications)).performClick()

        assertEquals(1, events.allowed)
    }

    @Test
    fun whenThePermissionCantBeAskedForSettingsLeadToTheSystemSettings() {
        val events = showSettings(loaded.copy(notificationsAllowed = false), canRequestPermission = false)

        composeTestRule.onNodeWithText(string(R.string.settings_notifications_not_allowed_text)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.settings_open_system_settings)).performClick()

        assertEquals(1, events.allowed)
    }

    @Test
    fun withNotificationsOffTheirDetailsAreHidden() {
        val events = showSettings(loaded.copy(settings = ReminderSettings(notificationsEnabled = false)))

        composeTestRule.onNodeWithText(string(R.string.settings_notifications_title)).assertIsOff()
        composeTestRule.onNodeWithText(string(R.string.settings_reminder_days_title)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.settings_notifications_not_allowed)).assertDoesNotExist()

        composeTestRule.onNodeWithText(string(R.string.settings_notifications_title)).performClick()
        assertEquals(listOf(true), events.notifications)
    }

    @Test
    fun theDatesOfTheLastUpdatesAreShown() {
        showSettings(
            loaded.copy(
                lastAutomaticUpdate = Instant.parse("2026-11-03T04:02:00Z"),
                lastManualUpdate = Instant.parse("2026-11-02T18:30:00Z"),
            ),
        )

        composeTestRule.onNodeWithText(string(R.string.settings_last_automatic_update_never)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.settings_last_manual_update_never)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.settings_version, "1.0.0-beta.5")).performScrollTo()
    }

    // About

    @Test
    fun aboutListsTheSupportedLibrariesAndOffersToRateBtlb() {
        var rated = 0
        val hamburg = Library("HAMBURGPUBLIC", "Hamburg", "Bücherhallen Hamburg", enabledForLogin = true, enabledForSearch = true)
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                AboutScreen(
                    libraries = SupportedLibraries.Loaded(listOf(hamburg)),
                    onBack = {},
                    onRate = { rated++ },
                    onPrivacyPolicy = {},
                )
            }
        }

        composeTestRule.onNodeWithText(string(R.string.about_rate)).performClick()
        composeTestRule.onNodeWithText(string(R.string.about_privacy_on_device)).performScrollTo()
        composeTestRule.onNodeWithText("Bücherhallen Hamburg").performScrollTo()

        assertEquals(1, rated)
    }

    // Open Source

    @Test
    fun openSourceLinksTheLicenceTheRepositoryAndTheThirdPartyLicences() {
        val opened = mutableListOf<String>()
        var thirdParty = 0
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                OpenSourceScreen(onBack = {}, onOpenUrl = { opened += it }, onThirdPartyLicenses = { thirdParty++ })
            }
        }

        composeTestRule.onNodeWithText(string(R.string.open_source_gpl)).performScrollTo().performClick()
        composeTestRule.onNodeWithText(string(R.string.open_source_repository)).performScrollTo().performClick()
        composeTestRule.onNodeWithText(string(R.string.open_source_third_party_licenses)).performScrollTo().performClick()

        assertEquals(listOf(MoreLinks.GPL_3, MoreLinks.REPOSITORY), opened)
        assertEquals(1, thirdParty)
    }

    @Test
    fun theThirdPartyLibrariesOpenTheirLicence() {
        val opened = mutableListOf<String>()
        composeTestRule.setContent {
            BtlbTheme(dynamicColor = false) {
                ThirdPartyLicensesScreen(
                    libraries = listOf(ThirdPartyLibraries.paper),
                    onBack = {},
                    onOpenUrl = { opened += it },
                )
            }
        }

        composeTestRule.onNodeWithText("paper").performClick()

        assertEquals(listOf(MoreLinks.GPL_3), opened)
    }
}
