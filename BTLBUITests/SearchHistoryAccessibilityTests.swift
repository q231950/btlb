//
//  SearchHistoryAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-S1: the start of the search, without a history and with the history after one search.
/// Searches the made-up results of the search stub, no catalogue. See `Documentation/Accessibility-UI-tests-plan.md`, "Search tab".
final class SearchHistoryAccessibilityTests: AccessibilityUITestCase {

    private var searchPage: SearchPage!

    override var seed: UITestSeed? { nil }

    override var additionalLaunchEnvironment: [String: String] {
        [UITestLaunchKey.search: UITestLaunch.SearchMode.stub.rawValue]
    }

    override func setUp() {
        super.setUp()

        searchPage = app.navigateToSearchSection()
    }

    // MARK: U, audits

    func testAuditOfTheWelcomeText() throws {
        waitForElement(welcomeText)

        try audit("search start without a history")
    }

    func testAuditOfTheHistory() throws {
        searchOnceAndShowTheHistory()

        try audit("search history after one search")
    }

    // MARK: VO

    func testCatalogueButtonIsLabelled() {
        let catalogueButton = waitForElement(searchPage.catalogueButton)

        XCTAssertEqual(catalogueButton.label, "Katalog für die Suche auswählen")
    }

    /// Each previous search is one button whose label has the term, the number of hits and the day, without the time (S4).
    func testHistoryRowIsOneButtonWithTermHitsAndDay() {
        let row = searchOnceAndShowTheHistory()

        XCTAssertEqual(searchPage.historyItems.count, 1, "One search left more than one history row")
        // The row ignores its children and has the button trait (*verify* that XCUITest reports it as a button).
        XCTAssertEqual(row.elementType, .button, "The history row is a \(row.elementType.rawValue), not a button")

        // "Elbe, 30 Treffer, 1. Dez. 2026": the day is the one of the test run, so only its time is checked to be missing
        let termAndHits = "\(SearchStub.term), \(SearchStub.resultCount) Treffer, "
        XCTAssertTrue(row.label.hasPrefix(termAndHits), "The history row's label \"\(row.label)\" doesn't start with \"\(termAndHits)\"")
        XCTAssertGreaterThan(row.label.count, termAndHits.count, "The history row's label \"\(row.label)\" has no day")
        XCTAssertFalse(row.label.contains(":"), "The history row's label \"\(row.label)\" has a time")
    }

    /// Deleting is an action of the row, not a separate button with a symbol (S3).
    func testHistoryRowHasNoSeparateDeleteButton() {
        searchOnceAndShowTheHistory()

        XCTAssertFalse(app.buttons["Suche nach \(SearchStub.term) löschen"].exists, "The history row has a separate delete button")
        assertNoDecorativeImages(["xmark.circle.fill"])
    }

    // MARK: DT, at an accessibility text size only

    // The history row stacks its parts at accessibility sizes (S4), but it is one element that ignores its children,
    // so the stacking can't be measured by frames. The `.textClipped` audit of `testAuditOfTheHistory` covers it.

    /// The catalogue button and the history row can be hit, with the keyboard on display.
    func testDynamicTypeHistoryRowCanBeHit() {
        assertHittableAfterScrolling(waitForElement(searchPage.catalogueButton))

        let row = searchOnceAndShowTheHistory()
        // The history covers the results while the search field is being edited, its list is the one on display.
        let history = scrollContainer(containing: NSPredicate(format: "identifier == %@", AccessibilityIdentifier.Search.historyItem))

        assertHittableAfterScrolling(row, in: history)
    }

    // MARK: Helpers

    /// The text that shows while there's no history ("Hier erscheint dein Suchverlauf…")
    private var welcomeText: XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Hier erscheint dein Suchverlauf")).firstMatch
    }

    /// Searches once, then shows the history: it covers the results while the search field is being edited.
    ///
    /// - Returns: the history row of the search
    @discardableResult
    private func searchOnceAndShowTheHistory() -> XCUIElement {
        searchPage.search(for: SearchStub.term)
        waitForElement(searchPage.resultRows.firstMatch)

        searchPage.searchField.tap()

        return waitForElement(searchPage.historyItems.firstMatch)
    }
}
