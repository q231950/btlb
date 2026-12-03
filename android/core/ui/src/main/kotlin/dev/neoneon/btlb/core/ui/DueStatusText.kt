package dev.neoneon.btlb.core.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.neoneon.btlb.core.model.DueStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// The texts of DueStatus, for example "Due tomorrow" or "Overdue by 3 days", the counterpart of
// DueStatus.text in the iOS Loans package, with the same English and German texts.

/** The status as people read it, for example "Due in 12 days". */
@Composable
fun dueStatusText(status: DueStatus): String = when (status) {
    is DueStatus.Overdue ->
        pluralStringResource(R.plurals.due_status_overdue, status.days, status.days)
    DueStatus.DueToday -> stringResource(R.string.due_status_due_today)
    DueStatus.DueTomorrow -> stringResource(R.string.due_status_due_tomorrow)
    is DueStatus.DueIn ->
        pluralStringResource(R.plurals.due_status_due_in, status.days, status.days)
}

/** The status as people read it, for example "Due in 12 days", outside of Compose. */
fun DueStatus.text(resources: Resources): String = when (this) {
    is DueStatus.Overdue -> resources.getQuantityString(R.plurals.due_status_overdue, days, days)
    DueStatus.DueToday -> resources.getString(R.string.due_status_due_today)
    DueStatus.DueTomorrow -> resources.getString(R.string.due_status_due_tomorrow)
    is DueStatus.DueIn -> resources.getQuantityString(R.plurals.due_status_due_in, days, days)
}

/**
 * A due date in the long form of the given locale, for example "17 November 2026" or
 * "17. November 2026", as iOS shows it (`.long`).
 */
fun formatDueDate(date: LocalDate, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).format(date)

/** A due date in the long form of the app's language, see [formatDueDate]. */
@Composable
fun formattedDueDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return formatDueDate(date, locale)
}
