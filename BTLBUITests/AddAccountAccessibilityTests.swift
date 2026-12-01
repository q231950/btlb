//
//  AddAccountAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-A5: adding an account through the UI, from an app without accounts, by signing in to the demo account (`demo`/`demo`),
/// which never reaches a library. See `Documentation/Accessibility-UI-tests-plan.md`, "Accounts tab".
///
/// Only the success path. The failure, error and in-progress screens need the sign-in stubs (F10) and come with chunk 7.
final class AddAccountAccessibilityTests: AccessibilityUITestCase {

    /// Launched reset and without a seed, so the account is added through the UI
    override var seed: UITestSeed? { nil }

    /// The username and password of the demo account, `DemoAccount.username` and `DemoAccount.password`
    private let demoUsername = "demo"
    private let demoPassword = "demo"

    // MARK: U and VO, the success path

    func testSigningInToTheDemoAccount() throws {
        app.tapTab(.accounts)
        waitForElement(app.buttons[AccessibilityIdentifier.Accounts.add]).tap()

        // The empty form
        let username = waitForElement(app.textFields[AccessibilityIdentifier.SignIn.username])
        let password = app.secureTextFields[AccessibilityIdentifier.SignIn.password]
        let library = app.buttons[AccessibilityIdentifier.SignIn.library]
        let submit = app.buttons[AccessibilityIdentifier.SignIn.submit]

        try audit("empty sign-in form")

        assertFieldLabels(username: username, password: password)
        XCTAssertTrue(library.label.contains("Bibliothek Auswählen"), "The library button's label \"\(library.label)\" doesn't ask for a library")
        // Disabled until a library and the credentials are entered, with a label all the same (A24)
        XCTAssertEqual(submit.label, "Anmelden")
        XCTAssertFalse(submit.isEnabled, "The sign in button is enabled before a library and credentials are entered")

        // The library list
        library.tap()
        let hamburg = waitForElement(app.buttons[AccessibilityIdentifier.Libraries.listItem(identifier: TestLibrary.hamburgPublic)])
        try audit("library list")

        // Picking a library is local, the demo sign-in doesn't reach it.
        scrollToElement(hamburg)
        hamburg.tap()
        waitFor(library, toMatch: NSPredicate(format: "label CONTAINS %@", TestLibrary.hamburgPublicName))

        // The credentials. The fields keep their labels once they have text, a placeholder alone would be gone (A27).
        username.tap()
        username.typeText(demoUsername)
        password.tap()
        password.typeText(demoPassword)
        app.typeText(XCUIKeyboardKey.return.rawValue)

        assertFieldLabels(username: username, password: password)
        XCTAssertEqual(submit.label, "Anmelden")
        XCTAssertTrue(submit.isEnabled, "The sign in button is disabled with a library and credentials")

        // The success screen
        submit.tap()
        let startReading = waitForElement(app.buttons[AccessibilityIdentifier.SignIn.startReading], timeout: 20)
        XCTAssertEqual(startReading.label, "Loslesen")

        try audit("sign-in success")

        // The amount reads as currency, "1,50 €" with a no-break space, not "1.5€" (A30).
        // *verify* that the charges are loaded when the success screen shows.
        let charges = app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "Angefallene Gebühren")).firstMatch
        waitForElement(charges)
        XCTAssertTrue(charges.label.contains("1,50") && charges.label.contains("€"),
                      "The charges \"\(charges.label)\" aren't read as an amount in euros")
        XCTAssertFalse(charges.label.contains("1.5"), "The charges \"\(charges.label)\" are read as a decimal number")

        // Back in the list with the new account
        startReading.tap()
        waitForElement(app.buttons[AccessibilityIdentifier.Accounts.listItem], timeout: 20)
    }

    // MARK: DT

    // TODO: chunk 5 (DT, Accessibility XXXL): the library list can be scrolled to Bücherhallen Hamburg and it can be hit;
    // the sign-in form's fields and `signIn.submit` can be hit after scrolling.
    // TODO: chunk 7 (F10): the failure and error screens (`BTLB_UI_TEST_SIGN_IN=failure`, `=error`) and the in-progress
    // state of `signIn.submit` (`=slow`, A24); at AX XXXL, `signIn.failure.resetPassword` and `signIn.failure.close` (A23).

    // MARK: Helpers

    /// The fields' labels are their titles, not only their placeholders (A27)
    private func assertFieldLabels(username: XCUIElement,
                                   password: XCUIElement,
                                   file: StaticString = #filePath,
                                   line: UInt = #line) {
        XCTAssertEqual(username.label, "Bücherhallen-Karten Nummer", file: file, line: line)
        XCTAssertEqual(password.label, "Passwort", file: file, line: line)
    }
}
