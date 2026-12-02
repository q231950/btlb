//
//  SearchResultDetailAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-S3: the detail of a search result and its availability.
/// The detail and its availability are made up by the search stub, no catalogue. See `Documentation/Accessibility-UI-tests-plan.md`, "Search tab".
final class SearchResultDetailAccessibilityTests: AccessibilityUITestCase {

    private var searchPage: SearchPage!

    override var seed: UITestSeed? { nil }

    override var additionalLaunchEnvironment: [String: String] {
        [UITestLaunchKey.search: UITestLaunch.SearchMode.stub.rawValue]
    }

    override func setUp() {
        super.setUp()

        searchPage = app.navigateToSearchSection()
        searchPage.search(for: SearchStub.term)

        let row = waitForElement(searchPage.resultRow(title: SearchStub.title(ofResult: 1)))
        row.tap()

        // the button is disabled until the details are loaded
        waitFor(availabilityButton, toMatch: NSPredicate(format: "isEnabled == true"))
    }

    // MARK: U, audits

    func testAuditOfTheDetail() throws {
        try audit("search result detail")
    }

    func testAuditOfTheAvailability() throws {
        availabilityButton.tap()
        waitForElement(app.staticTexts["\(SearchStub.availableBranch): verfügbar"])

        try audit("availability of a search result")
    }

    // MARK: VO

    /// The bookmark is a toggle with the label "Lesezeichen", which stays when its selected state flips (S1).
    func testBookmarkIsAToggleWithAStableLabel() {
        // A button with the toggle trait, `.button` or `.toggle` in XCUITest (*verify* which), so it's found by identifier only.
        let bookmark = waitForElement(app.descendants(matching: .any)
            .matching(identifier: AccessibilityIdentifier.Detail.bookmark)
            .firstMatch)

        XCTAssertEqual(bookmark.label, "Lesezeichen")
        XCTAssertTrue([XCUIElement.ElementType.button, .toggle].contains(bookmark.elementType),
                      "The bookmark is a \(bookmark.elementType.rawValue), not a button or toggle")
        XCTAssertFalse(bookmark.isSelected, "The result is bookmarked before the tap")

        bookmark.tap()
        waitFor(bookmark, toMatch: NSPredicate(format: "isSelected == true"))
        XCTAssertEqual(bookmark.label, "Lesezeichen", "The bookmark's label changes with its state")

        bookmark.tap()
        waitFor(bookmark, toMatch: NSPredicate(format: "isSelected == false"))
        XCTAssertEqual(bookmark.label, "Lesezeichen", "The bookmark's label changes with its state")
    }

    /// The availability button says "Verfügbarkeit", and its value says how many copies are available, which its symbol shows (S1).
    /// The stub's result has available copies and one on loan.
    func testAvailabilityButtonIsLabelledWithAValue() {
        XCTAssertEqual(availabilityButton.label, "Verfügbarkeit")
        XCTAssertEqual(availabilityButton.value as? String, "Einige Exemplare verfügbar")
    }

    /// Each key and value pair is one element (A15, as in the loan detail).
    /// The author is also the result's subtitle, so it's a static text of its own and only the key is checked.
    func testPairsAreSingleElements() {
        assertSingleElement(label: "Verfasser, \(SearchStub.author)", parts: ["Verfasser"])
        assertSingleElement(label: "Verlag, \(SearchStub.publisher)", parts: ["Verlag", SearchStub.publisher])
    }

    /// Each availability row reads the branch and the status as one element, without its symbol (S9).
    func testAvailabilityRowsReadBranchAndStatus() {
        availabilityButton.tap()

        assertSingleElement(label: "\(SearchStub.availableBranch): verfügbar")
        assertSingleElement(label: "\(SearchStub.onLoanBranch): nicht verfügbar")
        assertSingleElement(label: "\(SearchStub.otherBranch): verfügbar")
        assertSingleElement(label: "\(SearchStub.unknownBranch): Verfügbarkeit nicht bekannt")

        assertNoDecorativeImages(["checkmark.circle.fill", "xmark.circle", "questionmark.circle"])
    }

    // MARK: DT

    // TODO: chunk 5 (DT, Accessibility XXXL): the toolbar buttons (`detail.bookmark`, `search.detail.availability`,
    // `export.menu`) and every pair can be hit after scrolling (`assertHittableAfterScrolling`), and the availability rows too.

    // MARK: Helpers

    /// The button that shows the availability
    private var availabilityButton: XCUIElement {
        app.buttons[AccessibilityIdentifier.Search.detailAvailability]
    }
}
