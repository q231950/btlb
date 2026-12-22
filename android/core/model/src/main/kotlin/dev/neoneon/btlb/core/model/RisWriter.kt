package dev.neoneon.btlb.core.model

import java.io.File
import java.util.UUID

/**
 * Writes [BibliographicRecord]s as RIS, which Citavi and Zotero import: the port of
 * `RISWriter.swift` (ADR 0016), which writes the same files.
 */
object RisWriter {

    private const val LINE_ENDING = "\r\n"

    /** The records as UTF-8, without a byte order mark */
    fun bytes(records: List<BibliographicRecord>): ByteArray = string(records).toByteArray(Charsets.UTF_8)

    /**
     * The records one after the other, separated by a blank line. Without records the string is
     * empty.
     */
    fun string(records: List<BibliographicRecord>): String =
        records.joinToString(LINE_ENDING) { record -> lines(record).joinToString(LINE_ENDING) + LINE_ENDING }

    private fun lines(record: BibliographicRecord): List<String> {
        val lines = mutableListOf("TY  - BOOK")

        fun field(tag: String, value: String?) {
            val single = singleLine(value)
            if (single.isNullOrEmpty()) return

            lines += "$tag  - $single"
        }

        fun creators(role: BibliographicRecord.Creator.Role): List<String> =
            record.creators.filter { it.role == role }.mapNotNull(::name)

        field("TI", record.title)
        for (author in creators(BibliographicRecord.Creator.Role.AUTHOR)) {
            field("AU", author)
        }
        for (editor in creators(BibliographicRecord.Creator.Role.EDITOR)) {
            field("A2", editor)
        }
        field("PY", record.date)
        field("PB", record.publisher)
        field("CY", record.place)
        field("SN", record.isbn)
        field("DO", record.doi)
        field("LA", record.language)
        field("ET", record.edition)
        field("T2", record.series)
        for (tag in record.tags) {
            field("KW", tag)
        }
        field("AB", record.abstract)
        field("CN", record.callNumber)
        field("UR", record.url)
        field("DB", record.libraryCatalog)

        // what RIS has no good tag for
        for (translator in creators(BibliographicRecord.Creator.Role.TRANSLATOR)) {
            field("N1", "Translator: $translator")
        }
        for (contributor in creators(BibliographicRecord.Creator.Role.CONTRIBUTOR)) {
            field("N1", "Contributor: $contributor")
        }
        singleLine(record.numberOfPages)?.takeIf { it.isNotEmpty() }?.let { field("N1", "Pages: $it") }
        singleLine(record.seriesNumber)?.takeIf { it.isNotEmpty() }?.let { field("N1", "Series number: $it") }
        // one note per line, a value can't span lines
        for (line in record.extra?.split(NEWLINE).orEmpty()) {
            field("N1", line)
        }

        lines += "ER  - "

        return lines
    }

    /** What Swift's `CharacterSet.newlines` has: the line breaks of Unicode */
    private val NEWLINE = Regex("""[\n\u000B\u000C\r\u0085  ]""")

    /** "Last, First", or the whole name for names without a given name */
    private fun name(creator: BibliographicRecord.Creator): String? {
        val lastName = singleLine(creator.lastName)
        if (lastName.isNullOrEmpty()) return null

        val firstName = singleLine(creator.firstName)
        if (firstName.isNullOrEmpty()) return lastName

        return "$lastName, $firstName"
    }

    /**
     * RIS values don't span lines: line breaks and other control characters become a space (runs of
     * them one space), and the result is trimmed. As a value follows its tag on the same line, it
     * can't be taken for a tag of its own.
     */
    internal fun singleLine(value: String?): String? {
        if (value == null) return null

        val result = StringBuilder()
        var lastWasSpace = false
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            index += Character.charCount(codePoint)

            val isBreak = Character.getType(codePoint) == Character.CONTROL.toInt() ||
                codePoint == LINE_SEPARATOR || codePoint == PARAGRAPH_SEPARATOR
            if (isBreak) {
                if (!lastWasSpace) result.append(' ')
                lastWasSpace = true
            } else {
                result.appendCodePoint(codePoint)
                lastWasSpace = codePoint == ' '.code
            }
        }

        return result.toString().trim { it == '\t' || Character.isSpaceChar(it) }
    }

    private const val LINE_SEPARATOR = 0x2028
    private const val PARAGRAPH_SEPARATOR = 0x2029
}

/**
 * A RIS file to share: the port of `RISDocument.swift` (ADR 0016).
 *
 * @property name the name of the file without its extension, which is cleaned up
 */
data class RisDocument(
    val name: String,
    val records: List<BibliographicRecord>,
) {

    val fileName: String get() = fileName(name)

    /**
     * Writes the document into a folder of its own below [parent], such that the file keeps its name
     * and different shares don't overwrite each other.
     *
     * @return the file
     */
    fun writeTo(parent: File): File {
        val directory = File(File(parent, "RIS"), UUID.randomUUID().toString())
        check(directory.mkdirs() || directory.isDirectory) { "Can't create $directory" }

        val file = File(directory, fileName)
        file.writeBytes(RisWriter.bytes(records))

        return file
    }

    companion object {

        /** The MIME type of RIS files */
        const val MIME_TYPE = "application/x-research-info-systems"

        private const val MAX_NAME_LENGTH = 80
        private const val FORBIDDEN = "/\\:?%*|\"<>"

        private fun isForbidden(character: Char): Boolean =
            character in FORBIDDEN || Character.getType(character) == Character.CONTROL.toInt() ||
                character in "\u000B\u000C\u0085  "

        /** "Paul Foot : a life in politics" becomes "Paul Foot - a life in politics.ris" */
        fun fileName(name: String): String {
            val parts = mutableListOf<String>()
            val current = StringBuilder()
            for (character in name) {
                if (isForbidden(character)) {
                    parts += current.toString()
                    current.clear()
                } else {
                    current.append(character)
                }
            }
            parts += current.toString()

            val cleaned = parts
                .map { it.trim { character -> character == '\t' || Character.isSpaceChar(character) } }
                .filter { it.isNotEmpty() }
                .joinToString(" - ")
                .trim { it == '.' || it == ' ' }

            val base = if (cleaned.isEmpty()) {
                "Bibliography"
            } else {
                // 80 characters, not UTF-16 units, so a character is never cut in two
                val cut = if (cleaned.codePointCount(0, cleaned.length) > MAX_NAME_LENGTH) {
                    cleaned.substring(0, cleaned.offsetByCodePoints(0, MAX_NAME_LENGTH))
                } else {
                    cleaned
                }
                cut.trim { it == '\t' || Character.isSpaceChar(it) }
            }

            return "$base.ris"
        }
    }
}
