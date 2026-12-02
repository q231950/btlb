//
//  SettingsAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 02.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-M2: the settings, with notifications authorized and denied by the notification stub, and turned on in the settings.
/// The system never asks for permission. See `Documentation/Accessibility-UI-tests-plan.md`, "More tab".
final class SettingsAccessibilityTests: AccessibilityUITestCase {

    /// The tests launch with the authorization they need
    override var launchesOnSetUp: Bool { false }

    /// The titles and descriptions of the toggles that show in both states
    private let toggles = [
        (title: "App Icon", description: "Möchtest du das alternative App Icon aktivieren?"),
        (title: "Mitteilungen", description: "Erhalte stumme Mitteilungen bei nahendem Ablauf von Leihfristen und anderen ausgewählten Ereignissen."),
        (title: "✨KI-Buchempfehlung", description: "Soll die KI-Buchempfehlung in der Lesezeichen Sektion verfügbar sein?"),
        (title: "Debugging", description: "Einstellung für Entwickler und Tester"),
    ]

    /// The toggle that only shows with notifications authorized and turned on
    private let accountUpdateToggle = (title: "Benachrichtigung bei Kontoaktualisierung",
                                       description: "Erhalte eine Benachrichtigung bei automatischen Aktualisierungen der Konten während sich die App im Hintergrund befindet.")

    // MARK: U, audits

    func testAuditWithNotificationsAuthorized() throws {
        openSettings(.authorized)
        waitForElement(slider)

        try audit("settings with notifications authorized")
    }

    func testAuditWithNotificationsDenied() throws {
        openSettings(.denied)

        try audit("settings with notifications denied")
    }

    // MARK: VO

    /// The toggles are switches labelled with their title, and their description isn't a separate static text (M4).
    func testTogglesAreSwitchesWithTheirTitles() {
        openSettings(.authorized)

        for (title, description) in toggles + [accountUpdateToggle] {
            let toggle = self.toggle(title)
            scrollToElement(toggle)

            XCTAssertTrue(toggle.exists, "There's no switch labelled \"\(title)\"")
            XCTAssertFalse(app.staticTexts[description].exists, "The description of \"\(title)\" is a separate static text")
        }
    }

    /// When notifications are denied, the hint shows German text, not its keys (M2), the toggle is disabled and the slider is gone.
    func testDeniedNotificationsShowNoKeysAndNoSlider() {
        openSettings(.denied)

        let rawKeys = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "NOTIFICATIONS_NOT_ALLOWED"))
        XCTAssertEqual(rawKeys.count, 0, "An element reads the key \(rawKeys.firstMatch.label)")
        // "**BTLB darf keine Mitteilungen anzeigen**", the markdown's stars aren't read
        waitForElement(app.staticTexts["BTLB darf keine Mitteilungen anzeigen"])
        let openSettingsButton = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Du kannst dies in den Systemeinstellungen ändern.")).firstMatch
        XCTAssertTrue(openSettingsButton.exists, "There's no button to open the Settings app")

        XCTAssertFalse(toggle("Mitteilungen").isEnabled, "The notifications toggle is enabled while notifications are denied")
        XCTAssertFalse(slider.exists, "The slider shows while notifications are denied")
        XCTAssertFalse(toggle(accountUpdateToggle.title).exists, "The account update toggle shows while notifications are denied")
    }

    /// When authorized, the slider says its value in days, not as a percentage (M1). The default is 3 days.
    func testSliderValueIsInDays() {
        openSettings(.authorized)

        let slider = waitForElement(self.slider)
        scrollToElement(slider)

        XCTAssertTrue(toggle("Mitteilungen").isEnabled, "The notifications toggle is disabled while notifications are authorized")
        XCTAssertEqual(slider.value as? String, "3 Tage")
    }

    /// A moved slider keeps its new value after leaving the settings and coming back, so the value is saved (M1).
    func testSliderValueIsKeptAfterLeaving() {
        openSettings(.authorized)

        let slider = waitForElement(self.slider)
        scrollToElement(slider)
        slider.adjust(toNormalizedSliderPosition: 1)
        // the range is 2 to 7 days
        waitFor(slider, toMatch: NSPredicate(format: "value == %@", "7 Tage"))

        goBack()
        settingsEntry.tap()

        let sliderAgain = waitForElement(self.slider)
        scrollToElement(sliderAgain)
        waitFor(sliderAgain, toMatch: NSPredicate(format: "value == %@", "7 Tage"))
    }

    // MARK: DT, at an accessibility text size only

    /// Every toggle and the slider can be hit after scrolling, with notifications authorized, so all of them show.
    func testDynamicTypeTogglesAndSliderCanBeHit() {
        openSettings(.authorized)

        // The settings' list, not the More list it was pushed from
        let settings = scrollContainer(containing: NSPredicate(format: "label == %@", "Mitteilungen"))

        for (title, _) in toggles + [accountUpdateToggle] {
            assertHittableAfterScrolling(toggle(title), in: settings)
        }

        assertHittableAfterScrolling(slider, in: settings)
    }

    // MARK: Helpers

    /// The slider of the days before the due date
    private var slider: XCUIElement {
        app.sliders[AccessibilityIdentifier.Settings.dueDateThreshold]
    }

    /// The More tab's entry of the settings
    private var settingsEntry: XCUIElement {
        app.descendants(matching: .any).matching(identifier: AccessibilityIdentifier.More.settings).firstMatch
    }

    /// A toggle by its title, as a switch or a toggle (*verify* which XCUITest reports)
    private func toggle(_ title: String) -> XCUIElement {
        app.descendants(matching: .any)
            .matching(NSPredicate(format: "label == %@ AND (elementType == %@ OR elementType == %@)",
                                  title,
                                  NSNumber(value: XCUIElement.ElementType.switch.rawValue),
                                  NSNumber(value: XCUIElement.ElementType.toggle.rawValue)))
            .firstMatch
    }

    /// Launches with the given notification authorization, without accounts, and opens the settings
    private func openSettings(_ authorization: UITestLaunch.NotificationAuthorization) {
        launch(seed: nil, environment: [UITestLaunchKey.notifications: authorization.rawValue])

        app.tapTab(.more)
        waitForElement(settingsEntry).tap()
        waitForElement(toggle("Mitteilungen"))
    }

    /// Goes back from the settings to the More list
    private func goBack() {
        let backButton = app.navigationBars.buttons["Mehr"]
        if backButton.exists {
            backButton.tap()
        } else {
            app.navigationBars.buttons.element(boundBy: 0).tap()
        }
        waitForElement(settingsEntry)
    }
}
