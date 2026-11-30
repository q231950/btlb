import XCTest
@testable import Loans

final class LoanRowBookmarkActionTests: XCTestCase {

    func testTheActionFollowsTheBookmarkState() {
        XCTAssertEqual(LoanRowBookmarkAction(isBookmarked: false), .add)
        XCTAssertEqual(LoanRowBookmarkAction(isBookmarked: true), .remove)
    }

    func testEveryTextIsLocalized() {
        let texts = [LoanRowBookmarkAction.add.name,
                     LoanRowBookmarkAction.remove.name,
                     LoanRowBookmarkAction.announcement(isBookmarked: true),
                     LoanRowBookmarkAction.announcement(isBookmarked: false)]

        for text in texts {
            XCTAssertFalse(text.hasPrefix("loan row"), "\(text) isn't localized")
        }
    }

    func testTextsInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The texts are only checked in English")

        XCTAssertEqual(LoanRowBookmarkAction.add.name, "Add bookmark")
        XCTAssertEqual(LoanRowBookmarkAction.remove.name, "Remove bookmark")
        XCTAssertEqual(LoanRowBookmarkAction.announcement(isBookmarked: true), "Bookmark added.")
        XCTAssertEqual(LoanRowBookmarkAction.announcement(isBookmarked: false), "Bookmark removed.")
    }
}
