# Plan: Citavi export for bookmarks and search results

Status: plan only, nothing implemented. Nothing here was built or run: there is no Xcode on the planning machine, and `LibraryCore` imports `UIKit` and `CoreTransferable`, so it doesn't build on Linux.

## Goal

Next to **Text**, **Markdown** and **Zotero** the export menu gets a **Citavi** entry. Students who manage their sources in Citavi (common at German-speaking universities) get the same records the Zotero export gives, as a file they can import into Citavi. Export stays on the device, via the share sheet, with no network access.

## How the Zotero export works today

Data flow: a bookmark or search result becomes a `BibliographicRecord`, a writer turns records into bytes, a `Transferable` document puts the bytes in a file, and a `ShareLink` shares that file.

- `Packages/LibraryCore/Sources/LibraryCore/ZoteroRDF/BibliographicRecord.swift`: format-neutral value type. Title, creators (author, editor, translator, contributor, each with last and first name), publisher, place, date (year), ISBN, DOI, language, pages, edition, series and number, tags, call number, URL, abstract, library catalog and an `extra` text of "Label: value" lines.
- `.../ZoteroRDF/BibliographicRecordMapper.swift`: maps the labelled fields that the catalog scrapers deliver to a `BibliographicRecord`. Parsing of names, publication and series is done here once, and the writers don't know about it.
- `.../ZoteroRDF/ZoteroRDFWriter.swift`: `data(for:)` and `string(for:)` write Zotero RDF, a `bib:Book` per record, with XML escaping.
- `.../ZoteroRDF/ZoteroRDFDocument.swift`: `Transferable` with a `FileRepresentation` of content type `UTType.rdfXML`. It writes to `tmp/ZoteroRDF/<UUID>/<name>.rdf` so that the file keeps its name, and has the file name cleaning (`fileName(for:)`).
- `Packages/LibraryUI/Sources/LibraryUI/BibliographyExportMenu.swift`: a `Menu` with a `ShareLink` per format, disabled without records. Accessibility identifiers `export`, `export as text`, `export as markdown`, `export for zotero`. Zotero and Markdown labels are verbatim (product names), only "Text" and the menu label are localized (`Packages/LibraryUI/Sources/LibraryUI/Resources/Localizable.xcstrings`: `export format text`, `export menu`).
- Entry points that use the menu: `Packages/Bookmarks/.../BookmarkListView.swift` (all listed bookmarks), `BookmarkDetailView.swift` (one bookmark), `Packages/Search/.../SearchResultDetailView.swift` (one search result). They only pass `[BibliographicRecord]`, so they need no change.
- `BTLB-Info.plist` declares the imported type `org.w3.rdf-xml` (extension `rdf`, MIME `application/rdf+xml`), so shared files get the extension.
- Tests: `Packages/LibraryCore/Tests/LibraryCoreTests/ZoteroRDFWriterTests.swift` (XCTest; whole-record, empty, title only, escaping, unique identifiers, creator grouping, UTF-8), plus `BibliographicRecordMapperTests` and `BibliographyFormatterTests`. No UI test for the menu.
- Docs: `Changelog.md` (en, de, es, fr, tr, uk) and `Documentation/Release/release-2.31.0.md` describe the feature.

## Which format Citavi can import

Citavi's import assistant reads files in RIS, BibTeX, EndNote (tagged / ENW), and a few database formats (e.g. PubMed, ISI), and it can open its own project files. It has no import of Zotero RDF. Candidates:

| Format | For | Against |
|---|---|---|
| **RIS** (`.ris`) | The format Citavi's own documentation points to for most catalogs and reference managers. Line based, simple to write correctly, UTF-8 works, a clear mapping to our fields (`TY`, `AU`, `ED`, `TI`, `PY`, `PB`, `CY`, `SN`, `KW`, `AB`, `CN`, `UR`, `ER`). Also imports into Zotero, EndNote, Mendeley and others, so the same writer helps beyond Citavi. | Few fields for series number, edition, language and translators, so some go to a note or `N1`. Encoding is guessed by some importers (see risks). |
| BibTeX (`.bib`) | Many fields, well known. | Citavi's BibTeX import is documented as less reliable for non-ASCII text and for author lists, and needs LaTeX escaping of umlauts. |
| Citavi project / Citavi's own exchange format | Lossless. | Proprietary and undocumented, can change between Citavi versions. Not worth the risk. |
| Reuse Zotero RDF | Nothing new to write. | Citavi can't import it. |

