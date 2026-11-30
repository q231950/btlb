//
//  AccountDeletionAnnouncement.swift
//  Accounts
//
//  Created on 30.11.26.
//

import Foundation

import LibraryUI
import Localization

/// What VoiceOver says when a person deleted an account from its editor, for example "Account Kim deleted."
///
/// The editor closes and focus lands somewhere in the list, so nothing else tells them that the account is gone.
struct AccountDeletionAnnouncement: Equatable {
    /// The name of the account that was deleted, if it had one.
    let accountName: String?

    /// The localized sentence to announce.
    var message: String {
        guard let accountName, !accountName.isEmpty else {
            return Localization.localized("account deleted announcement")
        }

        return Localization.localized("account deleted announcement \(accountName)")
    }

    /// The result of an action the person started.
    var priority: AnnouncementPriority {
        .default
    }
}
