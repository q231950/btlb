import XCTest

import LibraryUI
@testable import Accounts

final class AccountDeletionAnnouncementTests: XCTestCase {

    func testMessageWithName() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(AccountDeletionAnnouncement(accountName: "Kim").message, "Account Kim deleted.")
    }

    func testMessageWithoutName() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(AccountDeletionAnnouncement(accountName: nil).message, "Account deleted.")
        XCTAssertEqual(AccountDeletionAnnouncement(accountName: "").message, "Account deleted.")
    }

    func testMessageDiffersWithAndWithoutName() {
        XCTAssertNotEqual(AccountDeletionAnnouncement(accountName: "Kim").message,
                          AccountDeletionAnnouncement(accountName: nil).message)
        XCTAssertTrue(AccountDeletionAnnouncement(accountName: "Kim").message.contains("Kim"))
    }

    func testPriorityIsDefault() {
        XCTAssertEqual(AccountDeletionAnnouncement(accountName: "Kim").priority, .default)
    }
}
