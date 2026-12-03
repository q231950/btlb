//
//  AccessibilityAuditTests.swift
//  BTLBUITests
//
//  Created on 30.11.26.
//

import XCTest

import AccessibilityIdentifiers

/// Runs Xcode's accessibility audit on the main screens of every tab, seeded with the demo account,
/// so missing labels, too small hit targets, clipped text and the like show up as test failures.
///
/// Every audit type is checked. If an audit type reports a false positive in system UI, add that issue to
/// `KnownAccessibilityIssues` by its element and screen, rather than turning the audit type off.
final class AccessibilityAuditTests: AccessibilityUITestCase {

    func testAccountsTabAndLoanDetail() throws {
        let loansPage = app.navigateToAccountsSection()
        // the seeded demo account loads its loans after launch
        waitForElement(app.staticTexts["Der Process"])
        try audit("accounts list")

        let loanPage = loansPage.selectLoan(title: "Der Process")
        try audit("loan detail")
        loanPage.tapDone()
    }

    func testBookmarksTab() throws {
        app.tapTab(.bookmarks)
        try audit("bookmarks list")
    }

    func testSearchTab() throws {
        app.tapTab(.search)
        try audit("search history")
    }

    func testMoreTab() throws {
        app.tapTab(.more)
        try audit("more list")

        app.buttons[AccessibilityIdentifier.More.settings].tap()
        try audit("settings")
        app.navigationBars.buttons.element(boundBy: 0).tap()

        app.buttons[AccessibilityIdentifier.More.about].tap()
        try audit("about")
    }
}
