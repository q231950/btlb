//
//  RISDocument.swift
//  LibraryCore
//

import CoreTransferable
import Foundation
import UniformTypeIdentifiers

public extension UTType {

    /// RIS, declared as an imported type in the app's Info.plist so that shared files end in
    /// ".ris". There is no public type for it.
    static let risReference = UTType(importedAs: "com.researchsoft.ris", conformingTo: .text)
}

/// A file of bibliographic records in the RIS format, to share with a Mac and import there into
/// Citavi, Zotero or another reference manager
public struct RISDocument: Transferable, Sendable, Equatable {

    /// The name of the file without its extension
    public let name: String
    public let records: [BibliographicRecord]

    public init(name: String, records: [BibliographicRecord]) {
        self.name = name
        self.records = records
    }

    public var fileName: String {
        Self.fileName(for: name)
    }

    public static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(exportedContentType: .risReference) { document in
            SentTransferredFile(try document.writeToTemporaryDirectory())
        }
    }

    /// Writes the document into a directory of its own, such that the file keeps its name
    func writeToTemporaryDirectory() throws -> URL {
        let directory = FileManager.default.temporaryDirectory
            .appendingPathComponent("RIS", isDirectory: true)
            .appendingPathComponent(UUID().uuidString, isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)

        let url = directory.appendingPathComponent(fileName)
        try RISWriter().data(for: records).write(to: url, options: .atomic)

        return url
    }

    /// "Paul Foot : a life in politics" → "Paul Foot - a life in politics.ris"
    static func fileName(for name: String) -> String {
        let forbidden = CharacterSet(charactersIn: "/\\:?%*|\"<>").union(.newlines).union(.controlCharacters)
        let cleaned = name
            .components(separatedBy: forbidden)
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
            .joined(separator: " - ")
            .trimmingCharacters(in: CharacterSet(charactersIn: ". "))

        let base = cleaned.isEmpty ? "Bibliography" : String(cleaned.prefix(80)).trimmingCharacters(in: .whitespaces)

        return "\(base).ris"
    }
}
