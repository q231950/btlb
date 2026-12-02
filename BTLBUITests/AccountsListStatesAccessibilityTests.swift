//
//  AccountsListStatesAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 02.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-A2 and T-A7: the accounts list without accounts (the empty state) and with the demo account deactivated
/// (`BTLB_UI_TEST_SEED=demo-inactive`). See `Documentation/Accessibility-UI-tests-plan.md`, "Accounts tab".
final class AccountsListStatesAccessibilityTests: AccessibilityUITestCase {

    /// The tests launch with the seed of the state they check
    override var launchesOnSetUp: Bool { false }

    // MARK: T-A2, the empty state: U and VO

    func testAuditOfTheEmptyState() throws {
        showTheEmptyState()

        try audit("accounts list without accounts")
    }

    /// The tray symbol above the hint is decoration (A10). The hint and the button say what to do.
    func testEmptyStateHasNoSymbolImage() {
        showTheEmptyState()

        assertNoDecorativeImages(["tray.fill"])
        XCTAssertTrue(addAccountButton.exists, "The empty state has no button labelled \"Konto Hinzufügen\"")
    }

    // MARK: T-A7, the inactive account: U and VO

    func testAuditOfTheInactiveAccount() throws {
        showTheInactiveAccount()

        try audit("accounts list with an inactive account")
    }

    /// The row says that the account isn't activated, and its button is labelled. Activating the demo account is local:
    /// the row is replaced by the account's loans. The announcement of the result can't be observed in a UI test.
    func testInactiveAccountRowAndActivating() {
        let activate = showTheInactiveAccount()

        XCTAssertEqual(activate.label, "aktivieren")
        waitForElement(notActivatedText)
        XCTAssertTrue(app.buttons[AccessibilityIdentifier.Accounts.listItem].exists, "The inactive account has no header")

        activate.tap()
        // *verify* that the list replaces the row once the account is activated
        waitForElement(LoansPage(app: app).loanRow(barcode: DemoLoan.process.barcode), timeout: 20)
        waitFor(activate, toMatch: NSPredicate(format: "exists == false"))
    }

    // MARK: DT, at an accessibility text size only

    /// The hint and the button of the empty state can be hit. The empty state doesn't scroll, so they have to fit on screen.
    func testDynamicTypeEmptyStateCanBeHit() {
        let hint = showTheEmptyState()

        XCTAssertTrue(hint.isHittable, "The hint of the empty state can't be hit")
        XCTAssertTrue(addAccountButton.isHittable, "The add account button of the empty state can't be hit")
    }

    /// The activate button sits below the text, not beside it, and can be hit (A8). Unlike the charge row (A7), the row's
    /// text and button are separate elements, so the stacking is checked by their frames.
    func testDynamicTypeActivateButtonIsBelowTheText() {
        let activate = showTheInactiveAccount()

        assertHittableAfterScrolling(app.buttons[AccessibilityIdentifier.Accounts.listItem])
        assertHittableAfterScrolling(activate)

        let text = waitForElement(notActivatedText)
        XCTAssertGreaterThanOrEqual(activate.frame.minY, text.frame.maxY,
                                    "The activate button (\(activate.frame)) isn't below the text (\(text.frame))")
    }

    // MARK: Helpers

    /// The hint of the empty state ("Ziemlich leer hier ☝️ …")
    private var emptyStateHint: XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Ziemlich leer hier")).firstMatch
    }

    /// The button of the empty state that adds an account. It has no identifier, unlike the toolbar's `accounts.add`,
    /// whose label is "Konto hinzufügen" with a lowercase "h".
    private var addAccountButton: XCUIElement {
        app.buttons.matching(NSPredicate(format: "label == %@ AND identifier != %@",
                                         "Konto Hinzufügen", AccessibilityIdentifier.Accounts.add)).firstMatch
    }

    /// The text of the inactive account's row
    private var notActivatedText: XCUIElement {
        app.staticTexts["nicht aktiviert"]
    }

    /// Launches without accounts and shows the accounts tab.
    ///
    /// - Returns: the hint of the empty state
    @discardableResult
    private func showTheEmptyState() -> XCUIElement {
        launch(seed: nil)
        app.tapTab(.accounts)

        return waitForElement(emptyStateHint)
    }

    /// Launches with the deactivated demo account and shows the accounts tab.
    ///
    /// - Returns: the activate button of the account's row
    @discardableResult
    private func showTheInactiveAccount() -> XCUIElement {
        launch(seed: .demoInactive)
        app.tapTab(.accounts)

        // the row appears once the seed is saved
        return waitForElement(app.buttons[AccessibilityIdentifier.Accounts.inactiveActivate], timeout: 20)
    }
}
