//
//  AccessibilityUITestCase.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// The data the app is seeded with on launch, shared with `UITestHooks.Seed` in the app.
typealias UITestSeed = UITestLaunch.Seed

/// The launch environment keys of the app's `DEBUG`-only UI test hooks, shared with `UITestHooks.Key` in the app.
typealias UITestLaunchKey = UITestLaunch.Key

/// The made-up search terms and results of the app's search stub (`BTLB_UI_TEST_SEARCH=stub`)
typealias SearchStub = UITestLaunch.SearchStub

/// The made-up login and timing of the app's sign-in stub (`BTLB_UI_TEST_SIGN_IN`)
typealias SignInStub = UITestLaunch.SignInStub

/// The made-up recommendations of the app's recommender stub (`BTLB_UI_TEST_RECOMMENDER=stub`)
typealias RecommenderStub = UITestLaunch.RecommenderStub

/// The base class of the accessibility UI tests.
///
/// Every test starts from a fresh app: it launches with all data deleted and, by default, seeded with the demo account,
/// so no test depends on a previous one or on signing in through the UI. Nothing reaches a live service.
/// See `Documentation/Accessibility-UI-tests-plan.md`, F2 and F3.
///
/// The settings of the test plan's configuration reach the test runner as environment variables, not the app.
/// The base class forwards them (F5): `A11Y_CONTENT_SIZE` becomes the app's text size, `A11Y_APPEARANCE` the device's appearance,
/// and `A11Y_TRAITS` the app's Increase Contrast and Bold Text. `A11Y_REDUCE_MOTION` can't be forwarded: the configuration
/// expects the simulator's Reduce Motion and Reduce Transparency to be on, and its tests skip when they aren't.
///
/// The audits ignore the issues in `KnownAccessibilityIssues` (F6). An entry that matches no issue in the audits of its screen
/// fails the test class at its end, so fixed issues get removed from the list.
///
/// Tests whose names start with `testDynamicType` are the Dynamic Type checks. They only run when the configuration sets an
/// accessibility text size, for example in the "Accessibility XXXL" configuration, and are skipped before the app launches
/// otherwise, so the default configuration stays fast.
class AccessibilityUITestCase: XCTestCase {

    /// The name of the demo account in the accounts list, shared with `UITestHooks.seededAccountName` in the app
    static let seededAccountName = UITestLaunch.seededAccountName

    /// The test runner's environment variables that the test plan's configurations set (F5)
    enum ConfigurationKey {
        /// The text size, the end of a `UIContentSizeCategory` raw value: for example `AccessibilityXXXL` or `XL`.
        /// The device's text size when it isn't set.
        static let contentSize = "A11Y_CONTENT_SIZE"
        /// The appearance, `dark` or `light`. The device's appearance when it isn't set.
        static let appearance = "A11Y_APPEARANCE"
        /// The traits the app forces instead of the system's accessibility settings, a comma-separated list of
        /// `UITestLaunch.Trait`s: `contrast` (Increase Contrast) and `bold` (Bold Text). None when it isn't set.
        static let traits = "A11Y_TRAITS"
        /// `YES` when the configuration expects Reduce Motion and Reduce Transparency to be on in the simulator.
        /// They aren't traits or launch arguments, so `ci_scripts/simulator_reduce_motion.sh on` sets them before the run,
        /// and the tests only check that they are on.
        static let reduceMotion = "A11Y_REDUCE_MOTION"
    }

    /// The prefix of the test methods that only run at an accessibility text size
    static let dynamicTypeTestPrefix = "testDynamicType"

    /// The text size of the test plan's configuration (`A11Y_CONTENT_SIZE`), `nil` for the device's own
    static var configuredContentSize: UIContentSizeCategory? {
        guard let name = ProcessInfo.processInfo.environment[ConfigurationKey.contentSize], !name.isEmpty else {
            return nil
        }

        // "AccessibilityXXXL" → "UICTContentSizeCategoryAccessibilityXXXL", the raw value of `.accessibilityExtraExtraExtraLarge`
        return UIContentSizeCategory(rawValue: "UICTContentSizeCategory\(name)")
    }

