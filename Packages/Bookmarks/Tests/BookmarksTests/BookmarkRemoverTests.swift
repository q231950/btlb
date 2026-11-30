import XCTest

import LibraryCore
import LibraryUI
@testable import Bookmarks

final class BookmarkRemoverTests: XCTestCase {

    @MainActor func testRemovingABookmarkAnnouncesIt() async {
        let announcements = AnnouncementRecorder()
        let removals = RemovalRecorder()
        let remover = BookmarkRemover(remove: { removals.identifiers.append($0.bookmarkIdentifier) },
                                      announce: { announcements.messages.append($0); announcements.priorities.append($1) })
        let bookmark = BookmarkMock()

        await remover.remove(bookmark)

        XCTAssertEqual(removals.identifiers, [bookmark.bookmarkIdentifier])
        XCTAssertEqual(announcements.messages, [BookmarkRemover.removedMessage])
        XCTAssertEqual(announcements.priorities, [.default])
    }

    @MainActor func testNothingIsAnnouncedWhenRemovingFails() async {
        let announcements = AnnouncementRecorder()
        let remover = BookmarkRemover(remove: { _ in throw BookmarkRemover.NotStoredError() },
                                      announce: { announcements.messages.append($0); announcements.priorities.append($1) })

        await remover.remove(BookmarkMock())

        XCTAssertTrue(announcements.messages.isEmpty)
    }

    @MainActor func testABookmarkThatIsntStoredCantBeRemoved() async {
        do {
            try await BookmarkRemover.removeFromStore(BookmarkMock())
            XCTFail("Expected NotStoredError")
        } catch {
            XCTAssertTrue(error is BookmarkRemover.NotStoredError)
        }
    }

    func testRemovedMessageInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(BookmarkRemover.removedMessage, "Bookmark removed.")
    }
}

/// Keeps the identifiers of the removed bookmarks.
@MainActor private final class RemovalRecorder {
    var identifiers: [String?] = []
}
