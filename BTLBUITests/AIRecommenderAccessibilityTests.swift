//
//  AIRecommenderAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 02.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-B2: the AI recommender, with the recommender stub (F12): the selection of bookmarks, the recommendations, the info sheet
/// and the error. The bookmarks are two loans of the seeded demo account, bookmarked in their details.
/// Nothing reaches the recommender server. See `Documentation/Accessibility-UI-tests-plan.md`, "Bookmarks tab".
final class AIRecommenderAccessibilityTests: AccessibilityUITestCase {

    /// The tests launch with the recommender stub's mode they need, or without the stub
    override var launchesOnSetUp: Bool { false }

    /// The loans that are bookmarked, to select for recommendations
    private let bookmarkedLoans: [DemoLoan] = [.process, .effiBriest]

    // MARK: U, audits

    func testAuditOfTheBookmarkSelection() throws {
        openTheBookmarkSelection(.stub)

        try audit("recommender bookmark selection")
    }

    func testAuditOfTheRecommendations() throws {
        openTheBookmarkSelection(.stub)
        showTheRecommendations()

        try audit("recommendations")
    }

    func testAuditOfTheInfo() throws {
        openTheBookmarkSelection(.stub)
        openTheInfo()

        try audit("recommender info")
    }

    func testAuditOfTheError() throws {
        openTheBookmarkSelection(.failure)
        generateButton.tap()
        waitForElement(errorText, timeout: 20)

        try audit("recommender error")
    }

    // MARK: VO

    /// The recommender button and its info button are labelled, they are icon-only (B1, B3).
    func testButtonsAreLabelled() {
        launchWithBookmarks(.stub)

        let recommender = waitForElement(app.buttons[AccessibilityIdentifier.Bookmarks.recommender])
        XCTAssertEqual(recommender.label, "Buchempfehlungen")

        recommender.tap()
        let info = waitForElement(app.buttons[AccessibilityIdentifier.Bookmarks.recommenderInfo])
        XCTAssertEqual(info.label, "Über die Empfehlungen")
        assertNoDecorativeImages(["sparkles", "info.circle"])
    }

    /// The bookmarks to select are buttons that report their selection, without the circle symbols (B2). The generate button
    /// is disabled until a bookmark is selected.
    func testSelectableBookmarksReportTheirSelection() {
        openTheBookmarkSelection(.stub)

        let process = selectionRow(.process)
        let effiBriest = selectionRow(.effiBriest)
        XCTAssertFalse(process.isSelected, "A bookmark is selected before a tap")
        XCTAssertFalse(effiBriest.isSelected, "A bookmark is selected before a tap")
        XCTAssertFalse(generateButton.isEnabled, "The generate button is enabled without a selection")

        process.tap()
        waitFor(process, toMatch: NSPredicate(format: "isSelected == true"))
        XCTAssertFalse(effiBriest.isSelected, "A bookmark that wasn't tapped is selected")
        XCTAssertTrue(generateButton.isEnabled, "The generate button is disabled with a selection")
        assertNoDecorativeImages(["checkmark.circle", "circle"])

        process.tap()
        waitFor(process, toMatch: NSPredicate(format: "isSelected == false"))
    }

    /// Each recommendation is one button that reads its title and author, without the magnifying glass symbol (B4).
    func testRecommendationsReadTitleAndAuthorTogether() {
        openTheBookmarkSelection(.stub)
        showTheRecommendations()

        let recommendations = recommendationsList
        for book in RecommenderStub.recommendations {
            let row = recommendationRow(book)
            scrollToElement(row, in: recommendations)

            XCTAssertTrue(row.exists, "There's no recommendation \(book.title)")
            XCTAssertTrue(row.label.contains(book.author), "The recommendation's label \"\(row.label)\" has no author \(book.author)")
        }

        assertNoDecorativeImages(["text.page.badge.magnifyingglass"])
    }

    /// The error is read as a German text, without the warning symbol.
    func testErrorIsReadAsText() {
        openTheBookmarkSelection(.failure)
        generateButton.tap()

        waitForElement(errorText, timeout: 20)
        assertNoDecorativeImages(["exclamationmark.triangle"])
    }