    /// Whether the test plan's configuration sets one of the accessibility text sizes, for example Accessibility XXXL
    static var isAccessibilityContentSize: Bool {
        configuredContentSize?.isAccessibilityCategory ?? false
    }

    /// The appearance of the test plan's configuration (`A11Y_APPEARANCE`), `nil` for the device's own
    static var configuredAppearance: XCUIDevice.Appearance? {
        switch ProcessInfo.processInfo.environment[ConfigurationKey.appearance]?.lowercased() {
        case "dark"?: return .dark
        case "light"?: return .light
        default: return nil
        }
    }

    /// The traits of the test plan's configuration (`A11Y_TRAITS`) as given, for example `contrast,bold`. `nil` for none.
    static var configuredTraits: String? {
        guard let traits = ProcessInfo.processInfo.environment[ConfigurationKey.traits], !traits.isEmpty else {
            return nil
        }

        return traits
    }

    /// Whether the test plan's configuration expects Reduce Motion and Reduce Transparency (`A11Y_REDUCE_MOTION=YES`)
    static var expectsReduceMotion: Bool {
        ProcessInfo.processInfo.environment[ConfigurationKey.reduceMotion]?.uppercased() == "YES"
    }

    /// The indices in `KnownAccessibilityIssues.all` of the entries for the screens and audit types the test class audited
    private static var expectedKnownIssues = Set<Int>()

    /// The indices in `KnownAccessibilityIssues.all` of the entries that matched an issue in the test class's audits
    private static var matchedKnownIssues = Set<Int>()

    /// The text sizes that `A11Y_CONTENT_SIZE` can set
    private static let knownContentSizes: [UIContentSizeCategory] = [
        .extraSmall, .small, .medium, .large, .extraLarge, .extraExtraLarge, .extraExtraExtraLarge,
        .accessibilityMedium, .accessibilityLarge, .accessibilityExtraLarge, .accessibilityExtraExtraLarge, .accessibilityExtraExtraExtraLarge,
    ]

    /// The device's appearance before the test changed it, restored in `tearDown`
    private var appearanceBeforeTest: XCUIDevice.Appearance?

    /// The app under test, set up and, unless ``launchesOnSetUp`` is `false`, launched in `setUp`
    var app: XCUIApplication!

    /// What `setUp` seeds the app with. Override it with `nil` for an app without accounts.
    var seed: UITestSeed? { .demo }

    /// Additional launch environment for every test of a class, for example the keys of a stub.
    var additionalLaunchEnvironment: [String: String] { [:] }

    /// Whether `setUp` launches the app. Override it with `false` in classes whose tests call
    /// ``launch(seed:environment:)`` themselves, for example to launch with different stubs per test.
    var launchesOnSetUp: Bool { true }

    /// Whether the test is a Dynamic Type check, by its name's prefix ``dynamicTypeTestPrefix``
    var isDynamicTypeTest: Bool {
        // "-[AccountsListAccessibilityTests testDynamicTypeLoanRowsCanBeHit]"
        name.contains(" \(AccessibilityUITestCase.dynamicTypeTestPrefix)")
    }

    /// Skips the Dynamic Type checks unless the configuration sets an accessibility text size.
    /// It runs before `setUp`, so a skipped test doesn't launch the app.
    override func setUpWithError() throws {
        try super.setUpWithError()

        if let contentSize = AccessibilityUITestCase.configuredContentSize {
            XCTAssertTrue(AccessibilityUITestCase.knownContentSizes.contains(contentSize),
                          "\(ConfigurationKey.contentSize) is set to an unknown text size: \(contentSize.rawValue)")
        }

        if let traits = AccessibilityUITestCase.configuredTraits {
            let unknownNames = UITestLaunch.Trait.parse(traits).unknownNames
            XCTAssertTrue(unknownNames.isEmpty,
                          "\(ConfigurationKey.traits) has unknown traits: \(unknownNames.joined(separator: ", "))")
        }

        if AccessibilityUITestCase.expectsReduceMotion {
            // The test runner runs in the same simulator as the app, so it sees the same settings (*verify*).
            try XCTSkipUnless(UIAccessibility.isReduceMotionEnabled && UIAccessibility.isReduceTransparencyEnabled,
                              "Reduce Motion and Reduce Transparency are off in this simulator. "
                              + "Run ci_scripts/simulator_reduce_motion.sh on before this configuration.")
        }

        if isDynamicTypeTest {
            try XCTSkipUnless(AccessibilityUITestCase.isAccessibilityContentSize,
                              "Dynamic Type checks only run at an accessibility text size (\(ConfigurationKey.contentSize)), "
                              + "for example in the \"Accessibility XXXL\" configuration")
        }
    }

