//
//  RISWriterTests.swift
//  LibraryCoreTests
//

import Foundation
import XCTest

import LibraryCore

final class RISWriterTests: XCTestCase {

    private let sut = RISWriter()

    private var book: BibliographicRecord {
        var record = BibliographicRecord()
        record.title = "Trauriger Tiger"
        record.creators = [
            .init(role: .author, lastName: "Sinno", firstName: "Neige"),
            .init(role: .translator, lastName: "Meßner", firstName: "Michaela"),
            .init(role: .editor, lastName: "Jaser", firstName: "Christian"),
            .init(role: .contributor, lastName: "Janosch"),
        ]
        record.place = "München"
        record.publisher = "dtv"
        record.date = "2024"
        record.isbn = "978-3-423-28422-6"
        record.language = "Deutsch"
        record.numberOfPages = "299"
        record.edition = "2. Auflage"
        record.series = "dtv Literatur"
        record.seriesNumber = "Band 2"
        record.tags = ["Autobiografie", "Missbrauch"]
        record.callNumber = "10 A 186926"
        record.url = "https://stabikat.de/Record/1869120094"
        record.abstract = "Ein Bericht."
        record.libraryCatalog = "Staatsbibliothek zu Berlin"
        record.extra = "Werktitel: Triste tigre\nPPN: 1869120094"

        return record
    }

    /// RIS lines end in CR LF
    private func ris(_ lines: [String]) -> String {
        lines.map { $0 + "\r\n" }.joined()
    }

    func testString_writesAllFields() {
        let expected = ris([
            "TY  - BOOK",
            "TI  - Trauriger Tiger",
            "AU  - Sinno, Neige",
            "A2  - Jaser, Christian",
            "PY  - 2024",
            "PB  - dtv",
            "CY  - München",
            "SN  - 978-3-423-28422-6",
            "LA  - Deutsch",
            "ET  - 2. Auflage",
            "T2  - dtv Literatur",
            "KW  - Autobiografie",
            "KW  - Missbrauch",
            "AB  - Ein Bericht.",
            "CN  - 10 A 186926",
            "UR  - https://stabikat.de/Record/1869120094",
            "DB  - Staatsbibliothek zu Berlin",
            "N1  - Translator: Meßner, Michaela",
            "N1  - Contributor: Janosch",
            "N1  - Pages: 299",
            "N1  - Series number: Band 2",
            "N1  - Werktitel: Triste tigre",
            "N1  - PPN: 1869120094",
            "ER  - ",
        ])

        XCTAssertEqual(sut.string(for: [book]), expected)
    }

    func testString_writesDOI() {
        var record = BibliographicRecord()
        record.title = "A paper"
        record.doi = "10.1000/182"

        XCTAssertTrue(sut.string(for: [record]).contains("DO  - 10.1000/182\r\n"))
    }

    func testString_whenNoRecords() {
        XCTAssertEqual(sut.string(for: []), "")
        XCTAssertTrue(sut.data(for: []).isEmpty)
    }

    func testString_whenRecordHasATitleOnly() {
        var record = BibliographicRecord()
        record.title = "Neuromancer"

        XCTAssertEqual(sut.string(for: [record]), ris(["TY  - BOOK", "TI  - Neuromancer", "ER  - "]))
    }

    func testString_separatesRecordsByABlankLineAndClosesEachOne() {
        var first = BibliographicRecord()
        first.title = "First"
        var second = BibliographicRecord()
        second.title = "Second"

        let string = sut.string(for: [first, second])

        XCTAssertEqual(string, ris([
            "TY  - BOOK", "TI  - First", "ER  - ",
            "",
            "TY  - BOOK", "TI  - Second", "ER  - ",
        ]))
        XCTAssertEqual(string.components(separatedBy: "ER  - \r\n").count, 3)
    }

    func testString_writesCreatorsAsLastNameCommaFirstName() {
        var record = BibliographicRecord()
        record.creators = [
            .init(role: .author, lastName: "Foot", firstName: "Paul"),
            .init(role: .author, lastName: "Janosch"),
            .init(role: .editor, lastName: "Roscher", firstName: "Mieke"),
            .init(role: .translator, lastName: "Meßner", firstName: "Michaela"),
        ]

        let lines = sut.string(for: [record]).components(separatedBy: "\r\n")

        XCTAssertEqual(lines.filter { $0.hasPrefix("AU  - ") }, ["AU  - Foot, Paul", "AU  - Janosch"])
        XCTAssertEqual(lines.filter { $0.hasPrefix("A2  - ") }, ["A2  - Roscher, Mieke"])
        // translators are not written as creators
        XCTAssertEqual(lines.filter { $0.hasPrefix("N1  - ") }, ["N1  - Translator: Meßner, Michaela"])
    }

    func testString_replacesLineBreaksInValues() {
        var record = BibliographicRecord()
        record.title = "Two\nlines"
        record.abstract = "First.\r\n\r\nSecond.\u{2028}Third.\tFourth"

        let string = sut.string(for: [record])

        XCTAssertTrue(string.contains("TI  - Two lines\r\n"))
        XCTAssertTrue(string.contains("AB  - First. Second. Third. Fourth\r\n"))
        // every line is a tag line, or the blank line between records
        for line in string.components(separatedBy: "\r\n").dropLast() {
            XCTAssertTrue(line.range(of: #"^[A-Z][A-Z0-9]  - "#, options: .regularExpression) != nil, line)
        }
    }

    func testString_valueCanNotFakeATag() {
        var record = BibliographicRecord()
        record.title = "Title\nER  - \nTY  - BOOK"

        let string = sut.string(for: [record])

        XCTAssertEqual(string, ris(["TY  - BOOK", "TI  - Title ER  - TY  - BOOK", "ER  - "]))
        XCTAssertEqual(string.components(separatedBy: "\r\n").filter { $0.hasPrefix("ER  - ") }.count, 1)
    }

    func testString_skipsEmptyValues() {
        var record = BibliographicRecord()
        record.title = "Title"
        record.publisher = " \n "
        record.tags = [""]
        record.creators = [.init(role: .author, lastName: " ")]

        XCTAssertEqual(sut.string(for: [record]), ris(["TY  - BOOK", "TI  - Title", "ER  - "]))
    }

    func testData_isUTF8WithoutByteOrderMark() {
        var record = BibliographicRecord()
        record.title = "Größe \"Ärger\" – 日本"

        let data = sut.data(for: [record])

        XCTAssertEqual(String(data: data, encoding: .utf8), sut.string(for: [record]))
        XCTAssertNotEqual(Array(data.prefix(3)), [0xEF, 0xBB, 0xBF])
        XCTAssertTrue(sut.string(for: [record]).contains("TI  - Größe \"Ärger\" – 日本"))
    }
}
