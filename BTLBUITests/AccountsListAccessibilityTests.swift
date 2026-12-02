//
//  AccountsListAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-A1: the accounts list with the seeded demo account, its five loans and its charge.
/// See `Documentation/Accessibility-UI-tests-plan.md`, "Accounts tab".
final class AccountsListAccessibilityTests: AccessibilityUITestCase {

    private var loansPage: LoansPage!

    override func setUp() {
        super.setUp()

        loansPage = app.navigateToAccountsSection()
        // the seeded demo account loads its loans after launch
        waitForElement(loansPage.loanRow(barcode: DemoLoan.process.barcode), timeout: 20)
    }

    // MARK: U, audits

    func testAudit() throws {
        try audit("accounts list at the top")

        scrollToElement(app.descendants(matching: .any)[AccessibilityIdentifier.Accounts.chargesSum])
        try audit("accounts list at the charges")
    }

    // MARK: VO

    /// The header is a button with the account's name, its number of loans and its library, and not the avatar's asset name (A2, A5, A6).
    func testAccountHeaderIsOneLabelledButton() {
        let header = waitForElement(app.buttons[AccessibilityIdentifier.Accounts.listItem])

        // "Demo • demo, 5 Entleihungen, Bücherhallen Hamburg", the name comes from the seed
        XCTAssertTrue(header.label.contains(AccessibilityUITestCase.seededAccountName), "The header's label \"\(header.label)\" has no account name")
        XCTAssertTrue(header.label.contains("5 Entleihungen"), "The header's label \"\(header.label)\" has no number of loans")
        XCTAssertTrue(header.label.contains(TestLibrary.hamburgPublicName), "The header's label \"\(header.label)\" has no library")
        XCTAssertFalse(header.label.contains("avatar-"), "The header's label \"\(header.label)\" reads the avatar's asset name")
    }

    /// Each loan row is one button whose label has the title and the due status (A1).
    ///
    /// The row's parts can't be checked to be missing as separate static texts: inside a SwiftUI button they may still
    /// show up as the button's children in XCUITest (*verify*). The label with both parts shows that they're read together.
    func testLoanRowsReadTitleAndDueStatus() {
        for loan in DemoLoan.allCases {
            let row = loansPage.loanRow(barcode: loan.barcode)
            scrollToElement(row)

            XCTAssertTrue(row.exists, "There's no row for \(loan.title)")
            XCTAssertTrue(row.label.contains(loan.title), "The row's label \"\(row.label)\" has no title \(loan.title)")
            XCTAssertTrue(row.label.contains(loan.dueStatus), "The row's label \"\(row.label)\" has no due status \(loan.dueStatus)")
        }
    }

    /// T-A4: each loan row is one element, a button, which carries the row's actions (renew, add or remove a bookmark).
    /// XCUITest can't trigger accessibility custom actions, so the actions themselves stay on the manual checklist.
    func testLoanRowsAreOneButtonEach() {
        for loan in DemoLoan.allCases {
            let identifier = AccessibilityIdentifier.Accounts.loanRow(barcode: loan.barcode)
            let elements = app.descendants(matching: .any).matching(identifier: identifier)
            scrollToElement(elements.firstMatch)

            XCTAssertEqual(elements.count, 1, "\(elements.count) elements have the identifier of the row of \(loan.title)")
            XCTAssertEqual(elements.firstMatch.elementType, .button, "The row of \(loan.title) isn't a button")
        }
    }

    /// The charge row reads its reason and amount as one element, so does the sum (A7).
    func testChargeRowAndSumAreSingleElements() {
        let chargeRow = app.descendants(matching: .any)[AccessibilityIdentifier.Accounts.chargeRow]
        let sum = app.descendants(matching: .any)[AccessibilityIdentifier.Accounts.chargesSum]
        scrollToElement(sum)

        // "Säumnisgebühr, 1,50 €" with a no-break space before the euro sign, so the amount's parts are checked separately
        waitForElement(chargeRow)
        XCTAssertTrue(chargeRow.label.hasPrefix("Säumnisgebühr"), "The charge row's label \"\(chargeRow.label)\" has no reason")
        XCTAssertTrue(chargeRow.label.contains("1,50") && chargeRow.label.contains("€"),
                      "The charge row's label \"\(chargeRow.label)\" has no amount in euros")
        XCTAssertFalse(app.staticTexts["Säumnisgebühr"].exists, "The charge's reason is a separate static text")

        waitForElement(sum)
        XCTAssertTrue(sum.label.hasPrefix("Summe"), "The sum's label \"\(sum.label)\" doesn't say that it's the sum")
        XCTAssertTrue(sum.label.contains("1,50") && sum.label.contains("€"), "The sum's label \"\(sum.label)\" has no amount in euros")
        XCTAssertFalse(app.staticTexts["Summe"].exists, "\"Summe\" is a separate static text")
    }

    /// The symbols next to the dates and libraries, the chevron and the avatar are decoration (A4, A10).
    func testNoDecorativeImages() {
        assertNoDecorativeImages(["calendar", "building.columns", "tray.fill", "chevron.right", "avatar-cat"])
    }

    /// The header comes before its loans in the accessibility tree, a rough check of the reading order.
    /// Only the buttons are compared: the header and the loan rows are buttons, in the order of `descendants(matching: .any)`.
    func testHeaderComesBeforeItsLoans() {
        let identifiers = app.buttons.allElementsBoundByIndex.map { $0.identifier }

        let headerIndex = identifiers.firstIndex(of: AccessibilityIdentifier.Accounts.listItem)
        let firstLoanIndex = identifiers.firstIndex { $0.hasPrefix(AccessibilityIdentifier.Accounts.loanRowPrefix) }

        XCTAssertNotNil(headerIndex, "There's no account header")
        XCTAssertNotNil(firstLoanIndex, "There's no loan row")
        if let headerIndex = headerIndex, let firstLoanIndex = firstLoanIndex {
            XCTAssertLessThan(headerIndex, firstLoanIndex, "The account header comes after its loans")
        }
    }

    // MARK: DT, at an accessibility text size only

    // The `.textClipped` and `.dynamicType` audits run with `testAudit` in every configuration, Accessibility XXXL included.
    // The charge row and the sum stack their reason and amount at accessibility sizes (A7), but each is one combined element,
    // so the stacking can't be measured by frames. The audits and the checks below cover them.

    /// Every loan row, the account header and the charges sum can be hit after scrolling.
    func testDynamicTypeRowsCanBeHit() {
        assertHittableAfterScrolling(app.buttons[AccessibilityIdentifier.Accounts.listItem])

        for loan in DemoLoan.allCases {
            assertHittableAfterScrolling(loansPage.loanRow(barcode: loan.barcode))
        }

        assertHittableAfterScrolling(app.descendants(matching: .any)[AccessibilityIdentifier.Accounts.chargeRow])
        assertHittableAfterScrolling(app.descendants(matching: .any)[AccessibilityIdentifier.Accounts.chargesSum])
    }
}
