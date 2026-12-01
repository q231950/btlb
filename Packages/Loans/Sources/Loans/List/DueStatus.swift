//
//  DueStatus.swift
//  Loans
//
//  Created on 29.11.26.
//

import Foundation

import Localization
import Utilities

/// When a loan is due, relative to today, for example "Due tomorrow" or "Overdue by 3 days".
///
/// Shown next to the due date of a loan, so neither sighted nor VoiceOver users have to work it out from the date.
public enum DueStatus: Equatable {
    /// The due date has passed by the given number of days, at least 1.
    case overdue(days: Int)
    /// The loan is due today.
    case dueToday
    /// The loan is due tomorrow.
    case dueTomorrow
    /// The loan is due in the given number of days, at least 2.
    case dueIn(days: Int)

    /// - Parameters:
    ///   - dueDate: the date the loan is due
    ///   - now: today, any time of the day
    ///   - calendar: the calendar to count the days in
    public init(dueDate: Date, now: Date = .now, calendar: Calendar = .current) {
        let days = calendar.numberOfDaysBetween(now, and: dueDate)

        switch days {
        case ..<0:
            self = .overdue(days: -days)
        case 0:
            self = .dueToday
        case 1:
            self = .dueTomorrow
        default:
            self = .dueIn(days: days)
        }
    }

    /// Whether the loan is overdue or due within the given number of days, for example the notification threshold in Settings.
    /// The loans the "Due soon" rotor of the accounts list jumps between.
    public func isDueSoon(withinDays days: Int) -> Bool {
        switch self {
        case .overdue, .dueToday:
            true
        case .dueTomorrow:
            days >= 1
        case .dueIn(let dueInDays):
            dueInDays <= days
        }
    }

    /// The localized status, for example "Due in 12 days".
    public var text: String {
        switch self {
        case .overdue(let days):
            Localization.localized("loan due status overdue by \(days) days")
        case .dueToday:
            Localization.localized("loan due status due today")
        case .dueTomorrow:
            Localization.localized("loan due status due tomorrow")
        case .dueIn(let days):
            Localization.localized("loan due status due in \(days) days")
        }
    }
}
