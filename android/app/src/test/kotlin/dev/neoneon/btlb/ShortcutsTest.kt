package dev.neoneon.btlb

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * The launcher shortcuts of `res/xml/shortcuts.xml` (Step 10): that the manifest hands them to the
 * launcher, that their intents are what a launcher would start, that these resolve to
 * [MainActivity] and open what the shortcuts say, and that they have labels in both languages.
 */
@RunWith(AndroidJUnit4::class)
class ShortcutsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** A static shortcut as the file declares it */
    private data class Shortcut(
        val id: String,
        val intent: Intent,
        val shortLabelRes: Int,
        val longLabelRes: Int,
        val iconRes: Int,
    )

    private fun shortcuts(): List<Shortcut> {
        val ns = "http://schemas.android.com/apk/res/android"
        val parser = context.resources.getXml(R.xml.shortcuts)
        val shortcuts = mutableListOf<Shortcut>()
        var current: MutableMap<String, Any>? = null

        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "shortcut" -> current = mutableMapOf(
                    "id" to parser.getAttributeValue(ns, "shortcutId"),
                    "short" to parser.getAttributeResourceValue(ns, "shortcutShortLabel", 0),
                    "long" to parser.getAttributeResourceValue(ns, "shortcutLongLabel", 0),
                    "icon" to parser.getAttributeResourceValue(ns, "icon", 0),
                )
                // What a launcher builds from the intent element
                "intent" -> {
                    val intent = Intent(
                        parser.getAttributeValue(ns, "action"),
                        Uri.parse(parser.getAttributeValue(ns, "data")),
                    ).setClassName(
                        parser.getAttributeValue(ns, "targetPackage"),
                        parser.getAttributeValue(ns, "targetClass"),
                    )
                    val shortcut = current!!
                    shortcuts += Shortcut(
                        id = shortcut["id"] as String,
                        intent = intent,
                        shortLabelRes = shortcut["short"] as Int,
                        longLabelRes = shortcut["long"] as Int,
                        iconRes = shortcut["icon"] as Int,
                    )
                }
            }
        }
        return shortcuts
    }

    private fun shortcut(id: String) = shortcuts().single { it.id == id }

    @Test
    fun theManifestHandsTheShortcutsToTheLauncher() {
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            PackageManager.GET_META_DATA,
        )

        assertEquals(R.xml.shortcuts, info.metaData.getInt("android.app.shortcuts"))
    }

    @Test
    fun thereAreShortcutsForSearchAndForRenewingItems() {
        assertEquals(listOf("search", "renew"), shortcuts().map { it.id })
    }

    @Test
    fun theShortcutsStartTheMainActivityOfThisApp() {
        shortcuts().forEach { shortcut ->
            assertEquals(Intent.ACTION_VIEW, shortcut.intent.action)
            assertEquals(context.packageName, shortcut.intent.component?.packageName)
            assertEquals(MainActivity::class.java.name, shortcut.intent.component?.className)

            val resolved = context.packageManager.resolveActivity(shortcut.intent, 0)
            assertEquals(MainActivity::class.java.name, resolved?.activityInfo?.name)
        }
    }

    @Test
    fun theSearchShortcutOpensTheSearchWithoutSearching() {
        val link = shortcut("search").intent.appLink(id = 1)

        assertEquals(SearchLink(query = null, id = 1), link)
    }

    @Test
    fun theRenewShortcutOpensRenewItems() {
        val link = shortcut("renew").intent.appLink(id = 2)

        assertEquals(RenewItemsLink(id = 2), link)
    }

    @Test
    fun theShortcutsHaveLabelsAndIcons() {
        shortcuts().forEach { shortcut ->
            assertTrue(context.getString(shortcut.shortLabelRes).isNotBlank())
            assertTrue(context.getString(shortcut.longLabelRes).isNotBlank())
            assertNotEquals(0, shortcut.iconRes)
        }
        assertEquals("Search", context.getString(shortcut("search").shortLabelRes))
        assertEquals("Renew Items", context.getString(shortcut("renew").shortLabelRes))
    }

    @Config(qualifiers = "de")
    @Test
    fun theLabelsAreGerman() {
        assertEquals("Suchen", context.getString(shortcut("search").shortLabelRes))
        assertEquals("Medien verlängern", context.getString(shortcut("renew").shortLabelRes))
    }
}
