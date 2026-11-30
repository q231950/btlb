//
//  BookmarkRemover.swift
//  Bookmarks
//
//  Created on 30.11.26.
//

import CoreData

import LibraryCore
import LibraryUI
import Localization
import Utilities

/// Removes a bookmark and tells VoiceOver that it is gone.
///
/// After a deletion the screen changes (the detail closes, or the row disappears) and VoiceOver focus lands
/// somewhere in the list, so the result is announced: "Bookmark removed."
@MainActor struct BookmarkRemover {

    /// The bookmark isn't stored in Core Data, so it can't be removed.
    struct NotStoredError: Error {}

    private let remove: @MainActor (any Bookmark) async throws -> Void
    private let announce: @MainActor (String, AnnouncementPriority) -> Void

    /// - Parameters:
    ///   - remove: removes the bookmark from the store
    ///   - announce: speaks a localized message with VoiceOver
    init(remove: @escaping @MainActor (any Bookmark) async throws -> Void = BookmarkRemover.removeFromStore,
         announce: @escaping @MainActor (String, AnnouncementPriority) -> Void = { Announcer.announce($0, priority: $1) }) {
        self.remove = remove
        self.announce = announce
    }

    /// The localized sentence announced after a bookmark was removed.
    nonisolated static var removedMessage: String {
        "bookmark removed announcement".localized(bundle: .module)
    }

    /// Removes the bookmark and announces it. Nothing is announced when removing fails.
    func remove(_ bookmark: any Bookmark) async {
        do {
            try await remove(bookmark)
            announce(Self.removedMessage, .default)
        } catch {
            print("Failed to remove bookmark: \(error)")
        }
    }

    /// Removes the bookmark from its managed object context.
    static func removeFromStore(_ bookmark: any Bookmark) async throws {
        guard let managedBookmark = bookmark as? NSManagedObject, let context = managedBookmark.managedObjectContext else {
            throw NotStoredError()
        }

        let identifier = bookmark.bookmarkIdentifier
        let title = bookmark.bookmarkTitle
        let controller = BookmarkService(managedObjectContext: context)
        try await context.perform {
            try controller.removeBookmark(identifier: identifier, title: title)
        }
    }
}
