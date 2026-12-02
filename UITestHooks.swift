//
//  UITestHooks.swift
//  BTLB
//
//  Created on 01.12.26.
//

#if DEBUG
import CoreData
import Foundation
import os
import UIKit

import AccessibilityIdentifiers
import Bookmarks
import Libraries
import LibraryCore
import LibraryUI
import Persistence
import Utilities

/// Launch hooks for the UI tests, in `DEBUG` builds only.
///
/// Each hook is switched on by a `BTLB_UI_TEST_*` key in the launch environment, so a normal launch is unaffected.
/// Every hook of the UI tests lives in this file, so release builds don't contain them and they're easy to find.
/// See `Documentation/Accessibility-UI-tests-plan.md`.
enum UITestHooks {

    /// The launch environment keys of the hooks, shared with the UI tests in the AccessibilityIdentifiers package.
    ///
    /// `reset` (`YES`) deletes the Core Data store, the UserDefaults suite, the search history, the selected search
    /// catalogue and avatar selection style, and the stored demo password before anything reads them. `seed` names a ``Seed`` to add once the store
    /// is loaded, for example `demo`. `search` (`stub`) swaps the search for ``StubbedSearch``. `notifications` (`authorized` or
    /// `denied`) swaps the notification scheduler for ``StubbedNotificationScheduler``. `traits` (`contrast,bold`) forces
    /// Increase Contrast and Bold Text on the window scenes. `signIn` (`failure`, `error` or `slow`) answers account validation
    /// from ``StubbedSignIn``. `recommender` (`stub` or `failure`) swaps the AI recommender for ``StubbedRecommender``. `staleRefresh` (`YES`) dates the
    /// latest account update back, so the launch refresh runs.
    typealias Key = UITestLaunch.Key

    /// The data that ``seedIfRequested(dataStackProvider:)`` adds. Only the demo account, it never reaches a library.
    /// `demo` adds it active, with its loans and charges, as if someone had signed in; `demo-inactive` adds it deactivated.
    typealias Seed = UITestLaunch.Seed

    /// The name of the seeded account in the accounts list
    static let seededAccountName = UITestLaunch.seededAccountName

    private static let log = Logger(subsystem: "com.elbedev.sync", category: "UITestHooks")

    private static var environment: [String: String] {
        ProcessInfo.processInfo.environment
    }

    // MARK: Reset

    /// Deletes everything a previous test may have left behind, when the launch environment asks for it.
    ///
    /// Call it at the start of launching, before the store is loaded and before anything reads the UserDefaults.
    static func resetIfRequested() {
        guard environment[Key.reset] == "YES" else { return }

        log.debug("Resetting the app for a UI test")

        deleteStore()

        // the suite holds the settings, the selected tab and the dates of the latest updates
        let suite = UserDefaults.suite
        for key in suite.dictionaryRepresentation().keys {
            suite.removeObject(forKey: key)
        }

        // the search catalogue selection, see `LibraryManager` and `SearchSectionViewModel`
        UserDefaults.standard.removeObject(forKey: "search_Library")

        // grid or page-style list in the avatar selection, see `AvatarSelectionContainerView`
        UserDefaults.standard.removeObject(forKey: "avatarSelectionViewType")

        // the search history, see `SearchHistoryController`
        NSUbiquitousKeyValueStore.default.removeObject(forKey: "searches")
        NSUbiquitousKeyValueStore.default.synchronize()

        AccountCredentialStore(keychainProvider: KeychainManager()).removePassword(for: DemoAccount.username)
    }

    /// Deletes the SQLite files of the store, see `DataModelStack`
    private static func deleteStore() {
        let directory = PersistentContainer.defaultDirectoryURL()
        let fileManager = FileManager.default

        for fileName in ["EDsyncSquared.sqlite", "EDsyncSquared.sqlite-shm", "EDsyncSquared.sqlite-wal"] {
            let url = directory.appendingPathComponent(fileName)
            guard fileManager.fileExists(atPath: url.path) else { continue }

            do {
                try fileManager.removeItem(at: url)
            } catch {
                log.error("Failed to delete \(fileName, privacy: .public): \(error.localizedDescription, privacy: .public)")
            }
        }
    }

    // MARK: Seed

