//
//  CatalogueSelectionAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 02.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-S4: the selection of the catalogue to search, opened from the search tab. Nothing is searched.
/// See `Documentation/Accessibility-UI-tests-plan.md`, "Search tab".
///
/// Until a catalogue is picked, the search's catalogue is the Staatsbibliothek zu Berlin. Bücherhallen Hamburg is the one library
/// that the list of libraries disables for search.
final class CatalogueSelectionAccessibilityTests: AccessibilityUITestCase {

    private var searchPage: SearchPage!

    override var seed: UITestSeed? { nil }

    override func setUp() {
        super.setUp()

        searchPage = app.navigateToSearchSection()
        openTheSelection()
    }

    // MARK: U, audits

    func testAudit() throws {
        try audit("catalogue selection")
    }

    // MARK: VO

    /// The search's catalogue is the selected row, and no other one is. After picking another catalogue, that one is.
    func testCurrentCatalogueIsSelected() {
        let berlin = scrollToLibrary(TestLibrary.berlin)
        XCTAssertTrue(berlin.isSelected, "The search's catalogue isn't selected in the list")
        assertOnlySelectedRow(is: TestLibrary.berlin)

        let hamburgUniversity = scrollToLibrary(TestLibrary.hamburgUniversity)
        XCTAssertFalse(hamburgUniversity.isSelected, "A catalogue other than the search's is selected")
        hamburgUniversity.tap()
        waitFor(hamburgUniversity, toMatch: NSPredicate(format: "exists == false"))

        openTheSelection()
        let hamburgUniversityAgain = scrollToLibrary(TestLibrary.hamburgUniversity)
        XCTAssertTrue(hamburgUniversityAgain.isSelected, "The picked catalogue isn't selected in the list")
        assertOnlySelectedRow(is: TestLibrary.hamburgUniversity)
    }

    /// A library that can't be searched is disabled, the others are enabled. The hint that says why can't be read in a UI test.
    func testLibrariesThatCantBeSearchedAreDisabled() {
        let hamburgPublic = scrollToLibrary(TestLibrary.hamburgPublic)
        XCTAssertFalse(hamburgPublic.isEnabled, "Bücherhallen Hamburg, which can't be searched, is enabled")

        let berlin = scrollToLibrary(TestLibrary.berlin)
        XCTAssertTrue(berlin.isEnabled, "The Staatsbibliothek zu Berlin, which can be searched, is disabled")
    }

    /// The symbol that marks the selected row is decoration, the row has the selected trait instead.
    func testSelectedRowHasNoSymbolImage() {
        scrollToLibrary(TestLibrary.berlin)

        assertNoDecorativeImages(["building.columns.circle"])
    }

    // MARK: DT, at an accessibility text size only

    /// The search's catalogue and the catalogue the tests pick can be hit after scrolling, and so can the cancel button.
    func testDynamicTypeLibrariesCanBeHit() {
        let libraries = scrollContainer(containing: libraryRowPredicate)

        assertHittableAfterScrolling(libraryRow(TestLibrary.berlin), in: libraries, maxSwipes: 20)
        assertHittableAfterScrolling(libraryRow(TestLibrary.hamburgUniversity), in: libraries, maxSwipes: 20)

        // In the navigation bar, which doesn't scroll
        XCTAssertTrue(app.navigationBars.buttons["Abbrechen"].isHittable, "The cancel button can't be hit")
    }

    // MARK: Helpers

    /// Matches the rows of the library list
    private let libraryRowPredicate = NSPredicate(format: "identifier BEGINSWITH %@", AccessibilityIdentifier.Libraries.listItemPrefix)

    /// The row of a library, for example ``TestLibrary/berlin``
    private func libraryRow(_ identifier: String) -> XCUIElement {
        app.buttons[AccessibilityIdentifier.Libraries.listItem(identifier: identifier)]
    }

    /// Opens the catalogue selection and waits for its rows
    private func openTheSelection() {
        waitForElement(searchPage.catalogueButton).tap()
        waitForElement(app.buttons.matching(libraryRowPredicate).firstMatch)
    }

    /// Scrolls the lazy list until the library's row exists. Disabled rows may not count as hittable, so this only waits for it to exist.
    ///
    /// - Returns: the library's row
    @discardableResult
    private func scrollToLibrary(_ identifier: String, file: StaticString = #filePath, line: UInt = #line) -> XCUIElement {
        let row = libraryRow(identifier)
        let libraries = scrollContainer(containing: libraryRowPredicate)

        for _ in 0..<20 where !row.exists {
            libraries.swipeUp()
        }
        for _ in 0..<20 where !row.exists {
            libraries.swipeDown()
        }

        XCTAssertTrue(row.exists, "There's no row for the library \(identifier)", file: file, line: line)
        return row
    }

    /// Fails unless the library is the only selected row among the rows the lazy list has loaded
    private func assertOnlySelectedRow(is identifier: String, file: StaticString = #filePath, line: UInt = #line) {
        let selected = app.buttons.matching(libraryRowPredicate).allElementsBoundByIndex.filter { $0.isSelected }.map { $0.identifier }

        XCTAssertEqual(selected, [AccessibilityIdentifier.Libraries.listItem(identifier: identifier)],
                       "The selected rows are \(selected)", file: file, line: line)
    }
}
