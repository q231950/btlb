package dev.neoneon.btlb.core.ui.export

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import dev.neoneon.btlb.core.model.BibliographicRecord
import dev.neoneon.btlb.core.model.BibliographyFormatter
import dev.neoneon.btlb.core.model.ExportFormat
import dev.neoneon.btlb.core.model.RisDocument
import java.io.File
import java.time.Clock

/**
 * Shares bibliographies through Android's share sheet, the counterpart of the `ShareLink`s of iOS's
 * `BibliographyExportMenu`: text and Markdown as plain text, RIS as a file that keeps its name and
 * is shared through a [FileProvider] (declared in the app's manifest with the authority
 * `<application ID>.fileprovider`, which gives access to `cache/export` only), so Citavi and Zotero
 * import it.
 *
 * @param uriFor the content URI that others can read the file at, the FileProvider's by default
 */
class BibliographyExporter(
    private val context: Context,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val uriFor: (File) -> Uri = { file ->
        FileProvider.getUriForFile(context, authority(context), file)
    },
) {

    /**
     * Opens the share sheet with the records in the given format.
     *
     * @param name what is exported, which names the share and the RIS file
     */
    fun share(format: ExportFormat, name: String, records: List<BibliographicRecord>) {
        val chooser = Intent.createChooser(shareIntent(format, name, records), name)
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /** The intent that sends the records in the given format; RIS writes its file first. */
    internal fun shareIntent(format: ExportFormat, name: String, records: List<BibliographicRecord>): Intent {
        val intent = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TITLE, name)

        return when (format) {
            ExportFormat.TEXT -> intent
                .setType(TEXT_MIME_TYPE)
                .putExtra(Intent.EXTRA_TEXT, BibliographyFormatter.plainText(records))
            // A plain string, which every receiver of text takes
            ExportFormat.MARKDOWN -> intent
                .setType(TEXT_MIME_TYPE)
                .putExtra(Intent.EXTRA_TEXT, BibliographyFormatter.markdown(records))
            ExportFormat.RIS -> {
                val file = writeRisFile(name, records)
                val uri = uriFor(file)
                intent
                    .setType(RisDocument.MIME_TYPE)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    // The share sheet's preview and the receiver both read the file
                    .also { it.clipData = ClipData.newRawUri(file.name, uri) }
            }
        }
    }

    /**
     * Writes the RIS file into a folder of its own in the cache, after removing what earlier shares
     * left there for more than a day.
     */
    private fun writeRisFile(name: String, records: List<BibliographicRecord>): File {
        val exports = File(context.cacheDir, EXPORT_DIRECTORY)
        pruneOldExports(exports)

        return RisDocument(name, records).writeTo(exports)
    }

    private fun pruneOldExports(exports: File) {
        val oldest = clock.millis() - MAX_AGE_MILLIS
        File(exports, "RIS").listFiles()
            ?.filter { it.lastModified() < oldest }
            ?.forEach { it.deleteRecursively() }
    }

    companion object {

        /** The folder of the cache the FileProvider shares from, see `export_file_paths.xml` of the app */
        const val EXPORT_DIRECTORY = "export"

        private const val TEXT_MIME_TYPE = "text/plain"
        private const val MAX_AGE_MILLIS = 24L * 60 * 60 * 1000

        /** The authority of the app's FileProvider */
        fun authority(context: Context): String = "${context.packageName}.fileprovider"
    }
}
