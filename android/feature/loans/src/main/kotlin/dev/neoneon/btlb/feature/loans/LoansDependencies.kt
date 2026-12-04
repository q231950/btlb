package dev.neoneon.btlb.feature.loans

import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.review.AppReviewStore
import dev.neoneon.btlb.core.data.settings.ReminderSettingsStore
import java.time.Clock

/**
 * What the loan screens need from the app's container (manual dependency injection, ADR 0004).
 * The app's `AppContainer` implements it; tests pass their own with fakes.
 */
interface LoansDependencies {

    /** The stored loans, which renewals go through */
    val accountRepository: AccountRepository

    /** The bookmarks, which the loan detail bookmarks the loan in */
    val bookmarkRepository: BookmarkRepository

    /** The clock that says which day it is, for the due status of loans */
    val clock: Clock

    /** Counts successful renewals, after which BTLB may ask for a rating */
    val appReview: AppReviewStore

    /** When loans are reminded of, for the next reminder in the loan detail */
    val reminderSettings: ReminderSettingsStore

    /**
     * Whether Android lets BTLB post notifications now: the app's notifications aren't switched
     * off in the system settings and, from Android 13 on, the permission is granted. Without it
     * no reminder is posted, so the loan detail doesn't promise one.
     */
    fun notificationsAllowed(): Boolean
}
