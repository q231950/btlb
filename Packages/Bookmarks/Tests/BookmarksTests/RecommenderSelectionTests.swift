import XCTest

@testable import Bookmarks

final class RecommenderSelectionTests: XCTestCase {

    func testSelectingABookmark() {
        var selection = RecommenderSelection(limit: 2)
        let bookmark = BookmarkMock()

        XCTAssertEqual(selection.toggle(bookmark), .selected)

        XCTAssertTrue(selection.contains(bookmark))
        XCTAssertFalse(selection.isEmpty)
    }

    func testSelectingASelectedBookmarkDeselectsIt() {
        var selection = RecommenderSelection(limit: 2)
        let bookmark = BookmarkMock()
        selection.toggle(bookmark)

        XCTAssertEqual(selection.toggle(bookmark), .deselected)

        XCTAssertFalse(selection.contains(bookmark))
        XCTAssertTrue(selection.isEmpty)
    }

    func testTheMostRecentlySelectedBookmarkComesFirst() {
        var selection = RecommenderSelection(limit: 2)
        let first = BookmarkMock()
        let second = BookmarkMock()

        selection.toggle(first)
        selection.toggle(second)

        XCTAssertEqual(selection.bookmarks.map(\.bookmarkIdentifier), [second.bookmarkIdentifier, first.bookmarkIdentifier])
    }

    func testTheLimitStopsASelection() {
        var selection = RecommenderSelection(limit: 2)
        selection.toggle(BookmarkMock())
        selection.toggle(BookmarkMock())
        let third = BookmarkMock()

        XCTAssertEqual(selection.toggle(third), .limitReached)

        XCTAssertFalse(selection.contains(third))
        XCTAssertEqual(selection.bookmarks.count, 2)
    }

    func testDeselectingIsPossibleAtTheLimit() {
        var selection = RecommenderSelection(limit: 1)
        let bookmark = BookmarkMock()
        selection.toggle(bookmark)

        XCTAssertEqual(selection.toggle(bookmark), .deselected)
        XCTAssertEqual(selection.toggle(BookmarkMock()), .selected)
    }

    func testTheDefaultLimitIsTheServersLimit() {
        XCTAssertEqual(RecommenderSelection().limit, RecommenderAPI.maximumTitles)
        XCTAssertEqual(RecommenderSelection().limit, 10, "The footer and the limit announcement say 10")
    }
}