    /// Without the stub, the recommender isn't offered in the simulator, although the setting is on by default:
    /// `NeoneonRecommender.isAvailable` needs App Attest (`BookmarkListView`).
    func testRecommenderIsMissingWithoutTheStub() {
        launch(seed: nil)
        app.tapTab(.bookmarks)
        waitForElement(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Hier erscheinen deine Lesezeichen")).firstMatch)

        // The list decides once, when it appears, so a short wait is enough.
        XCTAssertFalse(app.buttons[AccessibilityIdentifier.Bookmarks.recommender].waitForExistence(timeout: 3),
                       "The recommender is offered without App Attest")
    }

    // MARK: DT, at an accessibility text size only

    /// The info sheet scrolls to the end of its description, and its feedback button can be hit (B7).
    /// The sheet has no close button, it's closed by swiping it down.
    func testDynamicTypeInfoSheetScrollsAndItsButtonCanBeHit() {
        openTheBookmarkSelection(.stub)
        openTheInfo()

        // In the bottom bar, below the scrolling description
        XCTAssertTrue(waitForElement(app.buttons["Feedback"]).isHittable, "The info's feedback button can't be hit")

        let description = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Die KI-Buchempfehlung verwendet")).firstMatch
        waitForElement(description)
        // The info's scroll view, not the selection's list behind it
        let info = scrollContainer(containing: NSPredicate(format: "label BEGINSWITH %@", "Die KI-Buchempfehlung verwendet"))

        scrollToElement(description, in: info)
        XCTAssertTrue(description.isHittable, "The info's description can't be scrolled to")
        info.swipeUp()
        info.swipeUp()
        XCTAssertTrue(app.buttons["Feedback"].isHittable, "The info's feedback button can't be hit after scrolling to the end")
    }

    /// The bookmarks to select, the generate button and the recommendations can be hit after scrolling.
    func testDynamicTypeSelectionAndRecommendationRowsCanBeHit() {
        openTheBookmarkSelection(.stub)

        let selection = selectionList
        for loan in bookmarkedLoans {
            assertHittableAfterScrolling(selectionRow(loan), in: selection)
        }

        selectionRow(.process).tap()
        // Floats above the list, so it can be hit without scrolling
        XCTAssertTrue(generateButton.isHittable, "The generate button can't be hit")

        showTheRecommendations()
        let recommendations = recommendationsList
        for book in RecommenderStub.recommendations {
            assertHittableAfterScrolling(recommendationRow(book), in: recommendations)
        }
    }

    // MARK: Helpers

    /// The button that asks for recommendations for the selected bookmarks
    private var generateButton: XCUIElement {
        app.buttons["Generiere Empfehlungen"]
    }

    /// The message of the stub's error, `RecommenderError.unavailable`
    private var errorText: XCUIElement {
        app.staticTexts["Buchempfehlungen sind gerade nicht verfügbar. Bitte versuche es später noch einmal."]
    }

    /// The list of bookmarks to select, in the sheet, not the bookmark list behind it
    private var selectionList: XCUIElement {
        scrollContainer(containing: selectionRowPredicate(.process))
    }

    /// The list of recommendations, in the sheet, not the bookmark list behind it
    private var recommendationsList: XCUIElement {
        scrollContainer(containing: NSPredicate(format: "label BEGINSWITH %@", RecommenderStub.recommendations[0].title))
    }

    /// A bookmark to select, by its loan's title. The bookmark rows of the list behind the sheet have their identifier.
    private func selectionRow(_ loan: DemoLoan) -> XCUIElement {
        app.buttons.matching(selectionRowPredicate(loan)).firstMatch
    }

    /// Matches the bookmark to select of a loan, and not the loan's row in the bookmark list
    private func selectionRowPredicate(_ loan: DemoLoan) -> NSPredicate {
        NSPredicate(format: "label == %@ AND identifier != %@", loan.title, AccessibilityIdentifier.Bookmarks.listItem)
    }

    /// A recommendation, by the start of its label, the book's title
    private func recommendationRow(_ book: RecommenderStub.Book) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", book.title)).firstMatch
    }

    /// Launches with the demo account and the recommender stub's mode, bookmarks the loans and shows the bookmarks tab
    private func launchWithBookmarks(_ mode: UITestLaunch.RecommenderMode) {
        launch(seed: .demo, environment: [UITestLaunchKey.recommender: mode.rawValue])

        for loan in bookmarkedLoans {
            bookmark(loan)
        }

        app.tapTab(.bookmarks)
        waitForElement(app.buttons.matching(identifier: AccessibilityIdentifier.Bookmarks.listItem).element(boundBy: bookmarkedLoans.count - 1))
    }

    /// Launches with bookmarks and opens the selection of bookmarks for recommendations
    private func openTheBookmarkSelection(_ mode: UITestLaunch.RecommenderMode) {
        launchWithBookmarks(mode)

        waitForElement(app.buttons[AccessibilityIdentifier.Bookmarks.recommender]).tap()
        waitForElement(selectionRow(.process))
    }

    /// Selects every bookmark that isn't selected yet, asks for recommendations and waits for the first one
    private func showTheRecommendations() {
        let selection = selectionList
        for loan in bookmarkedLoans where !selectionRow(loan).isSelected {
            let row = selectionRow(loan)
            scrollToElement(row, in: selection)
            row.tap()
            waitFor(row, toMatch: NSPredicate(format: "isSelected == true"))
        }

        generateButton.tap()
        waitForElement(recommendationRow(RecommenderStub.recommendations[0]), timeout: 20)
    }

    /// Opens the info about the recommender, a sheet over the selection
    private func openTheInfo() {
        waitForElement(app.buttons[AccessibilityIdentifier.Bookmarks.recommenderInfo]).tap()
        waitForElement(app.staticTexts["Wie die KI-Buchempfehlung funktioniert"])
    }
}
