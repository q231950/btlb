//
//  LoanDetailAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-A3: the detail of a demo loan, renewable, locked by a preorder and not renewable, and the renewal flow.
/// See `Documentation/Accessibility-UI-tests-plan.md`, "Accounts tab".
final class LoanDetailAccessibilityTests: AccessibilityUITestCase {

    // MARK: U, audits

    func testAuditOfARenewableLoan() throws {
        _ = openDetail(of: .process)

        try audit("loan detail of a renewable loan")
    }

    func testAuditOfALoanLockedByAPreorder() throws {
        _ = openDetail(of: .schimmelreiter)

        try audit("loan detail of a loan locked by a preorder")
    }

    // MARK: VO

    /// The title is read without the " - " between title and author (A17).
    ///
    /// The demo loans are stored without an author (`UpdateAccountUsecase` doesn't store one), so the title reads
    /// "Der Process" alone, where it would read "Der Process, Franz Kafka" with an author.
    func testTitleIsReadWithoutADash() {
        _ = openDetail(of: .process)

        let title = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", DemoLoan.process.title)).firstMatch
        waitForElement(title)

        let dashed = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", " - "))
        XCTAssertEqual(dashed.count, 0, "An element is read with \" - \": \(dashed.firstMatch.label)")
    }

    /// Each key and value pair is one element, for example "Verfasser, Franz Kafka" (A15). There's no "n\a" (A22).
    func testPairsAreSingleElements() {
        let loan = DemoLoan.process
        _ = openDetail(of: loan)

        assertSingleElement(label: "Verfasser, \(loan.author)", parts: ["Verfasser", loan.author])
        assertSingleElement(label: "Strichcode, \(loan.barcode)", parts: ["Strichcode", loan.barcode])
        assertSingleElement(label: "Verlängerungen, 0", parts: ["Verlängerungen"])
        assertSingleElement(label: "Vormerkungen, Niemand hat diese Entleihung vorgemerkt.",
                            parts: ["Vormerkungen", "Niemand hat diese Entleihung vorgemerkt."])
        // "Signatur" is in the loan twice, as its shelf mark and as one of its infos, so it isn't checked for a single element.

        // The due date is relative to the day of the seed, the date's format isn't checked.
        let dueDate = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label BEGINSWITH %@ AND label ENDSWITH %@", "Entliehen bis, ", ", \(loan.dueStatus)"))
        XCTAssertEqual(dueDate.count, 1, "The due date, its key and its status aren't one element")
        XCTAssertFalse(app.staticTexts["Entliehen bis"].exists, "\"Entliehen bis\" is a separate static text")
        XCTAssertFalse(app.staticTexts[loan.dueStatus].exists, "\"\(loan.dueStatus)\" is a separate static text")

        let notAvailable = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", "n\\a"))
        XCTAssertEqual(notAvailable.count, 0, "An element reads \"n\\a\"")
    }

    func testPreorderIsReadWithItsKey() {
        _ = openDetail(of: .schimmelreiter)

        assertSingleElement(label: "Vormerkungen, Diese Entleihung ist vorgemerkt!",
                            parts: ["Vormerkungen", "Diese Entleihung ist vorgemerkt!"])
    }

    /// The bookmark is a toggle with the label "Lesezeichen", which stays when its selected state flips (A20).
    func testBookmarkIsAToggleWithAStableLabel() {
        _ = openDetail(of: .process)

        // A button with the toggle trait, `.button` or `.toggle` in XCUITest (*verify* which), so it's found by identifier only.
        let bookmark = waitForElement(app.descendants(matching: .any)
            .matching(identifier: AccessibilityIdentifier.Detail.bookmark)
            .firstMatch)

        XCTAssertEqual(bookmark.label, "Lesezeichen")
        XCTAssertTrue([XCUIElement.ElementType.button, .toggle].contains(bookmark.elementType),
                      "The bookmark is a \(bookmark.elementType.rawValue), not a button or toggle")
        XCTAssertFalse(bookmark.isSelected, "The loan is bookmarked before the tap")

        bookmark.tap()
        waitFor(bookmark, toMatch: NSPredicate(format: "isSelected == true"))
        XCTAssertEqual(bookmark.label, "Lesezeichen", "The bookmark's label changes with its state")

        bookmark.tap()
        waitFor(bookmark, toMatch: NSPredicate(format: "isSelected == false"))
        XCTAssertEqual(bookmark.label, "Lesezeichen", "The bookmark's label changes with its state")
    }

    /// The renew button says whether the loan can be renewed and is disabled if it can't (A13).
    func testRenewButtonOfARenewableLoan() {
        let loanPage = openDetail(of: .process)

        let renewButton = waitForElement(loanPage.renewButton)
        XCTAssertEqual(renewButton.label, "verlängern")
        XCTAssertTrue(renewButton.isEnabled, "The renew button of a renewable loan is disabled")
    }

