//
//  AddAccountAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-A5: adding an account through the UI, from an app without accounts. The success path signs in to the demo account
/// (`demo`/`demo`), which never reaches a library. The failure, error and in-progress screens come from the sign-in stub (F10),
/// with its wrong login. See `Documentation/Accessibility-UI-tests-plan.md`, "Accounts tab".
///
/// The tests sign in at the Staats- und Universitätsbibliothek Hamburg: Bücherhallen Hamburg is disabled for signing in.
final class AddAccountAccessibilityTests: AccessibilityUITestCase {

    /// The tests launch with the sign-in stub's mode they need
    override var launchesOnSetUp: Bool { false }

    /// The username and password of the demo account, `DemoAccount.username` and `DemoAccount.password`
    private let demoUsername = "demo"
    private let demoPassword = "demo"

    // MARK: U and VO, the success path

    func testSigningInToTheDemoAccount() throws {
        // The empty form
        let username = openTheSignInForm()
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
        waitForElement(app.buttons.matching(libraryRow).firstMatch)
        try audit("library list")

        // Picking a library is local, the demo sign-in doesn't reach it.
        pickTheSignInLibrary()

        // The credentials. The fields keep their labels once they have text, a placeholder alone would be gone (A27).
        enter(username: demoUsername, password: demoPassword)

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

    // MARK: U and VO, the failure, error and in-progress screens (F10)

    /// A wrong login shows the failure screen, with its title, its hints and a labelled close button, and without its symbol.
    /// The hint about the password reset and its button only show for Bücherhallen Hamburg, see the DT check below.
    func testFailureScreen() throws {
        openTheSignInForm(.failure)
        pickTheSignInLibraryAndEnterTheWrongLogin()
        app.buttons[AccessibilityIdentifier.SignIn.submit].tap()

        let close = waitForElement(app.buttons[AccessibilityIdentifier.SignIn.failureClose], timeout: 20)

        try audit("sign-in failure")

        XCTAssertEqual(close.label, "Ok")
        waitForElement(app.staticTexts["Login Fehlgeschlagen"])
        XCTAssertTrue(failureHint("• ist die passende Bibliothek ausgewählt?").exists, "The failure screen has no hints")
        XCTAssertFalse(app.buttons[AccessibilityIdentifier.SignIn.failureResetPassword].exists,
                       "The failure screen offers a password reset for a library other than Bücherhallen Hamburg")
        assertNoDecorativeImages(["rectangle.and.pencil.and.ellipsis"])

        // Closing goes back to the form, which keeps the library and the credentials
        close.tap()
        waitFor(close, toMatch: NSPredicate(format: "exists == false"))
        XCTAssertTrue(app.buttons[AccessibilityIdentifier.SignIn.submit].isEnabled, "The sign in button is disabled after the failure")
    }

    /// A server error shows the error screen, with its title, its message and a labelled close button, and without its symbol.
    func testErrorScreen() throws {
        openTheSignInForm(.error)
        pickTheSignInLibraryAndEnterTheWrongLogin()
        app.buttons[AccessibilityIdentifier.SignIn.submit].tap()

        // The error screen's close button has the same identifier as the failure screen's
        let close = waitForElement(app.buttons[AccessibilityIdentifier.SignIn.failureClose], timeout: 20)

        try audit("sign-in error")

        XCTAssertEqual(close.label, "Ok")
        waitForElement(app.staticTexts["Hoppla"])
        waitForElement(app.staticTexts["Da ist etwas schief gelaufen."])
        assertNoDecorativeImages(["person.crop.circle.badge.exclamationmark"])

        close.tap()
        waitFor(close, toMatch: NSPredicate(format: "exists == false"))
    }

    /// While signing in, the sign in button keeps its label and says that it's in progress (A24).
    /// The sign-in stub takes `SignInStub.slowDelaySeconds` to sign in the demo account.
    func testSignInInProgressKeepsTheButtonsLabel() throws {
        openTheSignInForm(.slow)
        pickTheSignInLibrary()
        enter(username: demoUsername, password: demoPassword)

        let submit = app.buttons[AccessibilityIdentifier.SignIn.submit]
        submit.tap()

        // "Wird ausgeführt", the value of a `RoundedButton` while it loads
        waitFor(submit, toMatch: NSPredicate(format: "value == %@", "Wird ausgeführt"),
                timeout: TimeInterval(SignInStub.slowDelaySeconds))
        XCTAssertEqual(submit.label, "Anmelden")

        // *verify* that the audit finishes before the stub signs in, or the success screen is audited in part
        try audit("sign-in in progress")

        waitForElement(app.buttons[AccessibilityIdentifier.SignIn.startReading], timeout: TimeInterval(SignInStub.slowDelaySeconds + 15))
    }

    // MARK: DT, at an accessibility text size only

    /// The sign-in form's library button, fields and submit button can be hit after scrolling, and the library list can be
    /// scrolled to the sign-in library, which can be hit. Picking it is local, nothing is signed in.
    func testDynamicTypeSignInFormAndLibraryListCanBeHit() {
        openTheSignInForm()

        // The form's scroll view in the sheet, not the accounts list behind it
        let form = scrollContainer(containing: NSPredicate(format: "identifier == %@", AccessibilityIdentifier.SignIn.username))

        let library = app.buttons[AccessibilityIdentifier.SignIn.library]
        assertHittableAfterScrolling(library, in: form)
        assertHittableAfterScrolling(app.textFields[AccessibilityIdentifier.SignIn.username], in: form)
        assertHittableAfterScrolling(app.secureTextFields[AccessibilityIdentifier.SignIn.password], in: form)
        assertHittableAfterScrolling(app.buttons[AccessibilityIdentifier.SignIn.submit], in: form)

        // The library list, a sheet over the form
        scrollToElement(library, in: form)
        library.tap()
        waitForElement(app.buttons.matching(libraryRow).firstMatch)
        let libraries = scrollContainer(containing: libraryRow)

        let signInLibrary = app.buttons[AccessibilityIdentifier.Libraries.listItem(identifier: TestLibrary.hamburgUniversity)]
        assertHittableAfterScrolling(signInLibrary, in: libraries, maxSwipes: 20)

        signInLibrary.tap()
        waitFor(library, toMatch: NSPredicate(format: "label CONTAINS %@", TestLibrary.hamburgUniversitySubtitle))
    }

    /// The failure screen scrolls to its last hint, and its close and password reset buttons can be hit (A23).
    ///
    /// The password reset only shows for Bücherhallen Hamburg, which the sign-in can't pick. So the failure screen is opened
    /// from the editor of the inactive demo account, which is at Bücherhallen Hamburg: the editor signs in again with a wrong
    /// password, through the same validation and the same failure screen.
    func testDynamicTypeFailureScreenScrollsAndItsButtonsCanBeHit() {
        launch(seed: .demoInactive, environment: [UITestLaunchKey.signIn: UITestLaunch.SignInMode.failure.rawValue])
        app.tapTab(.accounts)
        // the header appears once the seed is saved
        waitForElement(app.buttons[AccessibilityIdentifier.Accounts.listItem], timeout: 20).tap()

        // The editor's password field has the title "Passwort". Any text added to the demo password makes it wrong.
        let password = app.secureTextFields["Passwort"]
        scrollToElement(password)
        waitForElement(password).tap()
        password.typeText(SignInStub.wrongPassword)

        // The toolbar's button signs in again once a value changed ("Nicht Angemeldet" before)
        let signInAgain = app.buttons.matching(NSPredicate(format: "label == %@ AND identifier != %@",
                                                           "Anmelden", AccessibilityIdentifier.SignIn.submit)).firstMatch
        waitForElement(signInAgain).tap()

        // The buttons are below the scrolling hints, in the bottom bar, so they can be hit without scrolling.
        let close = waitForElement(app.buttons[AccessibilityIdentifier.SignIn.failureClose], timeout: 20)
        let resetPassword = waitForElement(app.buttons[AccessibilityIdentifier.SignIn.failureResetPassword])
        XCTAssertTrue(close.isHittable, "The failure screen's close button can't be hit")
        XCTAssertTrue(resetPassword.isHittable, "The failure screen's password reset button can't be hit")
        XCTAssertEqual(resetPassword.label, "Password Zurücksetzen")

        // The failure screen's scroll view, not the editor's list behind it
        let firstHint = failureHint("• ist die passende Bibliothek ausgewählt?")
        waitForElement(firstHint)
        let hints = scrollContainer(containing: NSPredicate(format: "label BEGINSWITH %@", "• ist die passende Bibliothek ausgewählt?"))

        // The last hint is the one about the password reset
        assertHittableAfterScrolling(failureHint("• falls das Passwort nicht mehr bekannt ist"), in: hints)
        assertHittableAfterScrolling(firstHint, in: hints)
    }

    // MARK: Helpers

    /// Matches the rows of the library list
    private let libraryRow = NSPredicate(format: "identifier BEGINSWITH %@", AccessibilityIdentifier.Libraries.listItemPrefix)

    /// Launches without accounts, with a mode of the sign-in stub if given, and opens the empty sign-in form.
    ///
    /// - Returns: the username field
    @discardableResult
    private func openTheSignInForm(_ signInMode: UITestLaunch.SignInMode? = nil) -> XCUIElement {
        var environment = [String: String]()
        environment[UITestLaunchKey.signIn] = signInMode?.rawValue
        launch(seed: nil, environment: environment)

        app.tapTab(.accounts)
        waitForElement(app.buttons[AccessibilityIdentifier.Accounts.add]).tap()

        return waitForElement(app.textFields[AccessibilityIdentifier.SignIn.username])
    }

    /// Picks the Staats- und Universitätsbibliothek Hamburg in the library list, opening the list if it isn't open.
    /// The list is lazy, so it's scrolled until the library's row exists.
    private func pickTheSignInLibrary() {
        let library = app.buttons[AccessibilityIdentifier.SignIn.library]
        if !app.buttons.matching(libraryRow).firstMatch.exists {
            library.tap()
        }
        waitForElement(app.buttons.matching(libraryRow).firstMatch)

        let signInLibrary = app.buttons[AccessibilityIdentifier.Libraries.listItem(identifier: TestLibrary.hamburgUniversity)]
        let libraries = scrollContainer(containing: libraryRow)
        for _ in 0..<20 where !signInLibrary.exists {
            libraries.swipeUp()
        }
        scrollToElement(signInLibrary, in: libraries)
        signInLibrary.tap()

        waitFor(library, toMatch: NSPredicate(format: "label CONTAINS %@", TestLibrary.hamburgUniversitySubtitle))
    }

    /// Types the credentials into the form's fields and closes the keyboard
    private func enter(username: String, password: String) {
        let usernameField = app.textFields[AccessibilityIdentifier.SignIn.username]
        usernameField.tap()
        usernameField.typeText(username)

        let passwordField = app.secureTextFields[AccessibilityIdentifier.SignIn.password]
        passwordField.tap()
        passwordField.typeText(password)
        app.typeText(XCUIKeyboardKey.return.rawValue)
    }

    /// Picks the sign-in library and enters the sign-in stub's wrong login, which isn't the demo account
    private func pickTheSignInLibraryAndEnterTheWrongLogin() {
        pickTheSignInLibrary()
        enter(username: SignInStub.wrongUsername, password: SignInStub.wrongPassword)
    }

    /// A hint of the failure screen, by the start of its text
    private func failureHint(_ start: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", start)).firstMatch
    }

    /// The fields' labels are their titles, not only their placeholders (A27)
    private func assertFieldLabels(username: XCUIElement,
                                   password: XCUIElement,
                                   file: StaticString = #filePath,
                                   line: UInt = #line) {
        XCTAssertEqual(username.label, "Bücherhallen-Karten Nummer", file: file, line: line)
        XCTAssertEqual(password.label, "Passwort", file: file, line: line)
    }
}
