//
//  AccessibilityAuditTests.swift
//  BTLBUITests
//
//  Created on 30.11.26.
//

import XCTest

/// Runs Xcode's accessibility audit on the main screens of every tab, signed in to the demo account,
/// so missing labels, too small hit targets, clipped text and the like show up as test failures.
///
/// Every audit type is checked. If an audit type reports a false positive in system UI, ignore that issue in
/// `isKnownIssue(_:)` by its element, rather than turning the audit type off.
final class AccessibilityAuditTests: XCTestCase {

    private var app: XCUIApplication!

    override func setUp() {
        super.setUp()

        continueAfterFailure = false
        XCUIDevice.shared.orientation = UIDevice.current.userInterfaceIdiom == .phone ? .portrait : .landscapeRight

        // the same stubbed network as `BTLBUITests`
        app = XCUIApplication()
        let processInfo = ProcessInfo()
        app.launchEnvironment["STUB_PATH"] = "\(processInfo.environment["PROJECT_DIR"] ?? "")/BTLBUITests/Stubs"
        app.launchEnvironment["THE_STUBBORN_NETWORK_UI_TESTING"] = "YES"
        app.launchEnvironment["STUB_NAME"] = name
        app.launch()

        app.signIn(login: "demo", password: "demo", library: "Bücherhallen Hamburg")
    }

    override func tearDown() {
        app.deleteAllAccounts()

        super.tearDown()
    }

    func testAccountsTabAndLoanDetail() throws {
        let loansPage = app.navigateToAccountsSection()
        try audit("accounts list")

        let loanPage = loansPage.selectLoan(title: "Der Process")
        try audit("loan detail")
        loanPage.tapDone()
    }

    func testBookmarksTab() throws {
        app.tabBars.buttons["Lesezeichen"].tap()
        try audit("bookmarks list")
    }

    func testSearchTab() throws {
        app.tabBars.buttons["Suche"].tap()
        try audit("search history")
    }

    func testMoreTab() throws {
        app.tabBars.buttons["Mehr"].tap()
        try audit("more list")

        app.buttons["Einstellungen"].tap()
        try audit("settings")
        app.navigationBars.buttons.element(boundBy: 0).tap()

        app.buttons["Informationen"].tap()
        try audit("about")
    }

    /// Audits the screen that is on display, with every audit type.
    private func audit(_ screen: String) throws {
        try XCTContext.runActivity(named: "Accessibility audit of the \(screen)") { _ in
            try app.performAccessibilityAudit(for: .all) { issue in
                self.isKnownIssue(issue)
            }
        }
    }

    /// Issues to ignore, for example false positives in system UI. Return `true` to ignore an issue.
    /// Empty for now, so the first run shows every finding.
    private func isKnownIssue(_ issue: XCUIAccessibilityAuditIssue) -> Bool {
        false
    }
}