    /// Adds the requested ``Seed``, when the launch environment asks for one.
    ///
    /// Call it once the store and the libraries are loaded. It adds the account the way signing in does
    /// (see `SignInViewModel`), with a fixed name and avatar instead of random ones.
    static func seedIfRequested(dataStackProvider: DataStackProviding) {
        guard let rawValue = environment[Key.seed] else { return }
        guard let seed = Seed(rawValue: rawValue) else {
            log.error("Unknown seed \(rawValue, privacy: .public)")
            return
        }

        Task { @MainActor in
            do {
                try await add(seed, dataStackProvider: dataStackProvider)
            } catch {
                log.error("Failed to seed \(rawValue, privacy: .public): \(error.localizedDescription, privacy: .public)")
            }
        }
    }

    @MainActor private static func add(_ seed: Seed, dataStackProvider: DataStackProviding) async throws {
        guard let persistentContainer = dataStackProvider.persistentContainer,
              let libraryID = LibraryManager(persistentContainer: persistentContainer).defaultLibrary,
              let library = persistentContainer.viewContext.object(with: libraryID) as? Persistence.Library else {
            log.error("Can't seed without the default library")
            return
        }

        try AccountCredentialStore(keychainProvider: KeychainManager()).store(DemoAccount.password, of: DemoAccount.username)

        let account = try dataStackProvider.createAccount()
        account.accountName = seededAccountName
        account.accountAvatar = Avatar.cat.imageName
        account.accountUserID = DemoAccount.username
        account.library = library as any LibraryCore.Library
        account.accountType = library.identifier

        switch seed {
        case .demo:
            account.loginSuccess = true
            account.activated = true
            try account.managedObjectContext?.save()

            // loads the demo loans and charges, without reaching a library
            _ = await AccountUpdater(dataStackProvider: dataStackProvider).activate(account)
        case .demoInactive:
            account.activated = false
            try account.managedObjectContext?.save()
        }

        log.debug("Seeded \(seed.rawValue, privacy: .public)")
    }

    // MARK: Settings

    /// Sets the settings the stubs below need, when the launch environment asks for one of them.
    ///
    /// Call it at the start of launching, after ``resetIfRequested()`` and before anything reads the UserDefaults.
    static func seedSettingsIfRequested() {
        if environment[Key.notifications] != nil {
            // The threshold slider only shows with notifications turned on and authorized. Turned on is the registered
            // default too, set here so the tests don't depend on it.
            UserDefaults.suite.notificationsEnabled = true
        }

        if environment[Key.recommender] != nil {
            // The bookmarks list only offers the recommender when it's turned on. Turned on is the registered default too,
            // set here so the tests don't depend on it.
            UserDefaults.suite.aiRecommenderEnabled = true
        }

        if environment[Key.staleRefresh] == "YES" {
            // The app refreshes its active accounts on launch, showing the refreshing screen, only when the latest
            // update is older than 12 hours. The later of both dates counts, so both are dated back.
            let thirteenHoursAgo = Date.now.addingTimeInterval(-13 * 60 * 60)
            UserDefaults.suite.latestSuccessfulManualAccountUpdateDate = thirteenHoursAgo
            UserDefaults.suite.latestSuccessfulAccountBackgroundUpdateDate = thirteenHoursAgo
        }
    }

    // MARK: Traits

    /// Observes the scenes connecting, as long as the app runs
    private static var sceneConnectionObserver: NSObjectProtocol?

    /// Forces the traits of the launch environment (`BTLB_UI_TEST_TRAITS=contrast,bold`) on every window scene, the same
    /// way the system's Increase Contrast and Bold Text settings would, without changing the simulator's settings.
    ///
    /// Call it at the start of launching, before the first scene connects.
    static func overrideTraitsIfRequested() {
        guard let rawValue = environment[Key.traits] else { return }

        let parsed = UITestLaunch.Trait.parse(rawValue)
        for name in parsed.unknownNames {
            log.error("Unknown trait \(name, privacy: .public)")
        }

        let traits = parsed.traits
        guard !traits.isEmpty else { return }

        sceneConnectionObserver = NotificationCenter.default.addObserver(forName: UIScene.willConnectNotification,
                                                                         object: nil,
                                                                         queue: .main) { notification in
            guard let windowScene = notification.object as? UIWindowScene else { return }

            MainActor.assumeIsolated {
                applyTraits(traits, to: windowScene)
            }
        }

        // in case a scene connected already
        MainActor.assumeIsolated {
            for case let windowScene as UIWindowScene in UIApplication.shared.connectedScenes {
                applyTraits(traits, to: windowScene)
            }
        }
    }

