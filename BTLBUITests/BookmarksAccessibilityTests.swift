//
//  BookmarksAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 02.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-B1: the bookmark list, the list filtered without matches, and a bookmark's detail.
/// `setUp` bookmarks the demo loan "Der Process" in its detail, so the bookmark comes from a loan.
/// See `Documentation/Accessibility-UI-tests-plan.md`, "Bookmarks tab".
final class BookmarksAccessibilityTests: AccessibilityUITestCase {

    override func setUp() {
        super.setUp()

        bookmark(.process)

        app.tapTab(.bookmarks)
        waitForElement(bookmarkRow)
    }

    // MARK: U, audits

    func testAuditOfTheList() throws {
        try audit("bookmark list")
    }

    func testAuditOfTheFilteredListWithoutMatches() throws {
        filter(by: "zzzz")
        waitForElement(app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "nichts gefunden")).firstMatch)

        try audit("bookmark list filtered without matches")
    }

    func testAuditOfTheDetail() throws {
        openDetail()

        try audit("bookmark detail")
    }

    // MARK: VO

    /// The badge says where the bookmark comes from, not the symbol's name `tray.full` (B5).
    ///
    /// The badge is set inside the row's button, so it's either part of the row's label or an element of its own (*verify* which).
    func testBadgeSaysTheBookmarkComesFromALoan() {
        let fromALoan = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", "Aus einer Ausleihe"))
        XCTAssertGreaterThan(fromALoan.count, 0, "Nothing says that the bookmark comes from a loan")
        XCTAssertTrue(bookmarkRow.label.contains(DemoLoan.process.title), "The row's label \"\(bookmarkRow.label)\" has no title")

        let symbolNames = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", "tray.full"))
        XCTAssertEqual(symbolNames.count, 0, "An element reads the symbol name tray.full")
        assertNoDecorativeImages(["tray.full", "building.columns"])
    }

    /// The title comes first in the detail, and each key and value pair is one element (B6).
    ///
    /// A bookmark of a loan has the loan's title and infos, but no author.
    func testDetailTitleComesFirstAndPairsAreSingleElements() {
        openDetail()

        let title = waitForElement(app.staticTexts[DemoLoan.process.title])
        // *verify* that the loan's infos are copied to the bookmark (`BookmarkService.addFavourite(forLoan:)`)
        assertSingleElement(label: "Verfasser, \(DemoLoan.process.author)", parts: ["Verfasser", DemoLoan.process.author])
        assertSingleElement(label: "Medienart, Buch", parts: ["Medienart", "Buch"])

        // A rough check of the reading order: nothing of the content is above the title.
        let firstPair = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label == %@", "Verfasser, \(DemoLoan.process.author)"))
            .firstMatch
        XCTAssertLessThan(title.frame.minY, firstPair.frame.minY, "The title isn't above the bookmark's infos")
    }

    /// The delete button is labelled, and after deleting, the list no longer has the bookmark.
    /// The announcement is covered by the `BookmarkRemover` unit tests.
    func testDeletingFromTheDetail() {
        openDetail()

        let deleteButton = waitForElement(app.buttons[AccessibilityIdentifier.Bookmarks.detailDelete])
        XCTAssertEqual(deleteButton.label, "Lesezeichen entfernen")

        deleteButton.tap()
        // the confirmation dialog's button has the delete button's label, but not its identifier
        let confirmButton = app.buttons
            .matching(NSPredicate(format: "label == %@ AND identifier != %@", "Lesezeichen entfernen", AccessibilityIdentifier.Bookmarks.detailDelete))
            .firstMatch
        waitForElement(confirmButton).tap()

        waitFor(bookmarkRow, toMatch: NSPredicate(format: "exists == false"))
        waitForElement(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Hier erscheinen deine Lesezeichen")).firstMatch)
    }

    // MARK: DT, at an accessibility text size only

    /// The bookmark's row can be hit in the list.
    func testDynamicTypeRowCanBeHit() {
        assertHittableAfterScrolling(bookmarkRow)
    }

    /// In the detail, the export menu and the delete button can be hit, and so can the pairs after scrolling.
    func testDynamicTypeDetailCanBeHit() {
        openDetail()

        // In the toolbar, which doesn't scroll. The menu is found by identifier only, whatever its element type.
        let exportMenu = app.descendants(matching: .any).matching(identifier: AccessibilityIdentifier.Export.menu).firstMatch
        XCTAssertTrue(waitForElement(exportMenu).isHittable, "The export menu can't be hit")
        XCTAssertTrue(app.buttons[AccessibilityIdentifier.Bookmarks.detailDelete].isHittable, "The delete button can't be hit")

        // The detail's scroll view, not the list behind it
        let author = "Verfasser, \(DemoLoan.process.author)"
        waitForElement(app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", author)).firstMatch)
        let detail = scrollContainer(containing: NSPredicate(format: "label == %@", author))

        for pair in [author, "Medienart, Buch"] {
            let element = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", pair)).firstMatch
            assertHittableAfterScrolling(element, in: detail)
        }
    }

    // MARK: Helpers

    /// The row of the bookmark, the only one
    private var bookmarkRow: XCUIElement {
        app.buttons.matching(identifier: AccessibilityIdentifier.Bookmarks.listItem).firstMatch
    }

    /// Bookmarks a demo loan in its detail and closes the detail
    private func bookmark(_ loan: DemoLoan) {
        let loansPage = app.navigateToAccountsSection()
        // the seeded demo account loads its loans after launch
        waitForElement(loansPage.loanRow(barcode: loan.barcode), timeout: 20)

        let loanPage = loansPage.selectLoan(barcode: loan.barcode)
        let bookmark = waitForElement(app.descendants(matching: .any)
            .matching(identifier: AccessibilityIdentifier.Detail.bookmark)
            .firstMatch)
        bookmark.tap()
        waitFor(bookmark, toMatch: NSPredicate(format: "isSelected == true"))

        loanPage.tapDone()
    }

    /// Filters the list by a text in its search field
    private func filter(by text: String) {
        let searchField = app.searchFields.firstMatch
        if !searchField.waitForExistence(timeout: 2) {
            // the field can be hidden until the list is pulled down
            app.collectionViews.firstMatch.swipeDown()
        }

        waitForElement(searchField).tap()
        searchField.typeText(text)
    }

    /// Opens the bookmark's detail
    private func openDetail() {
        bookmarkRow.tap()
        waitForElement(app.buttons[AccessibilityIdentifier.Bookmarks.detailDelete])
    }
}
