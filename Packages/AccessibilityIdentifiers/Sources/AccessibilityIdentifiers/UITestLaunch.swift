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

        /// A ``SearchMode``. `stub` searches the made-up results of ``SearchStub`` instead of a library's catalogue.
        public static let search = "BTLB_UI_TEST_SEARCH"

        /// A ``NotificationAuthorization``, which the app reports instead of asking the system. It also turns notifications on
        /// in the settings, so the threshold slider shows when they're authorized.
        public static let notifications = "BTLB_UI_TEST_NOTIFICATIONS"

        /// A comma-separated list of ``Trait``s, for example `contrast,bold`, which the app forces on its window scenes
        /// instead of the system's accessibility settings
        public static let traits = "BTLB_UI_TEST_TRAITS"

        /// A ``SignInMode``. Account validation answers from a stub instead of the library, and no request leaves the app.
        public static let signIn = "BTLB_UI_TEST_SIGN_IN"

        /// A ``RecommenderMode``. The AI recommender is replaced by a stub that is available in the simulator, and the
        /// recommender is turned on in the settings.
        public static let recommender = "BTLB_UI_TEST_RECOMMENDER"

        /// `YES` dates the latest account update back by more than 12 hours, so the app refreshes its active accounts on
        /// launch and shows the refreshing screen. Launch without ``reset``, after a launch that seeded an account.
        public static let staleRefresh = "BTLB_UI_TEST_STALE_REFRESH"
    }

    /// The values in ``Key/traits``
    public enum Trait: String, CaseIterable, Sendable {
        /// Increase Contrast: the high contrast variants of the colours
        case contrast

        /// Bold Text
        case bold

        /// The traits of a comma-separated list like `contrast,bold`, and the names in it that aren't traits.
        /// Spaces around the names and empty names are ignored.
        public static func parse(_ list: String) -> (traits: Set<Trait>, unknownNames: [String]) {
            var traits = Set<Trait>()
            var unknownNames = [String]()

            for name in list.split(separator: ",").map({ $0.filter { !$0.isWhitespace } }) where !name.isEmpty {
                if let trait = Trait(rawValue: name) {
                    traits.insert(trait)
                } else {
                    unknownNames.append(name)
                }
            }

            return (traits, unknownNames)
        }
    }

    /// The values of ``Key/signIn``. With any of them, no request leaves the app when signing in.
    public enum SignInMode: String, Sendable {
        /// Any login other than the demo account (`demo`/`demo`) is wrong, which shows the failure screen
        case failure

        /// Any login other than the demo account fails with a server error, which shows the error screen
        case error

        /// The demo account signs in after ``SignInStub/slowDelaySeconds``, so the sign-in in progress can be audited.
        /// Any other login is wrong after the same delay.
        case slow
    }

    /// The made-up data of the sign-in stub (``Key/signIn``)
    public enum SignInStub {
        /// How long signing in takes with ``SignInMode/slow``
        public static let slowDelaySeconds = 5

        /// A login that isn't the demo account's, for the failure and error screens
        public static let wrongUsername = "falsch"

        /// The password of ``wrongUsername``
        public static let wrongPassword = "falsch"

        /// The message of the server error with ``SignInMode/error``. The error screen doesn't show it.
        public static let errorMessage = "Erfundener Serverfehler"
    }

    /// The values of ``Key/recommender``
    public enum RecommenderMode: String, Sendable {
        /// Recommends ``RecommenderStub/recommendations``
        case stub

        /// Fails with the recommender's "unavailable" error, which shows the error message
        case failure
    }

    /// The made-up data of the recommender stub (``Key/recommender``)
    public enum RecommenderStub {
        /// A recommended book
        public struct Book: Equatable, Sendable {
            public let title: String
            public let author: String
        }

        /// The recommendations for any selection of bookmarks
        public static let recommendations = [
            Book(title: "Erfundener Roman", author: "Max Mustermann"),
            Book(title: "Ausgedachte Geschichten", author: "Erika Mustermann"),
            Book(title: "Das Buch, das es nicht gibt", author: "Lieschen Müller"),
        ]
    }

    /// The values of ``Key/search``
    public enum SearchMode: String, Sendable {
        /// Searches ``SearchStub`` and reaches no catalogue
        case stub
    }

    /// The values of ``Key/notifications``
    public enum NotificationAuthorization: String, Sendable {
        /// Notifications are allowed for the app
        case authorized

        /// Notifications are turned off for the app in the Settings app
        case denied
    }

    /// The made-up data of the search stub (``SearchMode/stub``), which the app's stub returns and the UI tests look for.
    ///
    /// Any search term returns ``resultCount`` results on two pages, except ``noMatchesTerm`` and ``errorTerm``.
    /// Every result has the same detail, with an available, an on loan, an elsewhere available and an unknown copy.
    public enum SearchStub {
        /// A search term with results, though any other term than ``noMatchesTerm`` and ``errorTerm`` has the same results
        public static let term = "Elbe"

        /// The search term without results
        public static let noMatchesTerm = "Nichts"

        /// The search term that fails, which shows the "technical error" alert
        public static let errorTerm = "Fehler"

        /// The number of results of a search
        public static let resultCount = 30

        /// The number of results on the first page. The rest is on the second page.
        public static let pageSize = 20

        /// How long the second page takes to load, so the loading row stays on screen long enough to be found and audited
        public static let nextPageDelaySeconds = 5

        /// The title of a result
        /// - Parameter number: the result's number, from 1 to ``resultCount``
        public static func title(ofResult number: Int) -> String {
            "Erfundenes Buch \(number)"
        }

        /// The item number of a result, which a bookmark of it is identified by
        /// - Parameter number: the result's number, from 1 to ``resultCount``
        public static func itemNumber(ofResult number: Int) -> String {
            "STUB-\(number)"
        }

        /// The author of every result
        public static let author = "Erika Mustermann"

        /// The publisher of every result
        public static let publisher = "Erfundener Verlag"

        /// The branch with an available copy
        public static let availableBranch = "Zentralbibliothek"

        /// The branch whose copy is on loan
        public static let onLoanBranch = "Bücherhalle Altona"

        /// Another branch with an available copy
        public static let otherBranch = "Bücherhalle Harburg"

        /// The branch whose copy's availability isn't known
        public static let unknownBranch = "Fahrbibliothek"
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