**Choice: RIS.** It is the most reliable route into Citavi, can be implemented as a small pure writer on the existing `BibliographicRecord`, and is testable on text. The menu entry is labelled "Citavi" because that's what the person looks for, and the file is a plain `.ris`.

## Proposed code changes

All new code follows the Zotero one, next to it in `LibraryCore`.

1. `Packages/LibraryCore/Sources/LibraryCore/RIS/RISWriter.swift` (new): `struct RISWriter` with `data(for:)` and `string(for:)`, same shape as `ZoteroRDFWriter`.
   - One `TY  - BOOK` entry per record, closed by `ER  - `, entries separated by a blank line. Lines are `XX  - value` (two spaces, hyphen, space), CRLF or LF line endings per the RIS spec (decide in Step 1, see open questions).
   - Mapping: `TI` title, `AU` authors as `Last, First`, `A2` editors (`ED` is also read by many importers; check what Citavi takes), `A4`/`AU` for translators and contributors (they have no own tag in the standard, so keep them as `AU` or in `N1`), `PY` year, `PB` publisher, `CY` place, `SN` ISBN, `DO` DOI, `LA` language, `SP`/`EP` or `N1` for number of pages (pages total is not a page range, so `N1`), `ET` edition, `T2` series with number in `VL`/`N1`, `KW` per tag, `AB` abstract, `CN` call number, `UR` URL, `DB` library catalog, `N1` for the `extra` lines.
   - Multi-line values (abstract, notes) are written on one line each or continued with line breaks replaced by a space, since RIS values don't span lines.
   - Values are stripped of line breaks, and a value that begins like a tag (`XX  - `) can't occur after that.
2. `Packages/LibraryCore/Sources/LibraryCore/RIS/RISDocument.swift` (new): `Transferable` like `ZoteroRDFDocument`, `FileRepresentation` of a new `UTType.risReference` exported to `tmp/RIS/<UUID>/<name>.ris`.
   - Don't copy the file name cleaning: move `ZoteroRDFDocument.fileName(for:)` to a shared internal helper (e.g. `ExportFileName.make(from:extension:fallback:)`) and have both documents call it. Fallback base name "Citavi".
   - Alternatively one generic `BibliographyFileDocument` with writer, extension and type as parameters, replacing `ZoteroRDFDocument`. Smaller diff and less churn is to keep Zotero as is and only extract the file name helper. Preferred.
3. UTType for RIS: `UTType(importedAs: "com.clarivate.ris", conformingTo: .plainText)`? The system has no public RIS type; use `UTType(importedAs: "com.researchsoft.ris", conformingTo: .text)` or similar, with extension `ris` and MIME `application/x-research-info-systems`. Add the matching `UTImportedTypeDeclarations` entry to `BTLB-Info.plist`, as for `org.w3.rdf-xml`. The identifier is to be settled in Step 1 (see risks). Like RDF it is **imported**, with no `CFBundleDocumentTypes`, so BTLB doesn't claim to open `.ris` files.
4. `Packages/LibraryUI/Sources/LibraryUI/BibliographyExportMenu.swift`: add a fifth `ShareLink` after Zotero with `RISDocument`, label `Text(verbatim: "Citavi")`, icon e.g. `book.closed`, identifier `export for citavi`. Keep the order text, Markdown, Zotero, Citavi.
5. No change to the entry points in `Bookmarks` and `Search`, or to `BibliographicRecordMapper`. If a field turns out to be missing for Citavi (e.g. a separate subtitle), add it to `BibliographicRecord` once and write it in both writers.
6. Directory name: `LibraryCore/ZoteroRDF/` also holds the format-neutral record and mapper. Renaming it to `Bibliography/` would be tidier but is a pure move and noisy in the diff, so do it in a separate commit or not at all.

## UI changes

Only the extra menu item. The share icon, the places where it appears and its disabled state are unchanged. The share sheet shows the file as `<name>.ris`, e.g. `Bookmarks.ris`.

## Localization