    /// Sets the traits on the scene, which passes them on to its windows and SwiftUI's `colorSchemeContrast` and `legibilityWeight`
    @MainActor private static func applyTraits(_ traits: Set<UITestLaunch.Trait>, to windowScene: UIWindowScene) {
        if traits.contains(.contrast) {
            windowScene.traitOverrides.accessibilityContrast = .high
        }

        if traits.contains(.bold) {
            windowScene.traitOverrides.legibilityWeight = .bold
        }

        log.debug("Overrode the traits of a window scene")
    }

    // MARK: Sign-in

    /// The sign-in stub when the launch environment asks for it (`BTLB_UI_TEST_SIGN_IN=failure`, `=error` or `=slow`),
    /// otherwise `nil`
    static var signInStub: StubbedSignIn? {
        guard let rawValue = environment[Key.signIn] else { return nil }
        guard let mode = UITestLaunch.SignInMode(rawValue: rawValue) else {
            log.error("Unknown sign-in mode \(rawValue, privacy: .public)")
            return nil
        }

        return StubbedSignIn(mode: mode)
    }

    /// Validates credentials without reaching a library: the demo account is valid, any other login is wrong or fails with
    /// a server error, depending on the mode. The `slow` mode takes `UITestLaunch.SignInStub.slowDelaySeconds` to answer.
    struct StubbedSignIn: AccountValidatingUseCase {
        let mode: UITestLaunch.SignInMode

        func validate(account: String?, password: String?, library: LibraryCore.LibraryModel) async throws -> LibraryCore.ValidationStatus {
            let isDemoAccount = LibraryCore.DemoAccount.matches(username: account, password: password)

            switch mode {
            case .failure:
                return isDemoAccount ? .valid : .invalid
            case .error:
                return isDemoAccount ? .valid : .error(UITestLaunch.SignInStub.errorMessage)
            case .slow:
                // long enough for the sign-in in progress to be found and audited
                try await Task.sleep(for: .seconds(UITestLaunch.SignInStub.slowDelaySeconds))
                return isDemoAccount ? .valid : .invalid
            }
        }
    }

    // MARK: Recommender

    /// The AI recommender stub when the launch environment asks for it (`BTLB_UI_TEST_RECOMMENDER=stub` or `=failure`),
    /// otherwise `nil`
    static var recommenderStub: StubbedRecommender? {
        guard let rawValue = environment[Key.recommender] else { return nil }
        guard let mode = UITestLaunch.RecommenderMode(rawValue: rawValue) else {
            log.error("Unknown recommender mode \(rawValue, privacy: .public)")
            return nil
        }

        return StubbedRecommender(mode: mode)
    }

    /// Recommends the made-up books of `UITestLaunch.RecommenderStub`, or fails, without reaching the recommender server or
    /// App Attest. Unlike `NeoneonRecommender`, it's available in the simulator.
    struct StubbedRecommender: RecommenderProtocol {
        let mode: UITestLaunch.RecommenderMode

        var isAvailable: Bool { true }

        @MainActor
        func recommendations(for titles: [String]) async throws -> LibraryCore.Recommendation {
            switch mode {
            case .stub:
                return LibraryCore.Recommendation(recommendations: UITestLaunch.RecommenderStub.recommendations.map {
                    LibraryCore.BookRecommendation(title: $0.title, author: $0.author)
                })
            case .failure:
                throw RecommenderError.unavailable
            }
        }
    }

    // MARK: Search

    /// The search stub when the launch environment asks for it (`BTLB_UI_TEST_SEARCH=stub`), otherwise `nil`
    static var searchStub: StubbedSearch? {
        guard let rawValue = environment[Key.search] else { return nil }
        guard UITestLaunch.SearchMode(rawValue: rawValue) == .stub else {
            log.error("Unknown search mode \(rawValue, privacy: .public)")
            return nil
        }

        return StubbedSearch()
    }

    /// Searches made-up results instead of a library's catalogue and reaches no server.
    /// The terms and results are the ones of `UITestLaunch.SearchStub`, which the UI tests look for.
    struct StubbedSearch: SearchScraping, SearchResultDetailsProviding {

        private typealias StubData = UITestLaunch.SearchStub

        /// The `nextPageUrl` of the first page
        private static let secondPageUrl = "stub://search/page/2"

        /// The error of ``UITestLaunch/SearchStub/errorTerm``, for the "technical error" alert
        struct SearchError: LocalizedError {
            var errorDescription: String? { "Erfundener Fehler der Suche" }
        }

