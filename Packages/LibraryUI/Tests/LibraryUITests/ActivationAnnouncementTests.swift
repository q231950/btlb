import XCTest

import LibraryCore
@testable import LibraryUI

final class ActivationAnnouncementTests: XCTestCase {

    func testFailureStatesAreAnnounced() {
        XCTAssertEqual(ActivationAnnouncement(state: .error), .failed)
        XCTAssertEqual(ActivationAnnouncement(state: .signInFailed), .signInFailed)
    }

    func testStatesWithoutResultAreNotAnnounced() {
        XCTAssertNil(ActivationAnnouncement(state: .inactive))
        XCTAssertNil(ActivationAnnouncement(state: .activating))
    }

    func testFailuresInterruptAndSuccessDoesNot() {
        XCTAssertEqual(ActivationAnnouncement.activated.priority, .default)
        XCTAssertEqual(ActivationAnnouncement.failed.priority, .high)
        XCTAssertEqual(ActivationAnnouncement.signInFailed.priority, .high)
    }

    func testMessages() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(ActivationAnnouncement.activated.message, "Signed in. Account activated.")
        XCTAssertEqual(ActivationAnnouncement.signInFailed.message, "Sign-in failed. Check your card number and password.")
    }
}