    override func setUp() {
        super.setUp()

        continueAfterFailure = false
        XCUIDevice.shared.orientation = UIDevice.current.userInterfaceIdiom == .phone ? .portrait : .landscapeRight

        if let appearance = AccessibilityUITestCase.configuredAppearance {
            appearanceBeforeTest = XCUIDevice.shared.appearance
            XCUIDevice.shared.appearance = appearance
        }

        app = XCUIApplication()

        if launchesOnSetUp {
            launch(seed: seed, environment: additionalLaunchEnvironment)
        }
    }

    override func tearDown() {
        if let appearanceBeforeTest = appearanceBeforeTest {
            XCUIDevice.shared.appearance = appearanceBeforeTest
            self.appearanceBeforeTest = nil
        }

        super.tearDown()
    }

    override class func setUp() {
        super.setUp()

        expectedKnownIssues = []
        matchedKnownIssues = []
    }

    /// Fails for every known issue whose screen the class audited, but that matched no issue: it's fixed, or the entry is too narrow.
    ///
    /// It's checked per class, after all of its tests, since an issue may show up in only one of several audits of a screen.
    /// *verify* that a failure recorded in the class method `tearDown` is reported (on the class's test suite).
    override class func tearDown() {
        for index in expectedKnownIssues.subtracting(matchedKnownIssues).sorted() {
            XCTFail("The known accessibility issue with \(KnownAccessibilityIssues.all[index].description) matched no issue in "
                    + "\(self). If it's fixed, remove it from KnownAccessibilityIssues.")
        }

        expectedKnownIssues = []
        matchedKnownIssues = []

        super.tearDown()
    }

    // MARK: Launching

    /// Launches the app from a fresh state, terminating it first if it runs.
    ///
    /// - Parameters:
    ///   - seed: the data to add on launch, `nil` for none
    ///   - environment: additional launch environment, for example the keys of a stub
    ///   - resetting: whether the app deletes all data first. Pass `false` only to relaunch with the data of a launch earlier in
    ///     the same test, for example to show the launch refresh of a seeded account.
    func launch(seed: UITestSeed?, environment: [String: String] = [:], resetting: Bool = true) {
        if app.state != .notRunning {
            app.terminate()
        }

        app.launchArguments = launchArguments
        app.launchEnvironment = launchEnvironment(seed: seed, resetting: resetting).merging(environment) { _, additional in additional }
        app.launch()
    }

    /// The text size of the test plan's configuration, as the launch argument that overrides the app's preferred
    /// content size category, the same as the system's text size for the app (F5)
    private var launchArguments: [String] {
        guard let contentSize = AccessibilityUITestCase.configuredContentSize else {
            return []
        }

        return ["-UIPreferredContentSizeCategoryName", contentSize.rawValue]
    }

    private func launchEnvironment(seed: UITestSeed?, resetting: Bool) -> [String: String] {
        var environment = [String: String]()

        environment[UITestLaunchKey.reset] = resetting ? "YES" : nil
        environment[UITestLaunchKey.seed] = seed?.rawValue
        // Increase Contrast and Bold Text, which the app sets as trait overrides on its window scenes (F5)
        environment[UITestLaunchKey.traits] = AccessibilityUITestCase.configuredTraits

        // The StubbornNetwork stubs of `BTLBUITests`, with a stub name that has no file, so that a request
        // that would reach a live service fails instead of going out.
        // *verify* how StubbornNetwork behaves when the stub file is missing under `.strict` matching. If it records or passes
        // the request through, add an empty stub file per class instead.
        environment["STUB_PATH"] = "\(ProcessInfo.processInfo.environment["PROJECT_DIR"] ?? "")/BTLBUITests/Stubs"
        environment["STUB_NAME"] = "AccessibilityUITests_noNetwork"
        environment["THE_STUBBORN_NETWORK_UI_TESTING"] = "YES"

        return environment
    }

