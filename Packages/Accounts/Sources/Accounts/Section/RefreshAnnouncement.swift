//
//  RefreshAnnouncement.swift
//  Accounts
//
//  Created on 29.11.26.
//

import Foundation

import LibraryCore
import Localization
import Utilities

/// What VoiceOver says when a person pulled to refresh their accounts and the update finished without errors,
/// for example "Accounts updated. 2 loans due within 3 days."
///
/// There is no announcement after errors, because the error sheet opens and VoiceOver reads it.
enum RefreshAnnouncement: Equatable {
    /// The accounts were updated and no loan is due within the notification threshold.
    case updated
    /// The accounts were updated and the given number of loans is due within the given number of days, or overdue.
    case updatedWithLoansDueSoon(count: Int, days: Int)

    /// - Parameters:
    ///   - result: the result of updating the accounts
    ///   - daysThreshold: how many days before their due date loans count as due soon, the notification threshold in Settings
    ///   - now: today
    ///   - calendar: the calendar to count the days in
    init?(result: UpdateResult, daysThreshold: Int, now: Date = .now, calendar: Calendar = .current) {
        guard result.errors.isEmpty else { return nil }

        let dueSoonCount = result.renewableItems.filter { item in
            calendar.numberOfDaysBetween(now, and: item.expirationDate) <= daysThreshold
        }.count

        self = dueSoonCount > 0 ? .updatedWithLoansDueSoon(count: dueSoonCount, days: daysThreshold) : .updated
    }

    /// The localized sentence to announce.
    var message: String {
        switch self {
        case .updated:
            Localization.localized("accounts refresh announcement updated")
        case .updatedWithLoansDueSoon(let count, let days):
            Localization.localized("accounts refresh announcement updated \(count) loans due within \(days) days")
        }
    }
}
