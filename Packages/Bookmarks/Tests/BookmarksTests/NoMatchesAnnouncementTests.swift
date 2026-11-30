import XCTest

@testable import Bookmarks

final class NoMatchesAnnouncementTests: XCTestCase {

    func testAFilterWithoutMatchesIsAnnounced() {
        var announcement = NoMatchesAnnouncement()

        XCTAssertTrue(announcement.shouldAnnounce(searchText: "xyz", matchCount: 0))
    }

    func testAFilterWithMatchesIsntAnnounced() {
        var announcement = NoMatchesAnnouncement()

        XCTAssertFalse(announcement.shouldAnnounce(searchText: "Gibson", matchCount: 3))
    }

    func testNoFilterIsntAnnounced() {
        var announcement = NoMatchesAnnouncement()

        XCTAssertFalse(announcement.shouldAnnounce(searchText: "", matchCount: 0), "An empty list without a filter shows its own placeholder")
    }

    func testNoMatchesAreAnnouncedOnceWhileTyping() {
        var announcement = NoMatchesAnnouncement()

        XCTAssertTrue(announcement.shouldAnnounce(searchText: "xy", matchCount: 0))
        XCTAssertFalse(announcement.shouldAnnounce(searchText: "xyz", matchCount: 0))
    }

    func testNoMatchesAreAnnouncedAgainAfterSomethingMatched() {
        var announcement = NoMatchesAnnouncement()

        XCTAssertTrue(announcement.shouldAnnounce(searchText: "xy", matchCount: 0))
        XCTAssertFalse(announcement.shouldAnnounce(searchText: "x", matchCount: 2))
        XCTAssertTrue(announcement.shouldAnnounce(searchText: "xy", matchCount: 0))
    }

    func testNoMatchesAreAnnouncedAgainAfterTheFilterWasCleared() {
        var announcement = NoMatchesAnnouncement()

        XCTAssertTrue(announcement.shouldAnnounce(searchText: "xy", matchCount: 0))
        XCTAssertFalse(announcement.shouldAnnounce(searchText: "", matchCount: 0))
        XCTAssertTrue(announcement.shouldAnnounce(searchText: "xy", matchCount: 0))
    }

    func testMessageInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(NoMatchesAnnouncement.message, "No matching bookmarks.")
    }
}
