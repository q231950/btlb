//
//  ActivationAnnouncement.swift
//  LibraryUI
//
//  Created on 30.11.26.
//

import Foundation

import LibraryCore
import Localization

/// What VoiceOver says when a person activated an account, from the account's row in the list or from its editor.
///
/// The row or the toolbar button only changes its text and focus is somewhere else, so the result is announced.
/// Where the failure opens a sheet instead (the account editor), VoiceOver reads the sheet and there is nothing to announce.
public enum ActivationAnnouncement: Equatable {
    /// The account signed in and is active now.
    case activated
    /// Signing in failed because of an error, for example the network, and can be tried again.
    case failed
    /// The library didn't accept the credentials.
    case signInFailed

    /// - Parameter state: the result of activating an account, there is nothing to announce while it is still going on or not done
    public init?(state: ActivationState) {
        switch state {
        case .activated:
            self = .activated
        case .error:
            self = .failed
        case .signInFailed:
            self = .signInFailed
        case .inactive, .activating:
            return nil
        }
    }

    /// The localized sentence to announce. Failures say what the row says in place.
    public var message: String {
        switch self {
        case .activated:
            Localization.localized("activation announcement activated", in: .module)
        case .failed:
            "activation failed copy".localized
        case .signInFailed:
            Localization.localized("activation announcement sign in failed", in: .module)
        }
    }

    /// A failure needs attention and interrupts other speech, a success is the result the person waited for.
    public var priority: AnnouncementPriority {
        switch self {
        case .activated:
            .default
        case .failed, .signInFailed:
            .high
        }
    }
}
