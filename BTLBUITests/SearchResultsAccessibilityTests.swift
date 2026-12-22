//
//  SearchResultsAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-S2: the results of a search, the loading row of the second page, a search without results, and the alert of a failed search.
/// Searches the made-up results of the search stub in the default catalogue.
/// See `Documentation/Accessibility-UI-tests-plan.md`, "Search tab".
final class SearchResultsAccessibilityTests: AccessibilityUITestCase {

    private var searchPage: SearchPage!

    override var seed: UITestSeed? { nil }

    override var additionalLaunchEnvironment: [String: String] {
        [UITestLaunchKey.search: UITestLaunch.SearchMode.stub.rawValue]
    }

    override func setUp() {
        super.setUp()

        // The search's default catalogue, the Staatsbibliothek zu Berlin. Only the results of Bücherhallen Hamburg have
        // a cover view (S6), but the catalogue selection disables Bücherhallen Hamburg for search, so it can't be picked.
        searchPage = app.navigateToSearchSection()
    }

    // MARK: U, audits

    func testAuditOfTheFirstPage() throws {
        searchForResults()

        try audit("search results, first page")
    }

    func testAuditWhileTheNextPageLoads() throws {
        searchForResults()
        scrollToTheLoadingRow()

        try audit("search results, loading the next page")
    }

    func testAuditOfASearchWithoutResults() throws {
        searchPage.search(for: SearchStub.noMatchesTerm)
        waitForElement(app.staticTexts["0 Treffer"])

        try audit("search without results")
    }

    // MARK: VO

    /// The number of results is the list's header (S10).
    func testNumberOfResultsIsTheHeader() {
        searchForResults()

        waitForElement(app.staticTexts["\(SearchStub.resultCount) Treffer"])
    }

    /// The loading row says that more results are loading (S5).
    func testLoadingRowIsLabelled() {
        searchForResults()

        let loadingRow = scrollToTheLoadingRow()

        XCTAssertEqual(loadingRow.label, "Weitere Treffer werden geladen")
    }

    /// Each result is a button with its title, and exposes no image (S6).
    ///
    /// Only the results of Bücherhallen Hamburg have a cover view, and it can't be picked for search, so this guards against
    /// images in the other rows only.
    func testResultRowsReadTheirTitleWithoutACover() {
        searchForResults()

        let row = searchPage.resultRow(title: SearchStub.title(ofResult: 1))
        XCTAssertTrue(row.label.contains(SearchStub.author), "The row's label \"\(row.label)\" has no author")
        XCTAssertEqual(row.images.count, 0, "The row of a result exposes an image")
    }

    /// A failed search shows an alert in German (S8).
    ///
    /// The plan asked for the "Unsupported Library" alert, which can't be reached: the search's library is always built with
    /// `enabledForSearch` true (`AppViewModel.createSearchCoordinator`, `SearchSectionViewModel.onLibrarySelected`), and
    /// the catalogue selection disables the unsupported libraries. Its texts come from the same catalog as the alert checked here.
    func testFailedSearchShowsAGermanAlert() throws {
        searchPage.search(for: SearchStub.errorTerm)

        let alert = waitForElement(app.alerts["Technischer Fehler"])
        let message = alert.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Die Suche in dieser Bibliothek ist fehlgeschlagen"))
        XCTAssertEqual(message.count, 1, "The alert's message isn't German")
        XCTAssertTrue(alert.buttons["OK"].exists, "The alert has no OK button")

        try audit("alert of a failed search")
    }

    // MARK: DT, at an accessibility text size only

    /// Every result row of the first page can be hit after scrolling, in the list's order.
    /// Scrolling to its end starts loading the second page, which doesn't move the rows above.
    func testDynamicTypeResultRowsCanBeHit() {
        searchForResults()

        let results = scrollContainer(containing: NSPredicate(format: "identifier == %@", AccessibilityIdentifier.Search.resultsItem))

        for result in 1...SearchStub.pageSize {
            assertHittableAfterScrolling(searchPage.resultRow(title: SearchStub.title(ofResult: result)), in: results)
        }
    }

    // MARK: Helpers

    /// Searches the stub's term and waits for its first result
    private func searchForResults() {
        searchPage.search(for: SearchStub.term)
        waitForElement(searchPage.resultRow(title: SearchStub.title(ofResult: 1)))
    }

    /// Scrolls down to the loading row of the second page, which the stub keeps on screen for a few seconds.
    ///
    /// - Returns: the loading row
    @discardableResult
    private func scrollToTheLoadingRow() -> XCUIElement {
        let loadingRow = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label == %@", "Weitere Treffer werden geladen"))
            .firstMatch
        let list = app.collectionViews.firstMatch

        for _ in 0..<10 where !loadingRow.exists {
            list.swipeUp()
        }

        return waitForElement(loadingRow, timeout: TimeInterval(SearchStub.nextPageDelaySeconds))
    }
}
