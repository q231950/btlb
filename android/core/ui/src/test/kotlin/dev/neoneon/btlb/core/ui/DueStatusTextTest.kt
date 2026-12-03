package dev.neoneon.btlb.core.ui

import android.content.Context
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.DueStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

/**
 * The texts of [DueStatus] in English and German, the same as on iOS, with their plurals.
 */
@RunWith(AndroidJUnit4::class)
class DueStatusTextTest {

    private val resources: Resources
        get() = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    @Config(qualifiers = "en")
    fun englishTexts() {
        assertEquals("Overdue by 1 day", DueStatus.Overdue(days = 1).text(resources))
        assertEquals("Overdue by 3 days", DueStatus.Overdue(days = 3).text(resources))
        assertEquals("Due today", DueStatus.DueToday.text(resources))
        assertEquals("Due tomorrow", DueStatus.DueTomorrow.text(resources))
        assertEquals("Due in 2 days", DueStatus.DueIn(days = 2).text(resources))
        assertEquals("Due in 12 days", DueStatus.DueIn(days = 12).text(resources))
    }

    @Test
    @Config(qualifiers = "de")
    fun germanTexts() {
        assertEquals("1 Tag überfällig", DueStatus.Overdue(days = 1).text(resources))
        assertEquals("3 Tage überfällig", DueStatus.Overdue(days = 3).text(resources))
        assertEquals("Heute fällig", DueStatus.DueToday.text(resources))
        assertEquals("Morgen fällig", DueStatus.DueTomorrow.text(resources))
        assertEquals("Fällig in 2 Tagen", DueStatus.DueIn(days = 2).text(resources))
        assertEquals("Fällig in 12 Tagen", DueStatus.DueIn(days = 12).text(resources))
    }

    @Test
    fun dueDatesInTheLongFormOfTheLanguage() {
        val date = LocalDate.of(2026, 11, 17)

        assertEquals("November 17, 2026", formatDueDate(date, Locale.US))
        assertEquals("17. November 2026", formatDueDate(date, Locale.GERMANY))
    }
}
