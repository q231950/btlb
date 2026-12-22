//
//  BTLBAppViewModel.swift
//  BTLB
//
//  Created by Martin Kim Dung-Pham on 19.11.23.
//  Copyright © 2023 neoneon. All rights reserved.
//

import Foundation
import SwiftUI

import Accounts
import Bookmarks
import BTLBSettings
import Libraries
import LibraryCore
import Loans
import Localization
import More
import Persistence
import Search
import Utilities

import ArchitectureX

struct DeeplinkLoanContainer: Identifiable {
    var id: String {
        loan.barcode
    }

    let loan: any LibraryCore.Loan
}

enum AppState {
    case initial
    case refreshing
    case idle
}

class AppViewModel: ObservableObject {

    static var shared: AppViewModel = {
        AppViewModel(debugCenter: DebugCenter(), appReviewService: AppReviewService(userDefaults: .suite))
    }()

    enum Tab {
        case account
        case bookmarks
        case charges
        case loans
        case search
        case settings
    }

    init(debugCenter: DebugCenter, appReviewService: LibraryCore.AppReviewService) {
        self.debugCenter = debugCenter
        self.appReviewService = appReviewService
    }

    func updateLaunchCount() {
        appReviewService.increaseLatestAppLaunchCount(by: 1)
    }

    // MARK: Debugging

    private let debugCenter: DebugCenter
    private let appReviewService: LibraryCore.AppReviewService
    private lazy var accountUpdater: AccountUpdating = AccountUpdater(dataStackProvider: dataStackProvider)

    @Published var route: Route?
    @Published var deeplinkLoanContainer: DeeplinkLoanContainer?
    @Published var isDebugAlertPresented: Bool = false
    @Published var isRefreshAlertPresented: Bool = false
    @Published var state: AppState = .initial

    func updateDebugAlertPresented() {
        isDebugAlertPresented = debugCenter.enabled
    }

    var debugAlertMessage: String {
        debugCenter.backgroundFetchInfo.description
    }

    func resetDebugInfo() {
        debugCenter.resetBackgroundFetchInfo()
    }

    @MainActor func refresh() async throws {
        guard lastRefreshIsOlderThan12Hours else { return state = .idle }

        guard try await dataStackProvider.activeAccounts(in: dataStackProvider.foregroundManagedObjectContext).count > 0 else { return state = .idle }

        state = .refreshing

        accountUpdater.update { [weak self] error in
            Task { @MainActor in
                // the tabs replace the refreshing screen; on failure the alert gets VoiceOver's focus instead
                self?.isScreenChangePending = error == nil
                self?.state = .idle

                if error == nil {
                    UserDefaults.suite.latestSuccessfulAccountBackgroundUpdateDate = .now
                } else {
                    self?.isRefreshAlertPresented = true
                }
            }
        }
    }

    /// Whether the launch refresh just replaced the refreshing screen with the tabs and VoiceOver hasn't been told yet.
    @MainActor private var isScreenChangePending = false

    /// Tells VoiceOver that the whole screen changed after the launch refresh, so its focus doesn't stay on the refreshing screen
    /// that is gone. Not an announcement: VoiceOver reads the new screen itself.
    @MainActor func postScreenChangedAfterRefresh() {
        guard isScreenChangePending else { return }
        isScreenChangePending = false

        AccessibilityNotification.ScreenChanged(nil).post()
    }

    private var lastRefreshIsOlderThan12Hours: Bool {
        UserDefaults.suite.latestSuccessfulAccountUpdateDate?.timeIntervalSinceNow ?? 0 < -60 * 60 * 12
    }

    // MARK: Tab Configuration

    @Published var selectedTab: Tab = .account

    // MARK: Bookmarks

    @MainActor var bookmarksCoordinator = BookmarkListCoordinator(viewModel: BookmarkListViewModel())

    @MainActor lazy var bookmarkService: BookmarkServicing = BookmarkService(managedObjectContext: dataStackProvider.foregroundManagedObjectContext)

    @MainActor var bookmarksTitle: String = Localization.Titles.bookmarks

    lazy var widgetSynchronisation = WidgetSynchronisation(dataStackProvider: dataStackProvider)
    @MainActor lazy var notificationSynchronisation = NotificationSynchronisation(scheduler: makeNotificationScheduler())
    lazy var coreSpotlightSynchronisation = CoreSpotlightSynchronisation(dataStackProvider: dataStackProvider)

    @MainActor lazy var accountsCoordinator = AccountsSectionCoordinator { [accountUpdater, dataStackProvider] in
        try await accountUpdater.manualUpdate(in: dataStackProvider.foregroundManagedObjectContext, at: .now)
    }
    var accountsTitle = Localization.Titles.accounts

    lazy var backendService: LoanBackendServicing = DatabaseConnectionFactory()
        .databaseConnection(
            for: dataStackProvider.foregroundManagedObjectContext,
            accountService: AccountScraper(),
            dataStackProvider: dataStackProvider
        )

