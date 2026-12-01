//
//  UITestLaunch.swift
//  AccessibilityIdentifiers
//
//  Created on 01.12.26.
//

/// The launch environment of the app's `DEBUG`-only UI test hooks (`UITestHooks` in the app), shared with the UI tests,
/// so the keys and values can't drift apart. See `Documentation/Accessibility-UI-tests-plan.md`, F3.
public enum UITestLaunch {

    /// The launch environment keys of the hooks
    public enum Key {
        /// `YES` deletes all data on launch
        public static let reset = "BTLB_UI_TEST_RESET"

        /// A ``Seed`` to add on launch
        public static let seed = "BTLB_UI_TEST_SEED"
    }

    /// The data the app is seeded with on launch. Only the demo account, it never reaches a library.
    public enum Seed: String, Sendable {
        /// The demo account (`demo`/`demo`) at Bücherhallen Hamburg, active, with its five loans and one charge
        case demo

        /// The demo account at Bücherhallen Hamburg, deactivated and without loans
        case demoInactive = "demo-inactive"
    }

    /// The name of the seeded account in the accounts list
    public static let seededAccountName = "Demo"
}
