//
//  LoanRowBookmarkAction.swift
//  Loans
//
//  Created on 30.11.26.
//

import Foundation

import Localization

/// The VoiceOver action of a loan row in the accounts list that adds or removes the loan's bookmark without opening its detail.
///
/// Nothing on screen changes when the action runs, so its result is announced.
enum LoanRowBookmarkAction: Equatable {
    /// The loan isn't bookmarked yet, the action adds the bookmark.
    case add
    /// The loan is bookmarked, the action removes the bookmark.
    case remove

    /// - Parameter isBookmarked: whether the loan is bookmarked now
    init(isBookmarked: Bool) {
        self = isBookmarked ? .remove : .add
    }

    /// The localized name of the action, "Add bookmark" or "Remove bookmark".
    var name: String {
        switch self {
        case .add:
            Localization.localized("loan row action add bookmark")
        case .remove:
            Localization.localized("loan row action remove bookmark")
        }
    }

    /// What VoiceOver says once the bookmark was added or removed.
    /// - Parameter isBookmarked: whether the loan is bookmarked after the action
    static func announcement(isBookmarked: Bool) -> String {
        if isBookmarked {
            Localization.localized("loan row announcement bookmark added")
        } else {
            Localization.localized("loan row announcement bookmark removed")
        }
    }
}
