//
//  AccessibilityAuditTests.swift
//  BTLBUITests
//
//  Created on 30.11.26.
//

import XCTest

/// Runs Xcode's accessibility audit on the main screens of every tab, seeded with the demo account,
/// so missing labels, too small hit targets, clipped text and the like show up as test failures.
///
/// Every audit type is checked. If an audit type reports a false positive in system UI, ignore that issue in
/// `isKnownIssue(_:)` by its element, rather than turning the audit type off.
final class AccessibilityAuditTests: AccessibilityUITestCase {

    func testAccountsTabAndLoanDetail() throws {
        let loansPage = app.navigateToAccountsSection()
        // the seeded demo account loads its loans after launch
        waitForElement(app.staticTexts["Der Process"])
        try audit("accounts list", ignoring: isKnownIssue)

        let loanPage = loansPage.selectLoan(title: "Der Process")
        try audit("loan detail", ignoring: isKnownIssue)
        loanPage.tapDone()
    }

    func testBookmarksTab() throws {
        app.tabBars.buttons["Lesezeichen"].tap()
        try audit("bookmarks list", ignoring: isKnownIssue)
    }

    func testSearchTab() throws {
        app.tabBars.buttons["Suche"].tap()
        try audit("search history", ignoring: isKnownIssue)
    }

    func testMoreTab() throws {
        app.tabBars.buttons["Mehr"].tap()
        try audit("more list", ignoring: isKnownIssue)

        app.buttons["Einstellungen"].tap()
        try audit("settings", ignoring: isKnownIssue)
        app.navigationBars.buttons.element(boundBy: 0).tap()

        app.buttons["Informationen"].tap()
        try audit("about", ignoring: isKnownIssue)
    }

    /// Issues to ignore, for example false positives in system UI. Return `true` to ignore an issue.
    /// Empty for now, so the first run shows every finding.
    private func isKnownIssue(_ issue: XCUIAccessibilityAuditIssue) -> Bool {
        false
    }
}
