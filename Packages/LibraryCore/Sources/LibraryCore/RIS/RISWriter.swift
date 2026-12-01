//
//  RISWriter.swift
//  LibraryCore
//

import Foundation

/// Writes bibliographic records as RIS, which Citavi, Zotero, EndNote, Mendeley and other
/// reference managers import.
///
/// Every record is a book (`TY  - BOOK`). Only authors and editors are written as creators.
/// RIS has no standard tags for translators and contributors, importers would take them for
/// authors, so they are written into a note (`N1`) instead, like the number of pages and the
/// series number.
///
/// The file is UTF-8 without a byte order mark. Lines end in CR LF as the RIS specification says.
public struct RISWriter {

    static let lineEnding = "\r\n"

    public init() {}

    public func data(for records: [BibliographicRecord]) -> Data {
        Data(string(for: records).utf8)
    }

    /// The records one after the other, separated by a blank line. Without records the string is
    /// empty.
    public func string(for records: [BibliographicRecord]) -> String {
        records
            .map { Self.lines(for: $0).joined(separator: Self.lineEnding) + Self.lineEnding }
            .joined(separator: Self.lineEnding)
    }

    private static func lines(for record: BibliographicRecord) -> [String] {
        var lines = ["TY  - BOOK"]

        func field(_ tag: String, _ value: String?) {
            guard let value = singleLine(value), !value.isEmpty else { return }

            lines.append("\(tag)  - \(value)")
        }

        func creators(_ role: BibliographicRecord.Creator.Role) -> [String] {
            record.creators.filter { $0.role == role }.compactMap(name(of:))
        }

        field("TI", record.title)
        for author in creators(.author) {
            field("AU", author)
        }
        for editor in creators(.editor) {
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
        for tag in record.tags {
            field("KW", tag)
        }
        field("AB", record.abstract)
        field("CN", record.callNumber)
        field("UR", record.url)
        field("DB", record.libraryCatalog)

        // what RIS has no good tag for
        for translator in creators(.translator) {
            field("N1", "Translator: \(translator)")
        }
        for contributor in creators(.contributor) {
            field("N1", "Contributor: \(contributor)")
        }
        if let numberOfPages = singleLine(record.numberOfPages), !numberOfPages.isEmpty {
            field("N1", "Pages: \(numberOfPages)")
        }
        if let seriesNumber = singleLine(record.seriesNumber), !seriesNumber.isEmpty {
            field("N1", "Series number: \(seriesNumber)")
        }
        // one note per line, a value can't span lines
        for line in record.extra?.components(separatedBy: .newlines) ?? [] {
            field("N1", line)
        }

        lines.append("ER  - ")

        return lines
    }

    /// "Last, First", or the whole name for names without a given name
    private static func name(of creator: BibliographicRecord.Creator) -> String? {
        guard let lastName = singleLine(creator.lastName), !lastName.isEmpty else { return nil }
        guard let firstName = singleLine(creator.firstName), !firstName.isEmpty else { return lastName }

        return "\(lastName), \(firstName)"
    }

    /// RIS values don't span lines: line breaks and other control characters become a space
    /// (runs of them one space), and the result is trimmed. As a value follows its tag on the
    /// same line, it can't be taken for a tag of its own.
    static func singleLine(_ value: String?) -> String? {
        guard let value else { return nil }

        var result = ""
        var lastWasSpace = false
        for scalar in value.unicodeScalars {
            let isBreak = CharacterSet.newlines.contains(scalar)
                || CharacterSet.controlCharacters.contains(scalar)
                || scalar == "\t"
            if isBreak {
                if !lastWasSpace { result.unicodeScalars.append(" ") }
                lastWasSpace = true
            } else {
                result.unicodeScalars.append(scalar)
                lastWasSpace = scalar == " "
            }
        }

        return result.trimmingCharacters(in: .whitespaces)
    }
}
