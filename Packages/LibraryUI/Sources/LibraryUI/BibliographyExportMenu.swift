//
//  BibliographyExportMenu.swift
//  LibraryUI
//

import SwiftUI

import AccessibilityIdentifiers
import LibraryCore

/// A menu with the formats that bookmarks and search results can be exported in. Choosing a
/// format opens the share sheet with the records in that format.
public struct BibliographyExportMenu: View {

    private let name: String
    private let records: [BibliographicRecord]

    /// - parameter name: the title of what is exported, which names the share preview and the
    ///   RIS file
    /// - parameter records: what is exported, the menu is disabled without any
    public init(name: String, records: [BibliographicRecord]) {
        self.name = name
        self.records = records
    }

    public var body: some View {
        Menu {
            ShareLink(item: BibliographyText(records: records), preview: SharePreview(name)) {
                Label {
                    Text("export format text", bundle: .module)
                } icon: {
                    Image(systemName: "textformat")
                }
            }
            .accessibilityIdentifier(AccessibilityIdentifier.Export.text)

            // a plain String, which every receiver of text takes
            ShareLink(item: BibliographyFormatter().markdown(for: records), preview: SharePreview(name)) {
                Label {
                    Text(verbatim: "Markdown")
                } icon: {
                    Image(systemName: "number")
                }
            }
            .accessibilityIdentifier(AccessibilityIdentifier.Export.markdown)

            let document = RISDocument(name: name, records: records)

            ShareLink(item: document, preview: SharePreview(document.fileName)) {
                Label {
                    Text(verbatim: "RIS (Citavi, Zotero)")
                } icon: {
                    Image(systemName: "books.vertical")
                }
            }
            .accessibilityIdentifier(AccessibilityIdentifier.Export.ris)
            .accessibilityHint(Text("export format ris hint", bundle: .module))
        } label: {
            Image(systemName: "square.and.arrow.up")
        }
        .disabled(records.isEmpty)
        .accessibilityLabel(Text("export menu", bundle: .module))
        // lint: allow no input labels, one word: "Exportieren"
        .accessibilityIdentifier(AccessibilityIdentifier.Export.menu)
    }
}
