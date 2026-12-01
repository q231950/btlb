import XCTest
import WidgetKit

@testable import Utilities

final class WidgetStateTests: XCTestCase {

    private func makeViewModel(nextReturnInDays days: Int?, overallNumberOfLoans: Int = 1) -> WidgetState.ContentViewModel {
        // midday, so adding days never crosses into another day around midnight while the test runs
        let midday = Calendar.current.date(bySettingHour: 12, minute: 0, second: 0, of: .now)!
        let nextReturnDate = days.map { Calendar.current.date(byAdding: .day, value: $0, to: midday)! }

        return WidgetState.ContentViewModel(lastUpdate: .now,
                                            nextReturnDate: nextReturnDate,
                                            overallNumberOfLoans: overallNumberOfLoans,
                                            numberOfAccounts: 1,
                                            items: [])
    }

    func testWithoutLoanThePandaIsReadAsNoLoans() {
        let viewModel = makeViewModel(nextReturnInDays: nil, overallNumberOfLoans: 0)

        XCTAssertEqual(viewModel.daysUntilNextReturnDateDigits, "🐼")
        XCTAssertEqual(viewModel.daysUntilNextReturnDateText, "🐼")
        XCTAssertNotEqual(viewModel.daysUntilNextReturnDateAccessibilityLabel, "🐼")
        XCTAssertEqual(viewModel.daysUntilNextReturnDateTextAccessibilityLabel, viewModel.daysUntilNextReturnDateAccessibilityLabel)
    }

    func testOverdueIsNotANegativeNumber() {
        let viewModel = makeViewModel(nextReturnInDays: -2)

        XCTAssertEqual(viewModel.daysUntilNextReturnDateDigits, "!")
        XCTAssertFalse(viewModel.daysUntilNextReturnDateText.contains("-"))
        XCTAssertFalse(viewModel.daysUntilNextReturnDateAccessibilityLabel.contains("-"))
        XCTAssertEqual(viewModel.daysUntilNextReturnDateAccessibilityLabel, viewModel.daysUntilNextReturnDateText)
        XCTAssertNotEqual(viewModel.daysUntilNextReturnDateSubtitle(for: .systemMedium),
                          makeViewModel(nextReturnInDays: 2).daysUntilNextReturnDateSubtitle(for: .systemMedium))
    }

    func testDueInSomeDaysShowsTheNumber() {
        let viewModel = makeViewModel(nextReturnInDays: 3)

        XCTAssertEqual(viewModel.daysUntilNextReturnDateDigits, "3")
        XCTAssertTrue(viewModel.daysUntilNextReturnDateAccessibilityLabel.contains("3"))
        XCTAssertEqual(viewModel.daysUntilNextReturnDateTextAccessibilityLabel, viewModel.daysUntilNextReturnDateText)
    }

    func testDueTodayIsNotOverdue() {
        XCTAssertEqual(makeViewModel(nextReturnInDays: 0).daysUntilNextReturnDateDigits, "0")
    }

    func testMoreItemsCount() {
        let viewModel = makeViewModel(nextReturnInDays: 3, overallNumberOfLoans: 4)

        XCTAssertTrue(viewModel.hasMoreItems)
        XCTAssertEqual(viewModel.moreItemsCount, 4)
        XCTAssertTrue(viewModel.moreItemsAccessibilityLabel.contains("4"))
    }

    func testTextsInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The texts are only checked in English")

        XCTAssertEqual(makeViewModel(nextReturnInDays: nil).daysUntilNextReturnDateAccessibilityLabel, "No loans")
        XCTAssertEqual(makeViewModel(nextReturnInDays: -2).daysUntilNextReturnDateText, "Overdue")
        XCTAssertEqual(makeViewModel(nextReturnInDays: -2).daysUntilNextReturnDateSubtitle(for: .systemSmall), "The next return date has passed")
        XCTAssertEqual(makeViewModel(nextReturnInDays: 1).daysUntilNextReturnDateAccessibilityLabel, "1 day until the next return date")
        XCTAssertEqual(makeViewModel(nextReturnInDays: 3).daysUntilNextReturnDateAccessibilityLabel, "3 days until the next return date")
        XCTAssertEqual(makeViewModel(nextReturnInDays: 3, overallNumberOfLoans: 4).moreItemsAccessibilityLabel, "and 4 more")
    }
}
