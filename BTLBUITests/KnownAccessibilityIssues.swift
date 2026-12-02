//
//  KnownAccessibilityIssues.swift
//  BTLBUITests
//
//  Created on 02.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// An accessibility audit issue that is known and ignored on purpose, for example a false positive in system UI.
///
/// Each entry is narrow: one audit type, one element (by its identifier from `AccessibilityIdentifier` or, without one,
/// by its label) and one screen, so a new issue of the same type still fails. Never ignore a whole audit type.
/// See `Documentation/Accessibility-UI-tests-plan.md`, F6.
struct KnownAccessibilityIssue {

    /// How the entry finds the element of the issue
    enum Element {
        /// The element's accessibility identifier, from `AccessibilityIdentifier`
        case identifier(String)
        /// The element's label, for elements without an identifier, for example in system UI
        case label(String)
    }

    /// The audit type of the issue, a single type such as `.contrast`, never `.all`
    let auditType: XCUIAccessibilityAuditType

    /// The element of the issue
    let element: Element

    /// The screen, as named in `AccessibilityUITestCase.audit(_:for:)`, for example "accounts list"
    let screen: String

    /// The test plan configurations the issue occurs in, by their environment variables (`AccessibilityUITestCase.ConfigurationKey`),
    /// for example `[ConfigurationKey.appearance: "dark"]`. Empty for every configuration.
    let configuration: [String: String]

    /// Why the issue is ignored
    let reason: String

    /// The issue in the tracker, for example `https://github.com/q231950/btlb/issues/1`
    let issueURL: String

    init(auditType: XCUIAccessibilityAuditType,
         element: Element,
         screen: String,
         configuration: [String: String] = [:],
         reason: String,
         issueURL: String) {
        self.auditType = auditType
        self.element = element
        self.screen = screen
        self.configuration = configuration
        self.reason = reason
        self.issueURL = issueURL
    }

    /// A description for failure messages
    var description: String {
        let elementDescription: String
        switch element {
        case .identifier(let identifier): elementDescription = "identifier \(identifier)"
        case .label(let label): elementDescription = "label \"\(label)\""
        }

        return "audit type \(auditType.rawValue), \(elementDescription), screen \"\(screen)\" (\(issueURL))"
    }

    /// Whether the entry applies to the test plan configuration the tests run in
    var appliesToConfiguration: Bool {
        let environment = ProcessInfo.processInfo.environment
        return configuration.allSatisfy { key, value in
            environment[key]?.lowercased() == value.lowercased()
        }
    }

    /// Whether the entry is about the audit of a screen with the given audit types
    func isExpected(on screen: String, for auditTypes: XCUIAccessibilityAuditType) -> Bool {
        self.screen == screen && auditTypes.contains(auditType) && appliesToConfiguration
    }

    /// Whether the entry matches an issue the audit of a screen found
    func matches(_ issue: XCUIAccessibilityAuditIssue, on screen: String) -> Bool {
        guard self.screen == screen, issue.auditType == auditType, let issueElement = issue.element else {
            return false
        }

        switch element {
        case .identifier(let identifier):
            return issueElement.identifier == identifier
        case .label(let label):
            return issueElement.label == label
        }
    }
}

/// The accessibility audit issues that `AccessibilityUITestCase.audit(_:for:)` ignores.
///
/// Add an entry only with a reason and an issue in the tracker, and remove it once the issue is fixed: an entry that
/// matches no issue fails the test class that audited its screen, in `AccessibilityUITestCase.tearDown()` (the class method).
enum KnownAccessibilityIssues {

    /// Empty until the audits have run once in Xcode (Phase 0, step 1 of the plan). An entry looks like this:
    ///
    /// ```
    /// KnownAccessibilityIssue(auditType: .contrast,
    ///                         element: .identifier(AccessibilityIdentifier.Accounts.chargesSum),
    ///                         screen: "accounts list",
    ///                         configuration: [AccessibilityUITestCase.ConfigurationKey.appearance: "dark"],
    ///                         reason: "…",
    ///                         issueURL: "https://github.com/q231950/btlb/issues/…")
    /// ```
    static let all: [KnownAccessibilityIssue] = [
    ]
}
