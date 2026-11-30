//
//  WidgetState.swift
//  
//
//  Created by Martin Kim Dung-Pham on 30.11.22.
//

import Foundation
import WidgetKit
import Localization
import LibraryCore

public enum WidgetState: Codable {

    case accountInfo(viewModel: AccountInfoViewModel)
    case content(viewModel: ContentViewModel)

    public struct AccountInfoViewModel: Codable {

        public let accountsCount: Int
        public let activatedAccountsCount: Int

        public init(accountsCount: Int, activatedAccountsCount: Int) {
            self.accountsCount = accountsCount
            self.activatedAccountsCount = activatedAccountsCount
        }
    }

    public class ContentViewModel: Codable, ObservableObject {

        /// The last time accounts were updated
        public let lastUpdate: Date

        public let overallNumberOfLoans: Int
        public let numberOfAccounts: Int

        public let items: [Item]

        public var hasMoreItems: Bool {
            overallNumberOfLoans > items.count
        }

        /// The date the next return of a borrowed item is due
        private let nextReturnDate: Date?

        public init(lastUpdate: Date, nextReturnDate: Date?, overallNumberOfLoans: Int, numberOfAccounts: Int, items: [Item]) {
            self.lastUpdate = lastUpdate
            self.nextReturnDate = nextReturnDate
            self.overallNumberOfLoans = overallNumberOfLoans
            self.numberOfAccounts = numberOfAccounts
            self.items = items
        }

        /// The number of loans that aren't listed in ``items``, said instead of an ellipsis.
        public var moreItemsCount: Int {
            max(0, overallNumberOfLoans - items.count)
        }

        /// What VoiceOver reads instead of the ellipsis after the listed loans, for example "and 3 more".
        public var moreItemsAccessibilityLabel: String {
            let format = "widget and %lld more".localized(bundle: .localization)
            return String.localizedStringWithFormat(format, moreItemsCount)
        }

        /// The number of days until the next return date, negative when it has passed, `nil` when there is no loan.
        private var daysUntilNextReturnDate: Int? {
            guard let nextReturnDate else { return nil }
            return Calendar.current.numberOfDaysBetween(.now, and: nextReturnDate)
        }

        private var isOverdue: Bool {
            (daysUntilNextReturnDate ?? 0) < 0
        }

        /// "3 days", "Overdue" when the next return date has passed, or a panda when there is no loan.
        public var daysUntilNextReturnDateText: String {
            guard let nextReturnDate else { return "🐼" }
            guard !isOverdue else { return "widget overdue".localized(bundle: .localization) }

            return Localization.daysText(between: nextReturnDate, and: .now)
        }

        /// What VoiceOver reads for ``daysUntilNextReturnDateText`` when it is followed by its subtitle: the same text, but "No loans" instead of the panda.
        public var daysUntilNextReturnDateTextAccessibilityLabel: String {
            guard nextReturnDate != nil else { return "widget no loans".localized(bundle: .localization) }
            return daysUntilNextReturnDateText
        }

        public func daysUntilNextReturnDateSubtitle(for widgetFamily: WidgetFamily) -> String {
            guard nextReturnDate != nil else { return "no item to return".localized(bundle: .localization) }
            guard !isOverdue else { return "widget overdue subtitle".localized(bundle: .localization) }

            switch widgetFamily {
            case .systemSmall:
                return "until next return date".localized(bundle: .localization)
            default:
                return "until next return date long".localized(bundle: .localization)
            }
        }

        /// The number of days for the smallest widgets, "!" when the next return date has passed, or a panda when there is no loan.
        public var daysUntilNextReturnDateDigits: String {
            guard let daysUntilNextReturnDate else { return "🐼" }
            guard !isOverdue else { return "!" }

            return "\(daysUntilNextReturnDate)"
        }

        /// What VoiceOver reads for the days until the next return date, in a full sentence where the widget shows only the number or a panda:
        /// "3 days until the next return date", "Overdue" or "No loans".
        public var daysUntilNextReturnDateAccessibilityLabel: String {
            guard let daysUntilNextReturnDate else { return "widget no loans".localized(bundle: .localization) }
            guard !isOverdue else { return "widget overdue".localized(bundle: .localization) }

            let format = "widget %lld days until next return date".localized(bundle: .localization)
            return String.localizedStringWithFormat(format, daysUntilNextReturnDate)
        }
    }


}

public extension Localization {
    /// Calculate the number of days between 2 dates
    /// Returns "1 day" or "23 days"
    static func daysText(between date: Date, and currentDate: Date) -> String {
        let days = Calendar.current.numberOfDaysBetween(currentDate, and: date)

        return "\(days) \(days == 1 ? "day".localized(bundle: .localization) : "days".localized(bundle: .localization))"
    }
}
