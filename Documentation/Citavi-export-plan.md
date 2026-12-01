# Plan: replace the Zotero export with RIS (for Citavi, Zotero and others)

Status: **implemented, not built or verified on a Mac.** Steps 2 to 6 are done, the spike (step 1) and the manual test (step 7) are not. `RISWriter` and `RISWriterTests`, and the file name cleaning of `RISDocument` with its tests, were compiled and run on Linux with Swift 6.2 and XCTest, in a scratch package outside the repository that held `RISWriter`, `BibliographicRecord` and a copy of `RISDocument` without its `Transferable` and `UTType` parts (20 tests, 0 failures). Not built or run: the `Transferable`/`UTType` part of `RISDocument`, `BibliographyExportMenu`, the plist change, the localization and the whole app. There is no Xcode on this machine, and `LibraryCore` imports `UIKit` and `CoreTransferable`, so it doesn't build on Linux.

Decisions taken while implementing (the open questions below were not answered by the person, so the plan's defaults were used):
- RIS **replaces** Zotero RDF (open question 1). The menu is Text, Markdown, RIS.
- Label **"RIS (Citavi, Zotero)"** (open question 2, decided: the menu itself says what the file imports into), verbatim and not localized, with the accessibility hint "Imports into Citavi and Zotero" kept (localized key `export format ris hint`, six languages).
- Encoding: UTF-8 **without** a byte order mark (a BOM breaks some importers). Line endings: **CRLF**, as the RIS specification says; Citavi and Zotero both read LF as well, so this is the conservative choice, to be confirmed in the spike.
- Mapping: `TI`, `AU` (authors), `A2` (editors), `PY`, `PB`, `CY`, `SN` (ISBN), `DO`, `LA`, `ET`, `T2` (series), `KW` per tag, `AB`, `CN`, `UR`, `DB`. Translators, contributors, number of pages and series number go to `N1` notes ("Translator: Last, First", "Pages: 299", "Series number: Band 2"), plus one `N1` per line of `extra`. `A2` versus `ED` for editors is unverified.
- UTType `com.researchsoft.ris` conforming to `public.text`, imported in `BTLB-Info.plist`, extension `ris`, MIME `application/x-research-info-systems`. Fallback file name base "Bibliography".
- `LibraryCore/ZoteroRDF/` was renamed to `LibraryCore/Bibliography/` in a pure-move commit (no `Package.swift` or other path referred to it). `RIS/` stays a sibling directory.
- The Changelog and the 2.31.0 release notes were amended in place (Zotero RDF never appears), on the assumption that 2.31.0 has not shipped; only the tag `v2.31.0rc1` is known.


The file name still says "Citavi" because that's where the plan started (it first proposed a Citavi entry next to Zotero). The decision since then is to **replace** the Zotero RDF export by a RIS export, not to add to it.

## Goal

The export menu becomes **Text**, **Markdown** and **RIS**, where **RIS** replaces **Zotero**. Students who manage their sources in Citavi (common at German-speaking universities) get a file they can import into Citavi, and Zotero users keep working, because Zotero imports RIS too (as do EndNote and Mendeley). One bibliographic file format instead of two, and one writer to maintain. Export stays on the device, via the share sheet, with no network access.

## How the Zotero export works today

All paths below were checked against `main` (the Zotero export files exist there; the `citavi-export-plan` branch itself predates them).

Data flow: a bookmark or search result becomes a `BibliographicRecord`, a writer turns records into bytes, a `Transferable` document puts the bytes in a file, and a `ShareLink` shares that file.

- `Packages/LibraryCore/Sources/LibraryCore/ZoteroRDF/BibliographicRecord.swift`: format-neutral value type. Title, creators (author, editor, translator, contributor, each with last and first name), publisher, place, date (year), ISBN, DOI, language, pages, edition, series and number, tags, call number, URL, abstract, library catalog and an `extra` text of "Label: value" lines.
- `.../ZoteroRDF/BibliographicRecordMapper.swift`: maps the labelled fields that the catalog scrapers deliver to a `BibliographicRecord`. Parsing of names, publication and series is done here once, and the writers don't know about it.
- `.../ZoteroRDF/ZoteroRDFWriter.swift`: `data(for:)` and `string(for:)` write Zotero RDF, a `bib:Book` per record, with XML escaping.
- `.../ZoteroRDF/ZoteroRDFDocument.swift`: `Transferable` with a `FileRepresentation` of content type `UTType.rdfXML`. It writes to `tmp/ZoteroRDF/<UUID>/<name>.rdf` so that the file keeps its name, and has the file name cleaning (`fileName(for:)`, fallback base name "Zotero", at most 80 characters).
- `Packages/LibraryUI/Sources/LibraryUI/BibliographyExportMenu.swift`: a `Menu` with a `ShareLink` per format, disabled without records. Accessibility identifiers `export`, `export as text`, `export as markdown`, `export for zotero`. Zotero and Markdown labels are verbatim (product names), only "Text" and the menu label are localized (`Packages/LibraryUI/Sources/LibraryUI/Resources/Localizable.xcstrings`: `export format text`, `export menu`). The doc comment of `name` also mentions "the Zotero file".
- Entry points that use the menu: `Packages/Bookmarks/.../BookmarkListView.swift` (all listed bookmarks), `BookmarkDetailView.swift` (one bookmark), `Packages/Search/.../SearchResultDetailView.swift` (one search result). They only pass `[BibliographicRecord]`, so they need no change. `Packages/Bookmarks/Sources/Bookmarks/Bookmark+BibliographicRecord.swift` builds the record for a bookmark and stays.
- `BTLB-Info.plist` declares the imported type `org.w3.rdf-xml` (extension `rdf`, MIME `application/rdf+xml`), so shared files get the extension. It is the only entry in `UTImportedTypeDeclarations`.
- Tests: `Packages/LibraryCore/Tests/LibraryCoreTests/ZoteroRDFWriterTests.swift` (XCTest; whole-record, empty, title only, escaping, unique identifiers, creator grouping, UTF-8), plus `BibliographicRecordMapperTests` and `BibliographyFormatterTests`. There is **no** test for `ZoteroRDFDocument.fileName(for:)` today, and no UI test for the menu.
- Docs: `Changelog.md` (en, de, es, fr, tr, uk) and `Documentation/Release/release-2.31.0.md` describe the feature.

## Which format Citavi (and Zotero) can import

Citavi's import assistant reads files in RIS, BibTeX, EndNote (tagged / ENW), and a few database formats (e.g. PubMed, ISI), and it can open its own project files. It has no import of Zotero RDF. Candidates:

| Format | For | Against |
|---|---|---|
| **RIS** (`.ris`) | The format Citavi's own documentation points to for most catalogs and reference managers. Line based, simple to write correctly, UTF-8 works, a clear mapping to our fields (`TY`, `AU`, `ED`, `TI`, `PY`, `PB`, `CY`, `SN`, `KW`, `AB`, `CN`, `UR`, `ER`). Imports into Citavi, Zotero, EndNote, Mendeley and others, so one writer serves all of them. | Few fields for series number, edition, language and translators, so some go to a note or `N1`. Encoding is guessed by some importers (see risks). Poorer than Zotero RDF (see risks). |
| BibTeX (`.bib`) | Many fields, well known. | Citavi's BibTeX import is documented as less reliable for non-ASCII text and for author lists, and needs LaTeX escaping of umlauts. |
| Citavi project / Citavi's own exchange format | Lossless. | Proprietary and undocumented, can change between Citavi versions. Not worth the risk. |
| Keep Zotero RDF | Richest for Zotero, nothing new to write. | Citavi can't import it, and it would be a second writer and document to maintain. This is the alternative to "replace", see open question 1. |

**Choice: RIS, replacing Zotero RDF.** It is the most reliable route into Citavi, imports into Zotero as well, can be implemented as a small pure writer on the existing `BibliographicRecord`, and is testable on text. The menu entry is labelled "RIS (Citavi, Zotero)" (decided, see open question 2) and the file is a plain `.ris`.

## Proposed code changes

RIS is added in `LibraryCore` and the Zotero RDF code is removed. The format-neutral parts stay.

1. `Packages/LibraryCore/Sources/LibraryCore/RIS/RISWriter.swift` (new): `struct RISWriter` with `data(for:)` and `string(for:)`, same shape as `ZoteroRDFWriter`.
   - One `TY  - BOOK` entry per record, closed by `ER  - `, entries separated by a blank line. Lines are `XX  - value` (two spaces, hyphen, space), CRLF or LF line endings per the RIS spec (decide in Step 1, see risks).
   - Mapping: `TI` title, `AU` authors as `Last, First`, `A2` editors (`ED` is also read by many importers; check what Citavi and Zotero take), `A4`/`AU` for translators and contributors (they have no own tag in the standard, so keep them as `AU` or in `N1`), `PY` year, `PB` publisher, `CY` place, `SN` ISBN, `DO` DOI, `LA` language, `N1` for number of pages (pages total is not a page range, so not `SP`/`EP`), `ET` edition, `T2` series with number in `VL`/`N1`, `KW` per tag, `AB` abstract, `CN` call number, `UR` URL, `DB` library catalog, `N1` for the `extra` lines.
   - RIS values don't span lines, so line breaks in values (abstract, notes) are replaced by a space. After that a value can't begin a new tag line (`XX  - `).
2. `Packages/LibraryCore/Sources/LibraryCore/RIS/RISDocument.swift` (new): `Transferable` like `ZoteroRDFDocument`, `FileRepresentation` of a new `UTType.risReference` written to `tmp/RIS/<UUID>/<name>.ris`.
   - The file name cleaning (`fileName(for:)`) is **kept in `RISDocument`** by moving it over from `ZoteroRDFDocument`, with extension `.ris` and fallback base name "Bibliography" (was "Zotero"; pick a neutral name). With only one document there is nothing to share, so no `ExportFileName` helper and no generic `BibliographyFileDocument`.
3. UTType for RIS: there is no public Apple type. Use `UTType(importedAs: "com.researchsoft.ris", conformingTo: .text)` or similar, with extension `ris` and MIME `application/x-research-info-systems`. The identifier is to be settled in Step 1 (see risks). Like RDF it is **imported**, with no `CFBundleDocumentTypes`, so BTLB doesn't claim to open `.ris` files.
4. `BTLB-Info.plist`: **replace** the `org.w3.rdf-xml` entry in `UTImportedTypeDeclarations` by the RIS one (the RDF one is only used by the Zotero export). The array stays with one entry.
5. `Packages/LibraryUI/Sources/LibraryUI/BibliographyExportMenu.swift`: replace the Zotero `ShareLink` by one with `RISDocument`, label `Text(verbatim: "RIS (Citavi, Zotero)")`, icon `books.vertical` (the Zotero one can stay), identifier `export as ris` (replaces `export for zotero`, in line with `export as text` and `export as markdown`). Order: text, Markdown, RIS. Add an accessibility hint saying that the file imports into Citavi and Zotero (a localized key, see Localization), and adjust the doc comment ("the Zotero file" becomes "the RIS file"). Nothing else in the repository refers to `export for zotero` (no UI test uses it).
6. Remove: `ZoteroRDF/ZoteroRDFWriter.swift`, `ZoteroRDF/ZoteroRDFDocument.swift` (its `UTType.rdfXML` goes with it) and `Packages/LibraryCore/Tests/LibraryCoreTests/ZoteroRDFWriterTests.swift`.
7. Stay unchanged and shared: `BibliographicRecord`, `BibliographicRecordMapper` (and their tests), `Bookmark+BibliographicRecord.swift`, the entry points in `Bookmarks` and `Search`. If a field turns out to be missing (e.g. a separate subtitle, or a reference type), add it to `BibliographicRecord` once and write it in `RISWriter`.
8. Directory name: with the Zotero writer gone, `LibraryCore/ZoteroRDF/` would hold only `BibliographicRecord` and `BibliographicRecordMapper`, and the name is no longer accurate. Recommended: rename it to `LibraryCore/Bibliography/` in a **separate pure-move commit** (`git mv`, no content changes), done before or after the RIS change but not mixed with it, so that the diff of the RIS change stays readable and the move is easy to check. The new `RIS/` directory could then go under `Bibliography/` as well, or stay a sibling like `Export/`; decide when doing the move. As a Swift package target the move needs no `Package.swift` change (sources are found by directory), but this was not built here.

## UI changes

Only the menu entry changes: "Zotero" becomes "RIS (Citavi, Zotero)". The share icon, the places where it appears and its disabled state are unchanged. The share sheet shows the file as `<name>.ris`, e.g. `Bookmarks.ris`.

## Localization

"RIS (Citavi, Zotero)" is a format name with product names, shown verbatim like "Markdown", so the label needs no new key in `Packages/LibraryUI/Sources/LibraryUI/Resources/Localizable.xcstrings`. The accessibility hint ("imports into Citavi and Zotero", or similar) is new text and needs a key with all six languages (en, de, es, fr, tr, uk), like the existing keys. The What's New text (below) needs all six too.

## Tests

In `Packages/LibraryCore/Tests/LibraryCoreTests/` (XCTest, same style as the Zotero tests):

- Remove `ZoteroRDFWriterTests`. Its cases are the template for the new ones.
- `RISWriterTests` (new): a whole record (all fields, expected text compared line by line), no records (empty output), title only, several records separated and each closed by `ER`, creators in `Last, First` form and for names without a first name, values with line breaks, umlauts and quotes survive as UTF-8, `data(for:)` is UTF-8, no value can fake a tag.
- `RISDocumentTests` (new): file name cleaning (`Paul Foot : a life in politics` becomes `Paul Foot - a life in politics.ris`, forbidden characters, empty name falls back, 80 characters at most) and that the written file has the right name and content. There are no file name tests to move, since `fileName(for:)` has none today, so these are new.
- `BibliographicRecordMapperTests` and `BibliographyFormatterTests` stay as they are.
- Manual: in Xcode run the LibraryCore tests; on a device export from the bookmark list, bookmark detail and a search result, AirDrop to a Mac and import in Citavi (File > Import > Reference file or via the import assistant, filter RIS). Check umlauts, authors, ISBN, year, keywords, call number and notes. Import the same file in Zotero (File > Import) to check that nothing regresses for it compared with the RDF file.
- Optional: a UI test for the menu entry identifiers (there is none for the existing ones).

## Docs and changelog

- `Changelog.md`: in all six languages change "text, Markdown or Zotero" to "text, Markdown or RIS" (en: "choose text, Markdown or RIS"; de "Text, Markdown oder RIS"; es "texto, Markdown o RIS"; fr "texte, Markdown ou RIS"; tr "metin, Markdown veya RIS"; uk "текст, Markdown або RIS"). The second paragraph ("The Zotero file imports straight into Zotero ...", "Die Zotero-Datei importierst du direkt in Zotero ...", and the es, fr, tr, uk versions) is reworded to say that the RIS file imports into Citavi, Zotero and other reference managers on the Mac, and that Zotero users now import the `.ris` file (Zotero: File > Import). The English bullet at the top of the file needs the same change.
- `Documentation/Release/release-2.31.0.md` mentions the feature in several places: the feature table ("as text, Markdown or Zotero RDF"), "What #40 adds" (`LibraryCore/ZoteroRDF/`, `ZoteroRDFWriter`, `ZoteroRDFDocument`, the three `ShareLink`s Text, Markdown, Zotero, `ZoteroRDFWriterTests`), the What's New texts in six languages, and presumably the plist change and test checklist further down.
- **Whether 2.31.0 has shipped is unknown.** `main` has a tag `v2.31.0rc1` (at `9abc9d1`, 2026-11-29), which says a release candidate was cut, but not that it was submitted or released, and nothing in the repository says so. If it has shipped, Zotero RDF export is already in users' hands and this is a change of behaviour in the next release (a new release note in `Documentation/Release/`, written like `release-2.31.0.md`, saying that Zotero RDF was replaced). If it hasn't, amend the 2.31.0 notes and the Changelog so that Zotero RDF never appears. Decide with the release plan.
- App Review: the plist change swaps one imported UTType declaration for another. Naming Citavi and Zotero in What's New is compatibility wording.
- `README.md` and the `AppStoreDescription` mention no export, so nothing to change.

## Steps

1. [ ] Spike: write RIS for 3 sample records by hand, import in Citavi on a Mac, **and in Zotero**, note what is dropped or garbled (encoding, `A2`/`ED`, series, notes) and compare with what the Zotero RDF import gives for the same records. Fix the tag mapping and line ending from that, and revisit open question 1 with the result.
2. [x] `RISWriter` and `RISWriterTests`.
3. [x] `RISDocument` (with the file name cleaning), `RISDocumentTests`, UTType and plist entry.
4. [x] Menu entry replaced, Zotero writer, document, RDF UTType, plist entry and `ZoteroRDFWriterTests` removed.
5. [x] Separate pure-move commit: `ZoteroRDF/` becomes `Bibliography/`.
6. [x] Changelog and release notes.
7. [ ] Manual test on device and Mac, with Citavi and Zotero.

## Open questions and risks

1. **Replace or keep Zotero RDF as well?** (for the person to decide.) Removing Zotero RDF loses what RIS can't carry well: translator and contributor roles (RIS has no standard tags, see 4), series and series number as their own fields, and the dedicated `bib:Book` typing with Zotero's own item fields. People who rely on RDF import (for example because they check that those fields arrive) lose that, and Zotero users may notice a poorer import. Alternative: keep `ZoteroRDFWriter`/`ZoteroRDFDocument` and the RDF type, add RIS as a fourth menu entry (Text, Markdown, Zotero, RIS) and accept two writers. That is the original plan, costs a bit more code and menu space, and loses nothing. The spike (Step 1) should show how much Zotero users lose with RIS, which helps the decision. If replaced, the RDF code is still in git history.
2. **Label.** Decided: "RIS (Citavi, Zotero)", so users see what they can import the file with. A subtitle in the `Menu` was not used because it does not render reliably. The accessibility hint "imports into Citavi and Zotero" stays. Rejected: "RIS" alone (neutral, but does not say where it imports) and "Citavi" (wrong for Zotero users).
3. **Citavi's exact import behaviour** was not verified here (no Citavi, no Mac), nor Zotero's RIS import. The format list above is from Citavi's public documentation as known to the author and should be checked against the current Citavi version (Citavi 6 / Citavi 2x for Windows and Citavi Web) in Step 1.
4. **Roles.** RIS has no standard tag for translators and little for contributors. They may land under authors in Citavi or Zotero, which would be wrong. Option: write only authors and editors as such and put the rest into a note.
5. **Encoding.** Citavi's RIS import may ask for or guess the encoding. UTF-8 with a BOM might help, but a BOM breaks some other importers. Decide in the spike.
6. **Reference type.** Everything is a `BOOK`, as in the Zotero export. Library catalogs also return articles, theses, media etc., and `BibliographicRecord` has no type. Out of scope here, but a type field would improve the export.
7. **UTType identifier** for `.ris`: there is no public Apple type. A made-up imported identifier works for the extension but may clash if the person has Citavi, EndNote or Zotero installed on a device that claims it. Check what the share sheet and Files do with it.
8. **Citavi on iPhone/iPad.** Citavi runs on Windows (and Web, with a macOS option via Parallels or Citavi Web), not natively on iOS, so the file is shared to a computer. Same as Zotero. Citavi Web import of RIS should be tested too.
9. Same known limits as before: temporary files in `tmp` are never deleted, and records are mapped on each redraw of the list view.
