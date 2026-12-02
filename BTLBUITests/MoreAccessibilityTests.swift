//
//  MoreAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 02.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-M1 and T-M3: the More list, the information about the app and the open source page, without accounts.
/// The audits of the More list and the information are in `AccessibilityAuditTests.testMoreTab`.
/// See `Documentation/Accessibility-UI-tests-plan.md`, "More tab".
final class MoreAccessibilityTests: AccessibilityUITestCase {

    override var seed: UITestSeed? { nil }

    /// The entries of the More list, by identifier, with their German titles. "Open Source" is the same in German (M9).
    private let entries = [
        (identifier: AccessibilityIdentifier.More.settings, title: "Einstellungen"),
        (identifier: AccessibilityIdentifier.More.about, title: "Informationen"),
        (identifier: AccessibilityIdentifier.More.openSource, title: "Open Source"),
    ]

    override func setUp() {
        super.setUp()

        app.tapTab(.more)
        waitForElement(entry(AccessibilityIdentifier.More.settings))
    }

    // MARK: T-M1, the More list: VO

    /// Every entry is labelled with its German title (M9). "Open Source" reads the same in German and English, so for that
    /// entry this only shows that it has its title from the catalog and not a key.
    func testEntriesHaveTheirGermanTitles() {
        for (identifier, title) in entries {
            XCTAssertEqual(entry(identifier).label, title)
        }
    }

    /// The More list uses the tab's navigation stack, so a screen opened from it has exactly one back button (M12).
    func testOpenedScreensHaveOneBackButton() {
        for (identifier, title) in entries {
            entry(identifier).tap()

            let backButtons = app.navigationBars.buttons.matching(NSPredicate(format: "label == %@", "Mehr"))
            waitForElement(backButtons.firstMatch)
            XCTAssertEqual(backButtons.count, 1, "\(title) has \(backButtons.count) back buttons")

            backButtons.firstMatch.tap()
            waitForElement(entry(identifier))
        }
    }

    // MARK: T-M3, About and Open Source: U

    func testAuditOfOpenSource() throws {
        openOpenSource()

        try audit("open source")
    }

    // MARK: T-M3: VO

    /// The review button is icon-only and labelled (M3).
    func testWriteReviewIsLabelled() {
        entry(AccessibilityIdentifier.More.about).tap()

        let writeReview = waitForElement(app.buttons[AccessibilityIdentifier.About.writeReview])
        XCTAssertEqual(writeReview.label, "Bewertung schreiben")
        assertNoDecorativeImages(["star.bubble"])
    }

    /// The links are labelled, the version link with the branch and the commit, and the arrows after them are hidden (M10).
    func testOpenSourceLinksAreLabelledWithoutArrows() {
        openOpenSource()

        waitForElement(link(labelled: NSPredicate(format: "label == %@", "GitHub Repository")))
        let version = waitForElement(versionLink)
        // "<branch> - <commit>", from the app's Info.plist
        let parts = version.label.components(separatedBy: " - ")
        XCTAssertEqual(parts.count, 2, "The version link's label \"\(version.label)\" isn't the branch and the commit")
        XCTAssertFalse(parts.contains { $0.isEmpty }, "The version link's label \"\(version.label)\" has an empty part")
        XCTAssertTrue(app.buttons["GPL-3.0"].exists, "The license has no button labelled \"GPL-3.0\"")

        assertNoDecorativeImages(["arrow.up.forward"])
    }

    /// The version button at the end of the settings reads the version, not the markdown around it.
    func testSettingsVersionButtonIsLabelled() {
        entry(AccessibilityIdentifier.More.settings).tap()

        // "2.5.0 (87)", or "unknown (unknown)" without a bundle version
        let version = app.buttons.matching(NSPredicate(format: "label MATCHES %@", "^\\S+ \\(\\S+\\)$")).firstMatch
        let settings = scrollContainer(containing: NSPredicate(format: "label == %@", "Mitteilungen"))
        scrollToElement(version, in: settings, maxSwipes: 15)

        XCTAssertTrue(version.exists, "The settings have no version button labelled with the version")
        XCTAssertFalse(app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", "**")).firstMatch.exists,
                       "An element reads markdown stars")
    }

    // MARK: DT, at an accessibility text size only

    /// Every entry of the More list can be hit after scrolling.
    func testDynamicTypeEntriesCanBeHit() {
        for (identifier, _) in entries {
            assertHittableAfterScrolling(entry(identifier))
        }
    }

    /// The review button can be hit, in the navigation bar, which doesn't scroll.
    func testDynamicTypeWriteReviewCanBeHit() {
        entry(AccessibilityIdentifier.More.about).tap()

        XCTAssertTrue(waitForElement(app.buttons[AccessibilityIdentifier.About.writeReview]).isHittable, "The review button can't be hit")
    }

    /// The license button and the links of the open source page can be hit after scrolling.
    func testDynamicTypeOpenSourceLinksCanBeHit() {
        openOpenSource()

        // The open source page's list, not the More list it was pushed from
        let openSource = scrollContainer(containing: NSPredicate(format: "label == %@", "GPL-3.0"))

        assertHittableAfterScrolling(app.buttons["GPL-3.0"], in: openSource)
        assertHittableAfterScrolling(link(labelled: NSPredicate(format: "label == %@", "GitHub Repository")), in: openSource)
        assertHittableAfterScrolling(versionLink, in: openSource)
    }

    // MARK: Helpers

    /// An entry of the More list, by its identifier
    private func entry(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any).matching(identifier: identifier).firstMatch
    }

    /// A link, as a link or a button (*verify* which XCUITest reports for a SwiftUI `Link`)
    private func link(labelled predicate: NSPredicate) -> XCUIElement {
        let linkOrButton = NSPredicate(format: "elementType == %@ OR elementType == %@",
                                       NSNumber(value: XCUIElement.ElementType.link.rawValue),
                                       NSNumber(value: XCUIElement.ElementType.button.rawValue))

        return app.descendants(matching: .any)
            .matching(NSCompoundPredicate(andPredicateWithSubpredicates: [predicate, linkOrButton]))
            .firstMatch
    }

    /// The link to the version's commit, labelled "<branch> - <commit>"
    private var versionLink: XCUIElement {
        link(labelled: NSPredicate(format: "label CONTAINS %@", " - "))
    }

    /// Opens the open source page and waits for its license button
    private func openOpenSource() {
        entry(AccessibilityIdentifier.More.openSource).tap()
        waitForElement(app.buttons["GPL-3.0"])
    }
}
