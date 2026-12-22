package dev.neoneon.btlb.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The cases of iOS's `RISDocumentTests`, ported with the same inputs and the same expected file
 * names, so both apps name the files the same (ADR 0016).
 */
class RisDocumentTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun fileNameReplacesColonsLikeASubtitleSeparator() {
        assertEquals("Paul Foot - a life in politics.ris", RisDocument.fileName("Paul Foot : a life in politics"))
    }

    @Test
    fun fileNameKeepsAPlainName() {
        assertEquals("Bookmarks.ris", RisDocument.fileName("Bookmarks"))
    }

    @Test
    fun fileNameRemovesForbiddenCharacters() {
        assertEquals(
            "a - b - c - d - e - f - g - h - i - j.ris",
            RisDocument.fileName("a/b\\c?d%e*f|g\"h<i>j"),
        )
    }

    @Test
    fun fileNameReplacesLineBreaksAndControlCharacters() {
        assertEquals("Two - lines - here.ris", RisDocument.fileName("Two\nlines\u0007here"))
    }

    @Test
    fun fileNameTrimsDotsAndSpaces() {
        assertEquals("Hidden.ris", RisDocument.fileName("  ..Hidden.. "))
    }

    @Test
    fun fileNameFallsBackWhenNothingIsLeft() {
        assertEquals("Bibliography.ris", RisDocument.fileName(""))
        assertEquals("Bibliography.ris", RisDocument.fileName(" : / ? "))
        assertEquals("Bibliography.ris", RisDocument.fileName("..."))
    }

    @Test
    fun fileNameHasAtMost80CharactersBeforeTheExtension() {
        assertEquals("a".repeat(80) + ".ris", RisDocument.fileName("a".repeat(200)))
    }

    @Test
    fun fileNameDoesNotEndInASpaceBeforeTheExtensionWhenCutAt80() {
        assertEquals("a".repeat(79) + ".ris", RisDocument.fileName("a".repeat(79) + " b"))
    }

    @Test
    fun fileNameKeepsEveryCharacterOfALongNameWhole() {
        // 79 letters and an emoji of two UTF-16 units: the 80th character is the emoji
        val emoji = "📚"

        assertEquals("a".repeat(79) + emoji + ".ris", RisDocument.fileName("a".repeat(79) + emoji + "b"))
    }

    @Test
    fun theFileNameIsTheCleanedName() {
        assertEquals("A - B.ris", RisDocument("A: B", emptyList()).fileName)
    }

    @Test
    fun writeToWritesTheFileWithItsNameAndContent() {
        val record = BibliographicRecord(title = "Neuromancer")
        val document = RisDocument(name = "Gibson : Neuromancer", records = listOf(record))

        val file = document.writeTo(folder.root)

        assertEquals("Gibson - Neuromancer.ris", file.name)
        assertArrayEquals(RisWriter.bytes(listOf(record)), file.readBytes())
    }

    @Test
    fun everyShareGetsAFolderOfItsOwn() {
        val document = RisDocument(name = "Bookmarks", records = emptyList())

        val first = document.writeTo(folder.root)
        val second = document.writeTo(folder.root)

        assertEquals(first.name, second.name)
        assertNotEquals(first.parentFile, second.parentFile)
    }
}
