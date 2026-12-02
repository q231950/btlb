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

    /// The row of a loan, which keeps its identifier while its label says the title and the due status
    /// - Parameter barcode: the loan's barcode, for example ``DemoLoan/process``'s `DEMO-0001`
    func loanRow(barcode: String) -> XCUIElement {
        app.buttons[AccessibilityIdentifier.Accounts.loanRow(barcode: barcode)]
    }

    /// Selects a loan by its row's identifier and navigates to the Loan Detail View
    /// - Parameter barcode: the barcode of the loan to select
    func selectLoan(barcode: String) -> LoanPage {
        loanRow(barcode: barcode).tap()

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

    /// Taps the renew button, which asks for a confirmation first, see ``confirmRenewal()``.
    func renew() {
        renewButton.tap()
    }

    /// Confirms the renewal in the dialog that ``renew()`` opens ("Verlängern"), which renews the loan.
    ///
    /// The dialog's button has no identifier of its own. The renew button has the label "verlängern" and the
    /// Voice Control name "Verlängern", so it's left out by its identifier.
    func confirmRenewal() {
        let confirmButton = app.buttons
            .matching(NSPredicate(format: "label == %@ AND identifier != %@", "Verlängern", AccessibilityIdentifier.LoanDetail.renew))
            .firstMatch
        _ = confirmButton.waitForExistence(timeout: 5)
        confirmButton.tap()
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

/// The search tab. The accessibility tests search the made-up results of the search stub (`UITestLaunch.SearchStub`).
struct SearchPage: PageModel {
    var app: XCUIApplication

    init(app: XCUIApplication) {
        self.app = app
    }

    /// The search field, in the search tab at the bottom of the screen from iOS 26 on
    var searchField: XCUIElement {
        app.searchFields.firstMatch
    }

    /// The button that opens the selection of the catalogue to search
    var catalogueButton: XCUIElement {
        app.buttons[AccessibilityIdentifier.Search.catalogue]
    }

    /// The previous searches, each one element with the term, the number of hits and the day
    var historyItems: XCUIElementQuery {
        app.descendants(matching: .any).matching(identifier: AccessibilityIdentifier.Search.historyItem)
    }

    /// The rows of the results
    var resultRows: XCUIElementQuery {
        app.buttons.matching(identifier: AccessibilityIdentifier.Search.resultsItem)
    }

    /// The row of a result, by its title. "Erfundenes Buch 1" doesn't match "Erfundenes Buch 10".
    func resultRow(title: String) -> XCUIElement {
        app.buttons
            .matching(NSPredicate(format: "identifier == %@ AND (label == %@ OR label BEGINSWITH %@)",
                                  AccessibilityIdentifier.Search.resultsItem, title, "\(title), "))
            .firstMatch
    }

    /// Selects the catalogue to search, for example ``TestLibrary/hamburgUniversity``
    func selectCatalogue(libraryIdentifier: String) {
        catalogueButton.tap()

        let libraryItem = app.buttons[AccessibilityIdentifier.Libraries.listItem(identifier: libraryIdentifier)]
        if libraryItem.waitForExistence(timeout: 5) == false {
            app.swipeUp()
        }
        libraryItem.tap()
    }

    /// Types the term into the search field and searches
    func search(for term: String) {
        _ = searchField.waitForExistence(timeout: 5)
        searchField.tap()
        searchField.typeText(term)
        app.typeText(XCUIKeyboardKey.return.rawValue)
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

/// The libraries the UI tests use, as in the app's list of libraries (`LibraryList` in the paper package)
enum TestLibrary {
    /// Bücherhallen Hamburg, the library of the seeded demo account. The list of libraries disables it for signing in
    /// and for search, so the sign-in and the search's catalogue selection show it dimmed, and it can't be picked there.
    static let hamburgPublic = "HAMBURGPUBLIC"

    /// The name of Bücherhallen Hamburg in the list of libraries, which the account header and the library button show
    static let hamburgPublicName = "Hamburg"

    /// The subtitle of Bücherhallen Hamburg in the list of libraries
    static let hamburgPublicSubtitle = "Stiftung Hamburger Öffentliche Bücherhallen"

    /// The Staats- und Universitätsbibliothek Hamburg, enabled for signing in and for search. The tests that sign in
    /// through the UI pick it: the demo account signs in at any library without reaching it.
    static let hamburgUniversity = "HAMBURG"

    /// The subtitle of the Staats- und Universitätsbibliothek Hamburg in the list of libraries. Its name is "Hamburg" too.
    static let hamburgUniversitySubtitle = "Staats und Universitätsbibliothek Hamburg"

    /// The Staatsbibliothek zu Berlin, the search's catalogue until another one is picked
    static let berlin = "BERLIN"
}

/// The loans of the demo account (`DemoAccount.swift` in LibraryCore), with what the accounts list says about them in German.
///
/// The due dates are relative to the day the account is seeded, so the due status is fixed, the date isn't.
enum DemoLoan: CaseIterable {
    /// Due in 2 days, renewable
    case process
    /// Due in 9 days, renewable
    case effiBriest
    /// Due today, not renewable
    case faust
    /// Due in 21 days, locked by a preorder, not renewable
    case schimmelreiter
    /// 3 days overdue, not renewable
    case maerchen

    var title: String {
        switch self {
        case .process: return "Der Process"
        case .effiBriest: return "Effi Briest"
        case .faust: return "Faust. Der Tragödie erster Teil"
        case .schimmelreiter: return "Der Schimmelreiter"
        case .maerchen: return "Kinder- und Hausmärchen"
        }
    }

    var author: String {
        switch self {
        case .process: return "Franz Kafka"
        case .effiBriest: return "Theodor Fontane"
        case .faust: return "Johann Wolfgang von Goethe"
        case .schimmelreiter: return "Theodor Storm"
        case .maerchen: return "Jacob Grimm, Wilhelm Grimm"
        }
    }

    /// The barcode, `DemoAccount.barcodePrefix` and the loan's number
    var barcode: String {
        switch self {
        case .process: return "DEMO-0001"
        case .effiBriest: return "DEMO-0002"
        case .faust: return "DEMO-0003"
        case .schimmelreiter: return "DEMO-0004"
        case .maerchen: return "DEMO-0005"
        }
    }

    /// The due status below the due date (`DueStatus`, the Loans catalog)
    var dueStatus: String {
        switch self {
        case .process: return "Fällig in 2 Tagen"
        case .effiBriest: return "Fällig in 9 Tagen"
        case .faust: return "Heute fällig"
        case .schimmelreiter: return "Fällig in 21 Tagen"
        case .maerchen: return "3 Tage überfällig"
        }
    }

    var canRenew: Bool {
        switch self {
        case .process, .effiBriest: return true
        case .faust, .schimmelreiter, .maerchen: return false
        }
    }
}

extension XCUIApplication {

    func navigateToAccountsSection() -> LoansPage {
        tapTab(.accounts)

        return LoansPage(app: self)
    }

    func navigateToSearchSection() -> SearchPage {
        tapTab(.search)

        return SearchPage(app: self)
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
