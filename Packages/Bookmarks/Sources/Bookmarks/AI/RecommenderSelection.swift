//
//  RecommenderSelection.swift
//  Bookmarks
//
//  Created on 30.11.26.
//

import LibraryCore

/// The bookmarks a person selected to get recommendations for, at most `limit` of them.
struct RecommenderSelection {

    /// What a tap on a bookmark did.
    enum Change: Equatable {
        /// The bookmark was added to the selection.
        case selected
        /// The bookmark was removed from the selection.
        case deselected
        /// The bookmark wasn't added, because the selection is full.
        case limitReached
    }

    /// How many bookmarks can be selected; the server takes at most 10 titles.
    let limit: Int

    /// The selected bookmarks, the most recently selected first.
    private(set) var bookmarks: [any Bookmark] = []

    init(limit: Int = RecommenderAPI.maximumTitles) {
        self.limit = limit
    }

    var isEmpty: Bool {
        bookmarks.isEmpty
    }

    func contains(_ bookmark: any Bookmark) -> Bool {
        bookmarks.contains { $0.bookmarkIdentifier == bookmark.bookmarkIdentifier }
    }

    /// Selects the bookmark, or deselects it when it is already selected.
    /// - Returns: what changed, `limitReached` when the selection is full and nothing changed
    @discardableResult
    mutating func toggle(_ bookmark: any Bookmark) -> Change {
        if contains(bookmark) {
            bookmarks.removeAll { $0.bookmarkIdentifier == bookmark.bookmarkIdentifier }
            return .deselected
        }

        guard bookmarks.count < limit else {
            return .limitReached
        }

        bookmarks.insert(bookmark, at: 0)
        return .selected
    }
}