    // MARK: Steps

    /// Bookmarks a loan of the seeded demo account in its detail and closes the detail, so the bookmarks tab has a bookmark.
    func bookmark(_ loan: DemoLoan) {
        let loansPage = app.navigateToAccountsSection()
        // the seeded demo account loads its loans after launch
        waitForElement(loansPage.loanRow(barcode: loan.barcode), timeout: 20)

        let loanPage = loansPage.selectLoan(barcode: loan.barcode)
        let bookmark = waitForElement(app.descendants(matching: .any)
            .matching(identifier: AccessibilityIdentifier.Detail.bookmark)
            .firstMatch)
        bookmark.tap()
        waitFor(bookmark, toMatch: NSPredicate(format: "isSelected == true"))

        loanPage.tapDone()
    }

    // MARK: Audits

    /// Runs the accessibility audit on the screen that is on display, with every audit type by default.
    ///
    /// The audit keeps going after the first issue, so one finding doesn't hide the next. A screenshot of the screen
    /// is attached to the activity and kept when the test fails, so findings can be told apart by configuration.
    /// The issues in `KnownAccessibilityIssues` for this screen are ignored (F6), nothing else.
    ///
    /// - Parameters:
    ///   - screen: the name of the screen, for the activity and the known issues, for example "accounts list"
    ///   - auditTypes: the audit types to run, `.all` unless a test only checks some of them
    func audit(_ screen: String,
               for auditTypes: XCUIAccessibilityAuditType = .all) throws {
        let knownIssues = KnownAccessibilityIssues.all.enumerated().filter { $0.element.isExpected(on: screen, for: auditTypes) }
        AccessibilityUITestCase.expectedKnownIssues.formUnion(knownIssues.map { $0.offset })

        try XCTContext.runActivity(named: "Accessibility audit of the \(screen)") { activity in
            let screenshot = XCTAttachment(screenshot: self.app.screenshot())
            screenshot.name = screen
            screenshot.lifetime = .deleteOnSuccess
            activity.add(screenshot)

            let continuesAfterFailure = self.continueAfterFailure
            self.continueAfterFailure = true
            defer { self.continueAfterFailure = continuesAfterFailure }

            try self.app.performAccessibilityAudit(for: auditTypes) { issue in
                guard let knownIssue = knownIssues.first(where: { $0.element.matches(issue, on: screen) }) else {
                    return false
                }

                AccessibilityUITestCase.matchedKnownIssues.insert(knownIssue.offset)
                return true
            }
        }
    }

    // MARK: Assertions

    /// Waits for an element to exist and fails if it doesn't.
    ///
    /// - Returns: the element, to chain a tap or further assertions
    @discardableResult
    func waitForElement(_ element: XCUIElement,
                        timeout: TimeInterval = 10,
                        file: StaticString = #filePath,
                        line: UInt = #line) -> XCUIElement {
        XCTAssertTrue(element.waitForExistence(timeout: timeout),
                      "\(element) doesn't exist after \(timeout) seconds",
                      file: file,
                      line: line)
        return element
    }

    /// Waits until the element matches a predicate and fails if it doesn't, for example for a label or a selected state
    /// that changes after a tap: `NSPredicate(format: "label == %@", "verlängert")`, `NSPredicate(format: "isSelected == true")`
    /// or `NSPredicate(format: "exists == false")`.
    func waitFor(_ element: XCUIElement,
                 toMatch predicate: NSPredicate,
                 timeout: TimeInterval = 10,
                 file: StaticString = #filePath,
                 line: UInt = #line) {
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: element)
        let result = XCTWaiter().wait(for: [expectation], timeout: timeout)

