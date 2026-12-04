package dev.neoneon.btlb.core.ui.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.model.BibliographicRecord
import dev.neoneon.btlb.core.model.BibliographicRecord.Creator
import dev.neoneon.btlb.core.model.BibliographyFormatter
import dev.neoneon.btlb.core.model.ExportFormat
import dev.neoneon.btlb.core.model.RisDocument
import dev.neoneon.btlb.core.model.RisWriter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * [BibliographyExporter] on Robolectric: the share intents of the three formats and the RIS file
 * they point at. The FileProvider needs the app's manifest, so the tests give the exporter their own
 * way to make the file's URI.
 */
@RunWith(AndroidJUnit4::class)
class BibliographyExporterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val exports = File(context.cacheDir, BibliographyExporter.EXPORT_DIRECTORY)
    private val sharedFiles = mutableListOf<File>()

    private val exporter = BibliographyExporter(
        context = context,
        clock = Clock.fixed(now, ZoneOffset.UTC),
        uriFor = { file ->
            sharedFiles += file
            Uri.parse("content://dev.neoneon.btlb.test.fileprovider/export/${file.name}")
        },
    )

    private val records = listOf(
        BibliographicRecord(
            title = "Trauriger Tiger",
            creators = listOf(Creator(Creator.Role.AUTHOR, lastName = "Sinno", firstName = "Neige")),
            place = "München",
            publisher = "dtv",
            date = "2024",
            isbn = "978-3-423-28422-6",
        ),
    )

    @Before
    fun setUp() {
        exports.deleteRecursively()
    }

    @After
    fun tearDown() {
        exports.deleteRecursively()
    }

    @Test
    fun textIsSharedAsPlainText() {
        val intent = exporter.shareIntent(ExportFormat.TEXT, "Bookmarks", records)

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("text/plain", intent.type)
        assertEquals(BibliographyFormatter.plainText(records), intent.getStringExtra(Intent.EXTRA_TEXT))
        assertEquals("Bookmarks", intent.getStringExtra(Intent.EXTRA_TITLE))
    }

    @Test
    fun markdownIsSharedAsAPlainStringWhichEveryReceiverOfTextTakes() {
        val intent = exporter.shareIntent(ExportFormat.MARKDOWN, "Bookmarks", records)

        assertEquals("text/plain", intent.type)
        assertEquals(BibliographyFormatter.markdown(records), intent.getStringExtra(Intent.EXTRA_TEXT))
        assertTrue(intent.getStringExtra(Intent.EXTRA_TEXT)!!.startsWith("## Trauriger Tiger"))
    }

    @Test
    fun risIsSharedAsAFileThatKeepsItsName() {
        val intent = exporter.shareIntent(ExportFormat.RIS, "Gibson : Neuromancer", records)

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals(RisDocument.MIME_TYPE, intent.type)
        assertEquals("application/x-research-info-systems", intent.type)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)

        val file = sharedFiles.single()
        assertEquals("Gibson - Neuromancer.ris", file.name)
        assertTrue(file.startsWith(exports))
        assertEquals(RisWriter.string(records), file.readText())

        val uri: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM)
        assertEquals("content://dev.neoneon.btlb.test.fileprovider/export/Gibson - Neuromancer.ris", uri.toString())
        assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
    }

    @Test
    fun everyRisShareGetsAFileOfItsOwn() {
        exporter.shareIntent(ExportFormat.RIS, "Bookmarks", records)
        exporter.shareIntent(ExportFormat.RIS, "Bookmarks", records)

        assertEquals(2, sharedFiles.size)
        assertFalse(sharedFiles[0].parentFile == sharedFiles[1].parentFile)
        assertTrue(sharedFiles.all { it.exists() })
    }

    @Test
    fun filesOfEarlierSharesAreRemovedAfterADay() {
        val old = File(exports, "RIS/old").apply { mkdirs() }
        File(old, "Old.ris").writeText("TY  - BOOK")
        old.setLastModified(now.minusSeconds(2 * 24 * 60 * 60).toEpochMilli())
        val recent = File(exports, "RIS/recent").apply { mkdirs() }
        File(recent, "Recent.ris").writeText("TY  - BOOK")
        recent.setLastModified(now.minusSeconds(60 * 60).toEpochMilli())

        exporter.shareIntent(ExportFormat.RIS, "Bookmarks", records)

        assertFalse(old.exists())
        assertTrue(recent.exists())
    }

    @Test
    fun theAuthorityIsTheApplicationIdWithFileprovider() {
        assertEquals("${context.packageName}.fileprovider", BibliographyExporter.authority(context))
    }
}
