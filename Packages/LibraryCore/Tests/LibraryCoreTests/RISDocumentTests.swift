//
//  RISDocumentTests.swift
//  LibraryCoreTests
//

import Foundation
import XCTest

@testable import LibraryCore

final class RISDocumentTests: XCTestCase {

    func testFileName_replacesColonsLikeASubtitleSeparator() {
        XCTAssertEqual(RISDocument.fileName(for: "Paul Foot : a life in politics"), "Paul Foot - a life in politics.ris")
    }

    func testFileName_keepsAPlainName() {
        XCTAssertEqual(RISDocument.fileName(for: "Bookmarks"), "Bookmarks.ris")
    }

    func testFileName_removesForbiddenCharacters() {
        XCTAssertEqual(RISDocument.fileName(for: "a/b\\c?d%e*f|g\"h<i>j"), "a - b - c - d - e - f - g - h - i - j.ris")
    }

    func testFileName_replacesLineBreaksAndControlCharacters() {
        XCTAssertEqual(RISDocument.fileName(for: "Two\nlines\u{07}here"), "Two - lines - here.ris")
    }

    func testFileName_trimsDotsAndSpaces() {
        XCTAssertEqual(RISDocument.fileName(for: "  ..Hidden.. "), "Hidden.ris")
    }

    func testFileName_fallsBackWhenNothingIsLeft() {
        XCTAssertEqual(RISDocument.fileName(for: ""), "Bibliography.ris")
        XCTAssertEqual(RISDocument.fileName(for: " : / ? "), "Bibliography.ris")
        XCTAssertEqual(RISDocument.fileName(for: "..."), "Bibliography.ris")
    }

    func testFileName_hasAtMost80CharactersBeforeTheExtension() {
        let fileName = RISDocument.fileName(for: String(repeating: "a", count: 200))

        XCTAssertEqual(fileName, String(repeating: "a", count: 80) + ".ris")
    }

    func testFileName_doesNotEndInASpaceBeforeTheExtensionWhenCutAt80() {
        let fileName = RISDocument.fileName(for: String(repeating: "a", count: 79) + " b")

        XCTAssertEqual(fileName, String(repeating: "a", count: 79) + ".ris")
    }

    func testWriteToTemporaryDirectory_writesTheFileWithItsNameAndContent() throws {
        var record = BibliographicRecord()
        record.title = "Neuromancer"
        let document = RISDocument(name: "Gibson : Neuromancer", records: [record])

        let url = try document.writeToTemporaryDirectory()
        defer { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }

        XCTAssertEqual(url.lastPathComponent, "Gibson - Neuromancer.ris")
        XCTAssertEqual(try Data(contentsOf: url), RISWriter().data(for: [record]))
    }

    func testFileName_isTheCleanedName() {
        XCTAssertEqual(RISDocument(name: "A: B", records: []).fileName, "A - B.ris")
    }
}