        XCTAssertEqual(result, .completed,
                       "\(element) doesn't match \(predicate.predicateFormat) after \(timeout) seconds",
                       file: file,
                       line: line)
    }

    /// Scrolls the first scrollable container until the element can be hit, first up, then down, and fails if it can't be hit.
    ///
    /// - Parameters:
    ///   - element: the element to scroll to
    ///   - container: the list or scroll view to swipe, the first one on display by default. Pass it for a sheet, since the
    ///     list behind the sheet can come first, see ``scrollContainer(containing:)``.
    ///   - maxSwipes: how many swipes to try in each direction
    func assertHittableAfterScrolling(_ element: XCUIElement,
                                      in container: XCUIElement? = nil,
                                      maxSwipes: Int = 10,
                                      file: StaticString = #filePath,
                                      line: UInt = #line) {
        scrollToElement(element, in: container, maxSwipes: maxSwipes)

        XCTAssertTrue(element.exists && element.isHittable,
                      "\(element) can't be hit after scrolling",
                      file: file,
                      line: line)
    }

    /// Scrolls the given container, or the first list or scroll view, until the element can be hit, first up, then down.
    func scrollToElement(_ element: XCUIElement, in container: XCUIElement? = nil, maxSwipes: Int = 10) {
        let container = container ?? scrollContainer

        for _ in 0..<maxSwipes where !(element.exists && element.isHittable) {
            container.swipeUp()
        }

        for _ in 0..<maxSwipes where !(element.exists && element.isHittable) {
            container.swipeDown()
        }
    }

    /// The list (a collection view in SwiftUI) or scroll view on display, or the app if there is none
    private var scrollContainer: XCUIElement {
        let collectionView = app.collectionViews.firstMatch
        if collectionView.exists {
            return collectionView
        }

        let scrollView = app.scrollViews.firstMatch
        if scrollView.exists {
            return scrollView
        }

        return app
    }

    /// The list (a collection view in SwiftUI) or, if there's none, the scroll view that contains an element matching the predicate,
    /// for example a row that is on display. Use it to scroll a sheet rather than the list behind it.
    ///
    /// - Parameter predicate: matches an element in the container, for example `identifier == "bookmarks.detail.delete"`
    func scrollContainer(containing predicate: NSPredicate) -> XCUIElement {
        let collectionView = app.collectionViews.containing(predicate).firstMatch
        if collectionView.exists {
            return collectionView
        }

        return app.scrollViews.containing(predicate).firstMatch
    }

    /// Fails if an image with one of the given names, for example SF Symbol names like `"tray.fill"`, is exposed to accessibility.
    ///
    /// Decorative images are hidden from VoiceOver, so they mustn't show up as images by their symbol or asset name.
    func assertNoDecorativeImages(_ names: [String],
                                  file: StaticString = #filePath,
                                  line: UInt = #line) {
        for name in names {
            let images = app.images.matching(NSPredicate(format: "label == %@ OR identifier == %@", name, name))
            XCTAssertEqual(images.count, 0,
                           "The decorative image \(name) is exposed to accessibility",
                           file: file,
                           line: line)
        }
    }

    /// Fails unless exactly one element has the given label and none of the given parts is a separate static text,
    /// which shows that several children read as one element.
    ///
    /// - Parameters:
    ///   - label: the full label of the combined element, for example "Verfasser, Franz Kafka"
    ///   - parts: the texts the element is combined from, which mustn't be separate static texts, for example `["Verfasser"]`
    func assertSingleElement(label: String,
                             parts: [String] = [],
                             timeout: TimeInterval = 10,
                             file: StaticString = #filePath,
                             line: UInt = #line) {
        let elements = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label))

        XCTAssertTrue(elements.firstMatch.waitForExistence(timeout: timeout),
                      "No element is labelled \"\(label)\"",
                      file: file,
                      line: line)
        XCTAssertEqual(elements.count, 1,
                       "More than one element is labelled \"\(label)\"",
                       file: file,
                       line: line)

        for part in parts {
            XCTAssertFalse(app.staticTexts[part].exists,
                           "\"\(part)\" is a separate static text, not part of \"\(label)\"",
                           file: file,
                           line: line)
        }
    }
}
