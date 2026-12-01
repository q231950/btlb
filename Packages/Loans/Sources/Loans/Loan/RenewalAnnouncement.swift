//
//  RenewalAnnouncement.swift
//  Loans
//
//  Created on 29.11.26.
//

import Foundation

import LibraryUI
import Localization

/// What VoiceOver says when a renewal a person started in the loan detail finishes.
///
/// Focus stays on the renew button, which only changes its colour and symbol, so the result is announced.
enum RenewalAnnouncement: Equatable {
    /// The loan was renewed and is now due on the given date.
    case renewed(newDueDate: Date)
    /// The library didn't renew the loan, or the renewal failed.
    case failed

    /// The localized sentence to announce, for example "Renewed. Now due December 20, 2026."
    var message: String {
        switch self {
        case .renewed(let newDueDate):
            let formattedDate = newDueDate.formatted(date: .long, time: .omitted)
            return Localization.localized("loan renewal announcement renewed now due \(formattedDate)")
        case .failed:
            return Localization.localized("loan renewal announcement failed")
        }
    }

    /// A failure needs attention and interrupts other speech, a success is the result the person waited for.
    var priority: AnnouncementPriority {
        switch self {
        case .renewed:
            .default
        case .failed:
            .high
        }
    }
}
