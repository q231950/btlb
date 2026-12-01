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

import AccessibilityIdentifiers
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
    /// is loaded, for example `demo`.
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
}
#endif