    func testRenewButtonOfALoanThatCantBeRenewed() {
        let loanPage = openDetail(of: .faust)

        let renewButton = waitForElement(loanPage.renewButton)
        XCTAssertEqual(renewButton.label, "nicht verlängerbar")
        XCTAssertFalse(renewButton.isEnabled, "The renew button of a loan that can't be renewed is enabled")
    }

    func testRenewButtonOfALoanLockedByAPreorder() {
        let loanPage = openDetail(of: .schimmelreiter)

        let renewButton = waitForElement(loanPage.renewButton)
        XCTAssertEqual(renewButton.label, "nicht verlängerbar")
        XCTAssertFalse(renewButton.isEnabled, "The renew button of a loan locked by a preorder is enabled")
    }

    /// The notification symbol is decoration, its text says it (A21).
    func testNoDecorativeImages() {
        _ = openDetail(of: .process)

        assertNoDecorativeImages(["clock.badge"])
    }

    // MARK: Renewal flow

    /// Renewing asks for a confirmation, then the renew button keeps its identifier and says "verlängert".
    /// The demo account reaches no server. The announcement is covered by the `LoanViewModel` unit tests.
    func testRenewal() {
        let loanPage = openDetail(of: .process)
        waitForElement(loanPage.renewButton)

        loanPage.renew()
        loanPage.confirmRenewal()

        waitFor(loanPage.renewButton, toMatch: NSPredicate(format: "label == %@", "verlängert"))
        // The value only says something when the renewal failed.
        XCTAssertNotEqual(loanPage.renewButton.value as? String, "Verlängerung fehlgeschlagen")
    }

    // MARK: Spike V1, Voice Control names

    /// SPIKE, not a check: attaches the snapshot of the renew button, whose Voice Control name is "Verlängern" while its
    /// label is "verlängern", to find out whether XCUITest sees `accessibilityInputLabels` (V1). Look for "Verlängern" or
    /// an input label key in the attachment "renew button snapshot".
    ///
    /// Skipped unless the test runner's environment has `A11Y_V1_SPIKE=YES`, for example added to the test plan's default
    /// environment variables for one run. Remove it once V1 is decided.
    func testSpikeV1RenewButtonSnapshot() throws {
        try XCTSkipUnless(ProcessInfo.processInfo.environment["A11Y_V1_SPIKE"] == "YES",
                          "The V1 spike only runs with A11Y_V1_SPIKE=YES")

        let loanPage = openDetail(of: .process)
        let snapshot = try loanPage.renewButton.snapshot()

        let attachment = XCTAttachment(string: "\(snapshot.dictionaryRepresentation)")
        attachment.name = "renew button snapshot"
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    // MARK: DT, at an accessibility text size only

    /// The toolbar buttons and every key and value pair can be hit, the pairs after scrolling the detail.
    func testDynamicTypeToolbarAndPairsCanBeHit() {
        let loan = DemoLoan.process
        let loanPage = openDetail(of: loan)

        // The toolbar doesn't scroll, the buttons can be hit right away.
        let bookmark = app.descendants(matching: .any).matching(identifier: AccessibilityIdentifier.Detail.bookmark).firstMatch
        XCTAssertTrue(waitForElement(bookmark).isHittable, "The bookmark button can't be hit")
        XCTAssertTrue(loanPage.renewButton.isHittable, "The renew button can't be hit")

        // The detail's scroll view, not the accounts list behind it
        let pairs = ["Verfasser, \(loan.author)", "Strichcode, \(loan.barcode)", "Verlängerungen, 0",
                     "Vormerkungen, Niemand hat diese Entleihung vorgemerkt."]
        let detail = scrollContainer(containing: NSPredicate(format: "label == %@", pairs[1]))

        let dueDate = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Entliehen bis, ")).firstMatch
        assertHittableAfterScrolling(dueDate, in: detail)

        for pair in pairs {
            let element = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", pair)).firstMatch
            assertHittableAfterScrolling(element, in: detail)
        }
    }

    // MARK: Helpers

    /// Opens the detail of a demo loan from the accounts list
    private func openDetail(of loan: DemoLoan) -> LoanPage {
        let loansPage = app.navigateToAccountsSection()
        let row = loansPage.loanRow(barcode: loan.barcode)
        // the seeded demo account loads its loans after launch
        waitForElement(row, timeout: 20)
        scrollToElement(row)

        let loanPage = loansPage.selectLoan(barcode: loan.barcode)
        waitForElement(loanPage.renewButton)

        return loanPage
    }
}
