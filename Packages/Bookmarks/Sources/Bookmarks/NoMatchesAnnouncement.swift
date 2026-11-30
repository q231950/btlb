//
//  NoMatchesAnnouncement.swift
//  Bookmarks
//
//  Created on 30.11.26.
//

import Localization

/// Decides when VoiceOver says "No matching bookmarks." while a person filters the bookmarks list.
///
/// The placeholder that replaces the list isn't reached while focus is in the search field, so the moment the
/// filter leaves nothing is announced, once. Count changes while typing aren't announced, and nothing is said
/// again until the filter matches something or is cleared.
struct NoMatchesAnnouncement {

    /// The localized sentence to announce.
    static var message: String {
        "bookmarks filter announcement no matches".localized(bundle: .module)
    }

    private var hasAnnounced = false

    /// Call when the filter has settled.
    /// - Parameters:
    ///   - searchText: the filter text
    ///   - matchCount: the number of bookmarks the filter matches
    /// - Returns: whether to announce `message` now
    mutating func shouldAnnounce(searchText: String, matchCount: Int) -> Bool {
        guard !searchText.isEmpty, matchCount == 0 else {
            hasAnnounced = false
            return false
        }

        guard !hasAnnounced else { return false }

        hasAnnounced = true
        return true
    }
}