        func search(text: String, in library: LibraryCore.LibraryModel, nextPageUrl: String?) async throws -> LibraryCore.SearchResultList {
            if text == StubData.errorTerm {
                throw SearchError()
            }

            if text == StubData.noMatchesTerm {
                return LibraryCore.SearchResultList(text: text, nextPageUrl: nil, resultCount: 0, items: [])
            }

            if nextPageUrl == Self.secondPageUrl {
                // long enough for the loading row to be found and audited
                try await Task.sleep(for: .seconds(StubData.nextPageDelaySeconds))

                return LibraryCore.SearchResultList(text: text,
                                                    nextPageUrl: nil,
                                                    resultCount: UInt32(StubData.resultCount),
                                                    items: (StubData.pageSize + 1...StubData.resultCount).map(item))
            }

            return LibraryCore.SearchResultList(text: text,
                                                nextPageUrl: Self.secondPageUrl,
                                                resultCount: UInt32(StubData.resultCount),
                                                items: (1...StubData.pageSize).map(item))
        }

        /// A result without a cover, so no image is loaded
        private func item(_ number: Int) -> LibraryCore.SearchResultListItem {
            LibraryCore.SearchResultListItem(identifier: StubData.itemNumber(ofResult: number),
                                             title: StubData.title(ofResult: number),
                                             subtitle: StubData.author,
                                             itemNumber: StubData.itemNumber(ofResult: number),
                                             detailUrl: "stub://search/detail/\(number)",
                                             coverImageUrl: nil)
        }

        /// The same detail for every result: the result's title comes from the list, the rest is made up
        func details(for url: URL?, in library: LibraryCore.LibraryModel) async throws -> any LibraryCore.SearchResultDescribing {
            LibraryCore.SearchResultDetail(
                mediumTitle: nil,
                mediumAuthor: StubData.author,
                fullTitle: nil,
                smallImageUrl: nil,
                signature: "STUB 1",
                dataEntries: [
                    LibraryCore.DataEntry(label: "Verfasser", value: StubData.author),
                    LibraryCore.DataEntry(label: "Verlag", value: StubData.publisher),
                    LibraryCore.DataEntry(label: "Medienart", value: "Buch"),
                    LibraryCore.DataEntry(label: "Signatur", value: "STUB 1"),
                ],
                hint: nil,
                availability: LibraryCore.ItemAvailability(availabilities: [
                    .available(LibraryCore.Location(name: StubData.availableBranch)),
                    .notAvailable(LibraryCore.Location(name: StubData.onLoanBranch)),
                    .available(LibraryCore.Location(name: StubData.otherBranch)),
                    .unknown(LibraryCore.Location(name: StubData.unknownBranch)),
                ])
            )
        }

        func status(availabilities: [LibraryCore.Availability], in library: LibraryCore.LibraryModel) -> LibraryCore.AvailabilityStatus {
            let availableCount = availabilities.filter {
                if case .available = $0 { return true } else { return false }
            }.count

            if availableCount == 0 {
                return .noneAvailable
            } else if availableCount == availabilities.count {
                return .allAvailable
            } else {
                return .someAvailable
            }
        }
    }

    // MARK: Notifications

    /// The notification scheduler stub when the launch environment asks for it (`BTLB_UI_TEST_NOTIFICATIONS=authorized`
    /// or `=denied`), otherwise `nil`
    static var notificationSchedulerStub: StubbedNotificationScheduler? {
        guard let rawValue = environment[Key.notifications] else { return nil }
        guard let authorization = UITestLaunch.NotificationAuthorization(rawValue: rawValue) else {
            log.error("Unknown notification authorization \(rawValue, privacy: .public)")
            return nil
        }

        return StubbedNotificationScheduler(isAuthorized: authorization == .authorized)
    }

    /// Reports a fixed authorization instead of asking the system, so the system prompt never shows, and schedules nothing.
    struct StubbedNotificationScheduler: NotificationScheduling {
        let isAuthorized: Bool

        func authorized() async -> Bool {
            isAuthorized
        }

        func shouldScheduleNotifications(notificationsEnabled: Bool) async -> Bool {
            isAuthorized && notificationsEnabled
        }

        func scheduleNotification(for type: NotificationType, index: Int?) async {}

        func pendingNotificationTriggerDate(for barcode: String) async -> Date? {
            nil
        }

        func hasDeliveredAccountUpdateNotification() async -> Bool {
            false
        }

        func removeAllNotifications() async {}

        func removeAllNotifications(for types: [NotificationType]) async {}

        func removeStatusNotifications(for items: [RenewableItem]) async {}
    }
}
#endif
