//
//  AccessibilityIdentifier.swift
//  AccessibilityIdentifiers
//
//  Created on 01.12.26.
//

/// The accessibility identifiers of the app, set by the app and its packages and looked up by the UI tests.
///
/// Identifiers are dotted and lowercase, from the tab or area down to the element, for example `accounts.list.item`.
/// Words inside one part are lowerCamelCase (`signIn.startReading`). Rows that repeat get a suffix from a function,
/// for example `accounts.loan.row.DEMO-0001`. Identifiers aren't read by VoiceOver, so they stay the same in every language.
/// See `Documentation/Accessibility-UI-tests-plan.md`, F1.
public enum AccessibilityIdentifier {

    /// The accounts tab
    public enum Accounts {
        /// The button in the navigation bar that adds an account
        public static let add = "accounts.add"

        /// The header of an account, which opens the account's editor
        public static let listItem = "accounts.list.item"

        /// The start of the identifiers of the loan rows, to find every loan row
        public static let loanRowPrefix = "accounts.loan.row."

        /// The row of a loan
        /// - Parameter barcode: the loan's barcode, for example `DEMO-0001`
        public static func loanRow(barcode: String) -> String {
            loanRowPrefix + barcode
        }

        /// The row of a charge, the same for every charge
        public static let chargeRow = "accounts.charge.row"

        /// The sum of an account's charges
        public static let chargesSum = "accounts.charges.sum"

        /// The button that activates an inactive account
        public static let inactiveActivate = "accounts.inactive.activate"
    }

    /// Signing in to add an account
    public enum SignIn {
        /// The button that opens the library selection
        public static let library = "signIn.library"

        /// The username field
        public static let username = "signIn.username"

        /// The password field
        public static let password = "signIn.password"

        /// The sign in button
        public static let submit = "signIn.submit"

        /// The button on the success screen that closes the sign in ("Loslesen")
        public static let startReading = "signIn.startReading"

        /// The button on the failure screen that opens the library's password reset page
        public static let failureResetPassword = "signIn.failure.resetPassword"

        /// The button that closes the failure or the error screen
        public static let failureClose = "signIn.failure.close"
    }

    /// The selection of a library, when signing in and for the search catalogue
    public enum Libraries {
        /// The start of the identifiers of the library rows, to find every library row
        public static let listItemPrefix = "libraries.list.item."

        /// The row of a library
        /// - Parameter identifier: the library's identifier, for example `HAMBURGPUBLIC`
        public static func listItem(identifier: String) -> String {
            listItemPrefix + identifier
        }
    }

    /// The editor of an account
    public enum AccountEdit {
        /// The button that deletes the account
        public static let delete = "account.edit.delete"

        /// The avatar button that opens the avatar selection
        public static let changeAvatar = "account.edit.changeAvatar"
    }

    /// The avatar selection
    public enum Avatars {
        /// The button that switches the grid to the page-style list
        public static let listView = "avatars.listView"

        /// The button that switches the page-style list to the grid
        public static let gridView = "avatars.gridView"

        /// The start of the identifiers of the avatars, to find every avatar
        public static let itemPrefix = "avatars.item."

        /// An avatar to choose
        /// - Parameter imageName: the avatar's image name, for example `avatar-cat`
        public static func item(imageName: String) -> String {
            itemPrefix + imageName
        }
    }

    /// The detail of a loan
    public enum LoanDetail {
        /// The renew button. It keeps its identifier while its label changes to "renewed" or "not renewable".
        public static let renew = "loan.detail.renew"

        /// The button that closes the detail
        public static let done = "loan.detail.done"
    }

    /// What the details of a loan and of a search result share
    public enum Detail {
        /// The bookmark toggle
        public static let bookmark = "detail.bookmark"
    }

    /// The menu that exports bookmarks and search results
    public enum Export {
        /// The menu button
        public static let menu = "export.menu"

        /// Export as text
        public static let text = "export.text"

        /// Export as Markdown
        public static let markdown = "export.markdown"

        /// Export as a RIS file, for Citavi and Zotero
        public static let ris = "export.ris"
    }

    /// The bookmarks tab
    public enum Bookmarks {
        /// The row of a bookmark, the same for every bookmark
        public static let listItem = "bookmarks.list.item"

        /// The button that deletes the bookmark in its detail
        public static let detailDelete = "bookmarks.detail.delete"

        /// The button that opens the AI recommender
        public static let recommender = "bookmarks.recommender"

        /// The button that shows what the AI recommender does
        public static let recommenderInfo = "bookmarks.recommender.info"
    }

    /// The search tab
    public enum Search {
        /// The button that opens the selection of the catalogue to search
        public static let catalogue = "search.catalogue"

        /// A previous search, the same for every one
        public static let historyItem = "search.history.item"

        /// A search result, the same for every one
        public static let resultsItem = "search.results.item"

        /// The button in a result's detail that shows its availability
        public static let detailAvailability = "search.detail.availability"
    }

    /// The more tab
    public enum More {
        /// The entry that opens the settings
        public static let settings = "more.settings"

        /// The entry that opens the information about the app
        public static let about = "more.about"

        /// The entry that opens the open source licenses
        public static let openSource = "more.openSource"
    }

    /// The settings
    public enum Settings {
        /// The slider of the days before the due date to notify at
        public static let dueDateThreshold = "settings.dueDateThreshold"
    }

    /// The information about the app
    public enum About {
        /// The button that opens the App Store to write a review
        public static let writeReview = "about.writeReview"
    }
}
