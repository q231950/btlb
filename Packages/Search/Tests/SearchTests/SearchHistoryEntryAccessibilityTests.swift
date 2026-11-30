import XCTest

import LibraryCore
import Localization

@testable import Search

final class SearchHistoryEntryAccessibilityTests: XCTestCase {

    func testLabelSaysTheTermTheHitsAndTheDayWithoutTheTime() throws {
        let calendar = Calendar(identifier: .gregorian)
        let date = try XCTUnwrap(calendar.date(from: DateComponents(year: 2026, month: 5, day: 3, hour: 14, minute: 7, second: 32)))
        let suggestion = SearchSuggestionModel(searchTerm: "Neuromancer", date: date, resultsCount: 23)

        let label = SearchHistoryEntryAccessibility.label(for: suggestion, locale: Locale(identifier: "en_US"))

        XCTAssertEqual(label, "Neuromancer, \(Localization.Search.Text.searchHits(23)), May 3, 2026")
    }
}
