import XCTest
@testable import More

final class MoreTests: XCTestCase {

    func testOpenSourceTitleInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The title is only checked in English")

        XCTAssertEqual(Entry.openSource.title, "Open Source")
    }

    /// The title used to be a literal, so it stayed English in every language.
    func testOpenSourceTitleIsTranslatedInThePackageCatalog() {
        let spanish = Bundle.module.path(forResource: "es", ofType: "lproj").flatMap(Bundle.init(path:))

        XCTAssertEqual(spanish?.localizedString(forKey: "Open Source", value: nil, table: nil), "Código abierto")
    }
}
