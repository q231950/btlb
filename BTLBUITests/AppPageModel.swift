//
//  AppPageModel.swift
//  BTLBUITests
//
//  Created by Martin Kim Dung-Pham on 20.03.20.
//  Copyright © 2020 neoneon. All rights reserved.
//

import XCTest

import AccessibilityIdentifiers

protocol PageModel {
    init(app: XCUIApplication)

    var app: XCUIApplication { get }
}

struct LoansPage: PageModel {
    var app: XCUIApplication


    init(app: XCUIApplication) {
        self.app = app
    }

    /// Shows the a loan's actions, performs a handler while the actions are on display and dismisses them again.
    ///
    /// - Parameters:
    ///   - loanTitle: The title of the loan to show the actions for
    ///   - actionsOnDisplayHandler: An optional handler to be executed while the actions are shown
    func showAndHideCellActions(loanTitle: String, actionsOnDisplayHandler: (() -> Void)?) {
        showCellActions(loanTitle: loanTitle)

        actionsOnDisplayHandler?()

        hideCellActions(loanTitle: loanTitle)
    }

    func showCellActions(loanTitle: String) {
        app.tables.staticTexts[loanTitle].swipeLeft()
    }

    private func hideCellActions(loanTitle: String) {
        app.tables.staticTexts[loanTitle].tap()

        let exp = XCTestExpectation(description: "wait for 1 seconds")
        XCTWaiter().wait(for: [exp], timeout: 1)
    }

    /// Selects a loan and navigates to the Loan Detail View
    /// - Parameter title: The title of the loan to select
    func selectLoan(title: String) -> LoanPage {
        app.staticTexts[title].tap()

        return LoanPage(app: app)
    }
}

struct LoanAction {
    static func bookmark(action: (LoanAction) -> Void) {
        action(LoanAction("Lesezeichen setzen"))
    }

    static func renew(action: (LoanAction) -> Void) {
        action(LoanAction("Entleihung verlängern"))
    }

    static func cancel(action: (LoanAction) -> Void) {
        action(LoanAction("Abbrechen"))
    }

    func perform(on sheet: XCUIElement) {
        sheet.buttons[buttonTitle].tap()
    }

    private let buttonTitle: String

    private init(_ buttonTitle: String) {
        self.buttonTitle = buttonTitle
    }
}

struct LoanActions {
    let sheet: XCUIElement

    var bookmark: () -> Void
    {
        {
            LoanAction.bookmark() { (action) in
                action.perform(on: self.sheet)
            }
        }
    }

    var renew: () -> Void
    {
        {
            LoanAction.renew() { (action) in
                action.perform(on: self.sheet)
            }
        }
    }

}

struct LoanPage: PageModel {
    var app: XCUIApplication
    init(app: XCUIApplication) {
        self.app = app
    }

    /// The renew button, which keeps its identifier while its label changes to "verlängert" or the not renewable label
    var renewButton: XCUIElement {
        app.navigationBars.buttons[AccessibilityIdentifier.LoanDetail.renew]
    }

    func renew() {
        renewButton.tap()
    }

    func bookmark() {
        app.navigationBars.buttons[AccessibilityIdentifier.Detail.bookmark].tap()
    }

    func removeBookmark() {
        app.navigationBars.buttons[AccessibilityIdentifier.Detail.bookmark].tap()
    }

    func tapDone() {
        // The detail has its own done button from iOS 26 on. Before, the done button comes from outside the detail
        // and has no identifier.
        let doneButton = app.navigationBars.buttons[AccessibilityIdentifier.LoanDetail.done]
        if doneButton.exists {
            doneButton.tap()
        } else {
            app.navigationBars.buttons["Fertig"].tap()
        }
    }

    func editLoan(editSheetActions: (LoanActions) -> Void) {
        let sheet = openEditSheet()

        editSheetActions(LoanActions(sheet: sheet))
    }

    private func openEditSheet() -> XCUIElement {
        app.navigationBars["Entleihung"].buttons["Bearbeiten"].tap()

        return app.sheets["Aktionen"]
    }
}

/// The tabs of the app, by their German titles.
///
/// SwiftUI's `Tab` takes no accessibility identifier, so the tab bar buttons are found by their titles, in this one place.
/// The UI tests run in German only.
enum TabBar: String {
    case accounts = "Konten"
    case bookmarks = "Lesezeichen"
    case search = "Suche"
    case more = "Mehr"
}

/// The identifiers of the libraries the UI tests use, as in the app's list of libraries
enum TestLibrary {
    /// Bücherhallen Hamburg
    static let hamburgPublic = "HAMBURGPUBLIC"
}

extension XCUIApplication {

    func navigateToAccountsSection() -> LoansPage {
        tapTab(.accounts)

        return LoansPage(app: self)
    }

    /// Selects a tab in the tab bar
    func tapTab(_ tab: TabBar) {
        tabBars.buttons[tab.rawValue].tap()
    }

    /// Adds an account in the accounts tab and continues to the list once signed in.
    ///
    /// - Parameters:
    ///   - libraryIdentifier: the identifier of the library to sign in to, for example ``TestLibrary/hamburgPublic``
    func signIn(login: String, password: String, libraryIdentifier: String) {
        _ = navigateToAccountsSection()

        buttons[AccessibilityIdentifier.Accounts.add].tap()

        buttons[AccessibilityIdentifier.SignIn.library].tap()
        let libraryItem = buttons[AccessibilityIdentifier.Libraries.listItem(identifier: libraryIdentifier)]
        if libraryItem.waitForExistence(timeout: 2) {
            libraryItem.tap()
        } else {
            swipeUp()
            libraryItem.tap()
        }
        textFields[AccessibilityIdentifier.SignIn.username].tap()
        typeText(login)
        secureTextFields[AccessibilityIdentifier.SignIn.password].tap()
        typeText(password)
        typeText(XCUIKeyboardKey.return.rawValue)
        buttons[AccessibilityIdentifier.SignIn.submit].tap()

        let continueButton = buttons[AccessibilityIdentifier.SignIn.startReading]
        _ = continueButton.waitForExistence(timeout: 10)
        continueButton.tap()
    }

    /// Deletes every account in the accounts tab.
    func deleteAllAccounts() {
        _ = navigateToAccountsSection()

        let accounts = buttons.matching(identifier: AccessibilityIdentifier.Accounts.listItem)
        var count = accounts.count
        while count > 0 {
            let account = accounts.element(boundBy: 0)
            account.tap()
            buttons[AccessibilityIdentifier.AccountEdit.delete].tap()
            // the confirmation dialog's button, which has no identifier of its own
            buttons["Löschen"].tap()

            count -= 1
        }
    }
}
