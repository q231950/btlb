//
//  AppPageModel.swift
//  BTLBUITests
//
//  Created by Martin Kim Dung-Pham on 20.03.20.
//  Copyright © 2020 neoneon. All rights reserved.
//

import XCTest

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

    func renew() {
        app.navigationBars.buttons["verlängern"].tap()
    }

    func bookmark() {
        // The bookmark button is a toggle with the stable label "Lesezeichen", so it is found by its identifier.
        app.navigationBars.buttons["bookmark/unbookmark"].tap()
    }

    func removeBookmark() {
        app.navigationBars.buttons["bookmark/unbookmark"].tap()
    }

    func tapDone() {
        app.navigationBars.buttons["Fertig"].tap()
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

enum Section: String {
    case accounts = "Konten"
}

extension XCUIApplication {

    func navigateToAccountsSection() -> LoansPage {
        tapTabBarItem(section: .accounts)

        return LoansPage(app: self)
    }

    private func tapTabBarItem(section: Section) {
        tabBars.buttons[section.rawValue].tap()
    }

    /// Adds an account in the accounts tab and continues to the list once signed in.
    func signIn(login: String, password: String, library: String) {
        _ = navigateToAccountsSection()

        buttons["Konto hinzufügen"].tap()

        buttons["Bibliothek Auswählen"].tap()
        let libraryItem = buttons[library]
        if libraryItem.waitForExistence(timeout: 2) {
            libraryItem.tap()
        } else {
            swipeUp()
            libraryItem.tap()
        }
        textFields["Bücherhallen-Karten Nummer"].tap()
        typeText(login)
        secureTextFields["Passwort"].tap()
        typeText(password)
        typeText(XCUIKeyboardKey.return.rawValue)
        buttons["Anmelden"].tap()

        let continueButton = buttons["Loslesen"]
        _ = continueButton.waitForExistence(timeout: 10)
        continueButton.tap()
    }

    /// Deletes every account in the accounts tab.
    func deleteAllAccounts() {
        _ = navigateToAccountsSection()

        let accounts = buttons.matching(identifier: "account item")
        var count = accounts.count
        while count > 0 {
            let account = accounts.element(boundBy: 0)
            account.tap()
            buttons["Konto Löschen"].tap()
            buttons["Löschen"].tap()

            count -= 1
        }
    }
}