"Citavi" and "RIS" are product and format names, shown verbatim like "Zotero" and "Markdown", so the in-app strings need no new keys in `Packages/LibraryUI/Sources/LibraryUI/Resources/Localizable.xcstrings`. If a hint text is wanted ("for Citavi, RIS file"), add it with all six languages (en, de, es, fr, tr, uk) like the existing keys. The What's New text (below) needs all six.

## Tests

In `Packages/LibraryCore/Tests/LibraryCoreTests/` (XCTest, same style as `ZoteroRDFWriterTests`):

- `RISWriterTests`: a whole record (all fields, expected text compared line by line), no records (empty output), title only, several records separated and each closed by `ER`, creators in `Last, First` form and for names without a first name, values with line breaks, umlauts and quotes survive as UTF-8, `data(for:)` is UTF-8, no value can fake a tag.
- `RISDocumentTests`: file name cleaning (shared helper tests move or are duplicated for `.ris`), the written file has the right name and content, as the Zotero document has.
- Mapper tests stay as they are.
- Manual: in Xcode run the LibraryCore tests; on a device export from the bookmark list, bookmark detail and a search result, AirDrop to a Mac and import in Citavi (File > Import > Reference file or via the import assistant, filter RIS). Check umlauts, authors, ISBN, year, keywords, call number and notes. Also import the same file in Zotero as a cross check.
- Optional: a UI test for the menu entry identifiers (there is none for the existing ones).

## Docs and changelog

- `Changelog.md`: extend the existing wording in all six languages from "text, Markdown or Zotero" to "text, Markdown, Zotero or Citavi", and one sentence that the Citavi file is imported via Citavi's import ("Datei > Import" / reference file import) on the Mac. Release is the next one after 2.31.0, so a new release note in `Documentation/Release/` is written like `release-2.31.0.md` (feature table, files, UI paths, plist change, review notes, test checklist).
- If 2.31.0 hasn't shipped, the alternative is to amend its notes. Decide with the release plan.
- App Review: the new imported UTType declaration is the only plist change. Naming Citavi in What's New is compatibility wording, like Zotero.
- `README.md` and the `AppStoreDescription` mention no export, so nothing to change.

## Steps

1. Spike: write RIS for 3 sample records by hand, import in Citavi on a Mac, note what is dropped or garbled (encoding, `A2`/`ED`, series, notes). Fix the tag mapping and line ending from that.
2. `RISWriter` and `RISWriterTests`.
3. Shared file name helper, `RISDocument`, UTType and plist entry.
4. Menu entry.
5. Changelog and release notes.
6. Manual test on device and Mac.

## Open questions and risks

1. **Citavi's exact import behaviour** was not verified here (no Citavi, no Mac). The format list above is from Citavi's public documentation as known to the author and should be checked against the current Citavi version (Citavi 6 / Citavi 2x for Windows and Citavi Web) in Step 1.
2. **Encoding.** Citavi's RIS import may ask for or guess the encoding. UTF-8 with a BOM might help, but a BOM breaks some other importers. Decide in the spike.
3. **Roles.** RIS has no standard tag for translators and little for contributors. They may land under authors in Citavi, which would be wrong. Option: write only authors and editors as such and put the rest into a note.
4. **Reference type.** Everything is a `BOOK`, as in the Zotero export. Library catalogs also return articles, theses, media etc., and `BibliographicRecord` has no type. Out of scope here, but a type field would improve both exports.
5. **UTType identifier** for `.ris`: there is no public Apple type. A made-up imported identifier works for the extension but may clash if the person has Citavi, EndNote or Zotero installed on a device that claims it. Check what the share sheet and Files do with it.
6. **Citavi on iPhone/iPad.** Citavi runs on Windows (and Web, with a macOS option via Parallels or Citavi Web), not natively on iOS, so the file is shared to a computer. Same as Zotero. Citavi Web import of RIS should be tested too.
7. **Naming.** Is "Citavi" the right label or "RIS (Citavi, EndNote ...)"? A user who doesn't use Citavi might want RIS for another manager. Proposal: label "Citavi" with a subtitle or accessibility hint "RIS file", and decide with the person.
8. Same known limits as Zotero: temporary files in `tmp` are never deleted, and records are mapped on each redraw of the list view.