    func createSearchCoordinator() -> SearchSectionCoordinator {
        let container = dataStackProvider.persistentContainer!
        let libraryManagedObjectIdentifier = LibraryManager(persistentContainer: container).legacySearchLibrary
        let libraryManagedObject = libraryManagedObjectIdentifier.map { dataStackProvider.foregroundManagedObjectContext.object(with: $0) as? any  LibraryCore.Library
        } ?? nil

        let name = libraryManagedObject?.name ?? "unknown"
        let subtitle = libraryManagedObject?.subtitle ?? ""
        let databaseConnection = DatabaseConnectionFactory().databaseConnection(
            for: dataStackProvider.foregroundManagedObjectContext,
            accountService: AccountScraper(),
            dataStackProvider: dataStackProvider
        ) as? DatabaseConnection

        let searchDependencies = SearchDependencies(
            databaseConnection: databaseConnection,
            searchProvider: searchProvider,
            detailsProvider: searchResultDetailsProvider,
            dataStackProvider: dataStackProvider
        )

        return SearchSectionCoordinator(
            library: LibraryModel(
                name: name,
                subtitle: subtitle,
                identifier: libraryManagedObject?.identifier ?? "unknown"
            ),
            dependencies: searchDependencies
        )
    }

    lazy var searchCoordinator: SearchSectionCoordinator? = {
        guard let container = dataStackProvider.persistentContainer else { return nil }
        let libraryManagedObjectIdentifier = LibraryManager(persistentContainer: container).legacySearchLibrary
        let libraryManagedObject = libraryManagedObjectIdentifier.map { dataStackProvider.foregroundManagedObjectContext.object(with: $0) as? any  LibraryCore.Library
        } ?? nil

        let name = libraryManagedObject?.name ?? "unknown"
        let subtitle = libraryManagedObject?.subtitle ?? ""
        let databaseConnection = DatabaseConnectionFactory().databaseConnection(
            for: dataStackProvider.foregroundManagedObjectContext,
            accountService: AccountScraper(),
            dataStackProvider: dataStackProvider
        ) as? DatabaseConnection

        let searchDependencies = SearchDependencies(
            databaseConnection: databaseConnection,
            searchProvider: searchProvider,
            detailsProvider: searchResultDetailsProvider,
            dataStackProvider: dataStackProvider
        )

        return SearchSectionCoordinator(
            library: LibraryModel(
                name: name,
                subtitle: subtitle,
                identifier: libraryManagedObject?.identifier ?? "unknown"
            ),
            dependencies: searchDependencies
        )
    }()
    
    var searchTitle: String = Localization.Titles.search

    /// The search in the libraries' catalogues, or in `DEBUG` builds the UI tests' stub when they ask for it (see `UITestHooks`)
    private var searchProvider: any LibraryCore.SearchScraping {
        #if DEBUG
        if let stub = UITestHooks.searchStub {
            return stub
        }
        #endif

        return SearchScraper()
    }

    /// The details of search results, or in `DEBUG` builds the UI tests' stub when they ask for it (see `UITestHooks`)
    private var searchResultDetailsProvider: any LibraryCore.SearchResultDetailsProviding {
        #if DEBUG
        if let stub = UITestHooks.searchStub {
            return stub
        }
        #endif

        return SearchResultDetailScraper()
    }

    // MARK: Notifications

    /// The notification scheduler, or in `DEBUG` builds the UI tests' stub with a fixed authorization when they ask for it
    /// (see `UITestHooks`)
    @MainActor private func makeNotificationScheduler() -> any NotificationScheduling {
        #if DEBUG
        if let stub = UITestHooks.notificationSchedulerStub {
            return stub
        }
        #endif

        return NotificationScheduler()
    }

    // MARK: More Section

    @MainActor lazy var moreCoordinator = {
        let settingsService = SettingsService(
            notificationScheduler: makeNotificationScheduler(),
            accountService: accountRepository, userDefaults: UserDefaults.suite)

        return MoreSectionCoordinator(entries: [.about, .settings(settingsService), .openSource])
    }()

    @MainActor lazy var settingsService: LibraryCore.SettingsService = SettingsService(
        notificationScheduler: makeNotificationScheduler(),
        accountService: accountRepository, userDefaults: UserDefaults.suite)

    var moreTitle: String = Localization.Titles.more

    lazy var localAccountRepository = LocalAccountRepository(context: dataStackProvider.foregroundManagedObjectContext)

    lazy var dataStackProvider: DataStackProviding = DataStackProvider()

    @MainActor lazy var accountRepository = AccountRepository(dataStackProvider: dataStackProvider)

    @MainActor lazy var loanService: LoanService = {
        BTLBLoanService(backendService: backendService, bookmarkService: bookmarkService)
    }()

    var accountCredentialStore = AccountCredentialStore(keychainProvider: KeychainManager())

    // TODO: kill the force! !
    lazy var libraryProvider: LibraryProvider = LibraryManager(persistentContainer: dataStackProvider.persistentContainer!) as LibraryProvider

}
