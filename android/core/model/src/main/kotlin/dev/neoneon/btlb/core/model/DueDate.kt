package dev.neoneon.btlb.core.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/**
 * Due dates as paper sends them, for example `03.11.2026`.
 *
 * iOS reads them with a `DateFormatter` with the format `dd.MM.yyyy`. Days and months without a
 * leading zero are read as well. A due date is a day without a time, so it doesn't depend on the
 * time zone.
 */
object DueDate {

    private val formatter: DateTimeFormatter = DateTimeFormatter
        .ofPattern("d.M.uuuu", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    /**
     * The day of a due date from paper, or `null` if there is none or it isn't a date, for example
     * `31.02.2026`.
     */
    fun parse(text: String): LocalDate? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null

        return try {
            LocalDate.parse(trimmed, formatter)
        } catch (e: DateTimeParseException) {
            null
        }
    }
}
