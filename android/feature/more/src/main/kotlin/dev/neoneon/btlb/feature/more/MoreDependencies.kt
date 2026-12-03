package dev.neoneon.btlb.feature.more

import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import dev.neoneon.btlb.core.data.updates.AccountUpdateDates
import dev.neoneon.btlb.core.paper.PaperGateway
import java.time.Clock

/**
 * What the More screens need from the app's container (manual dependency injection, ADR 0004).
 * The app's `AppContainer` implements it; tests pass their own with fakes.
 */
interface MoreDependencies {

    /** The settings of reminders and notifications, which Settings changes */
    val reminderSettings: ReminderSettingsStore

    /** When the accounts were last updated, by people and by the app */
    val updateDates: AccountUpdateDates

    /** For paper's list of supported libraries in About */
    val paperGateway: PaperGateway

    /** The time zone the update dates are shown in */
    val clock: Clock

    /** The app's version, for example `1.0.0-beta.5` */
    val appVersion: String

    /**
     * Whether Android lets BTLB post notifications now: the app's notifications aren't switched
     * off in the system settings and, from Android 13 on, the permission is granted
     */
    fun notificationsAllowed(): Boolean

    /**
     * The third-party libraries in the app with their licences, as the AboutLibraries Gradle plugin
     * lists them when the app is built (`aboutlibraries.json`), `null` if there is no list
     */
    suspend fun thirdPartyLibrariesJson(): String?
}

/** The addresses the More screens link to */
object MoreLinks {
    /** BTLB's source code */
    const val REPOSITORY = "https://github.com/q231950/btlb"

    /** paper's source code, which talks to the libraries */
    const val PAPER_REPOSITORY = "https://github.com/q231950/paper"

    /** The licence of BTLB and paper, as on iOS */
    const val GPL_3 = "https://opensource.org/license/gpl-3-0"

    /** The privacy policy, also given in Google Play (ADR 0015) */
    const val PRIVACY_POLICY = "https://github.com/q231950/btlb/blob/main/android/PRIVACY.md"

    /** BTLB on Google Play, where people rate it */
    const val PLAY_STORE = "https://play.google.com/store/apps/details?id=dev.neoneon.btlb"
}
