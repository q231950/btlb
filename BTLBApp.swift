//
//  main.m
//  BTLB
//
//  Created by Martin Kim Dung-Pham on 10/04/2009.
//  Copyright © 2009 neoneon. All rights reserved.
//

import CoreSpotlight
import Observation
import SwiftUI

import BTLBIntents
import BTLBSettings
import Bookmarks
import LibraryCore
import Loans
import More
import Persistence
import Utilities

import ArchitectureX

extension BTLBApp: CoordinatorProviding {

    func coordinator(for route: Route) -> any Coordinator {
        switch route {
        case .search(query: let query):
            let coordinator = viewModel.createSearchCoordinator()
            coordinator.prefillSearchQuery(query)
            return coordinator
        default:
            return EmptyCoordinator()
        }
    }
}

@main
struct BTLBApp: App {

    @UIApplicationDelegateAdaptor(EDSyncAppDelegate.self) var appDelegate
    @AppStorage("selectedTabIndex", store: UserDefaults.suite) var selectedTabIndex: Int = 1

    @StateObject var viewModel = AppViewModel.shared

    init() {
        BTLBShortcutsProvider.updateAppShortcutParameters()
    }

    var body: some Scene {
        WindowGroup {
            content
                .task {
                    do {
                        try await viewModel.refresh()
                    } catch {
                        viewModel.isRefreshAlertPresented = true
                    }
                }
                .alert("Debug Info", isPresented: $viewModel.isDebugAlertPresented, actions: {
                    Button {
                        viewModel.isDebugAlertPresented = false
                    } label: {
                        Text("Ok")
                    }

                }, message: {
                    Text(viewModel.debugAlertMessage)
                })
                .alert("Refresh Error", isPresented: $viewModel.isRefreshAlertPresented, actions: {
                    Button {
                        viewModel.isRefreshAlertPresented = false
                     } label: {
                        Text("Ok")
                    }

                }, message: {
                    Text("Refresh failed. Please try again later.")
                })
                .onContinueUserActivity(CSSearchableItemActionType, perform: handleSpotlight)
                .onOpenURL(perform: handleIncomingURL)
                .environment(\.accountActivating, AccountUpdater(dataStackProvider: viewModel.dataStackProvider))
                .environment(\.accountUpdating, AccountUpdater(dataStackProvider: viewModel.dataStackProvider))
                .environment(\.managedObjectContext, viewModel.dataStackProvider.foregroundManagedObjectContext)
                .environment(\.dataStackProvider, viewModel.dataStackProvider)
                .environment(\.loanService, viewModel.loanService)
                .environment(\.localAccountService, viewModel.localAccountRepository)
                .environment(\.accountCredentialStore, viewModel.accountCredentialStore)
                .environment(\.libraryProvider, viewModel.libraryProvider)
                .environment(\.intent, RenewItemsIntent())
                .environment(\.recommender, recommender)
                .environment(\.coordinatorProvider, self)
                .environment(\.settingsService, viewModel.settingsService)
        }
    }

    /// The AI recommender, or in `DEBUG` the UI tests' stub when the launch environment asks for it (`BTLB_UI_TEST_RECOMMENDER`)
    private var recommender: any RecommenderProtocol {
        #if DEBUG
        if let recommenderStub = UITestHooks.recommenderStub {
            return recommenderStub
        }
        #endif

        return NeoneonRecommender()
    }

    private var content: some View {
        Group {
            switch viewModel.state {
            case .initial:
                EmptyView()
            case .idle:
                tabs
                    .onAppear {
                        migrateLegacyTabSelection()
                        viewModel.updateDebugAlertPresented()
                        viewModel.updateLaunchCount()
                    }
                    .task {
                        // after the tabs are on screen
                        viewModel.postScreenChangedAfterRefresh()
                    }
                    .sheet(item: $viewModel.deeplinkLoanContainer) { container in
                        loanView(container.loan)
                    }
                    .onChange(of: viewModel.route) { oldValue, newValue in
                        switch newValue {
                        case .loans: selectedTabIndex = Self.accountsTabValue
                        case .search(let query):
                            selectedTabIndex = Self.searchTabValue
                            viewModel.searchCoordinator?.prefillSearchQuery(query)
                        case .openSearch:
                            selectedTabIndex = Self.searchTabValue
                        case .none: break
                        }
                    }
            case .refreshing:
                AppRefreshingView()
            }
        }
    }

    /// The selection value of the accounts tab, which shows the loans and charges of every account.
    /// It took over the value of the former loans tab.
    private static let accountsTabValue = 1

    /// The selection value of the search tab.
    private static let searchTabValue = 5

    /// The selection value the search tab had before iOS 26, when it was the first tab.
    private static let legacySearchTabValue = 0

    /// The selection value of the former charges tab, whose content is now part of the accounts tab.
    private static let legacyChargesTabValue = 2

    /// Selects the tab that took over for people whose stored selection still points at a tab that no longer exists:
    /// the pre-iOS 26 search tab or the charges tab.
    private func migrateLegacyTabSelection() {
        switch selectedTabIndex {
        case Self.legacySearchTabValue:
            selectedTabIndex = Self.searchTabValue
        case Self.legacyChargesTabValue:
            selectedTabIndex = Self.accountsTabValue
        default:
            break
        }
    }

    @ViewBuilder
    private func loanView(_ loan: any LibraryCore.Loan) -> some View {
        let loanDetailViewModel = LoanViewModel(
            loanService: viewModel.loanService,
            appReviewService: BTLBSettings.AppReviewService(userDefaults: .suite),
            notificationScheduler: NotificationScheduler(), loan: loan)

        LoanDetailView(loanDetailViewModel)
            .containInNavigation
    }

    @State private var navigationPath = NavigationPath()

    private var tabs: some View {
        TabView(selection: $selectedTabIndex) {
            Tab(viewModel.accountsTitle, systemImage: "person.crop.rectangle.stack", value: Self.accountsTabValue) {
                NavigationStack {
                    viewModel.accountsCoordinator.view
                        .navigationTitle(viewModel.accountsTitle)
                }
            }

            Tab(viewModel.bookmarksTitle, systemImage: "bookmark", value: 3) {
                NavigationStack {
                    viewModel.bookmarksCoordinator.view
                        .navigationTitle(viewModel.bookmarksTitle)
                }
            }

            Tab(viewModel.moreTitle, systemImage: "ellipsis", value: 4) {
                NavigationStack {
                    viewModel.moreCoordinator
                        .view
                }
            }

            Tab(viewModel.searchTitle, systemImage: "magnifyingglass", value: Self.searchTabValue, role: .search) {
                NavigationStack(path: $navigationPath) {
                    viewModel.searchCoordinator?.view
                        .navigationTitle(viewModel.searchTitle)
                }
            }
        }
        // Selecting the search tab activates search, so the tab turns into the search field. Without this,
        // a search tab built with the iOS 27 SDK is shown inside the tab bar like every other tab.
        .tabViewSearchActivation(.searchTabSelection)
    }

    /// Handles User Activity when the app is launched via Spotlight Search on iOS.
    ///
    /// This function retrieves the identifier from the user activity and then fetches the associated loan from Core Data. If found, it updates the UI to display that particular loan's details.
    /// - Parameter userActivity: Represents an interaction with the system such as a User Activity or Spotlight Search. It provides metadata about the interaction which can be used when updating the app state.
    func handleSpotlight(_ userActivity: NSUserActivity) {
        if let id = userActivity.userInfo?[CSSearchableItemActivityIdentifier] as? String {
            Task { @MainActor in
                let context = viewModel.dataStackProvider.foregroundManagedObjectContext

                let loanManagedObjectId = try await viewModel.dataStackProvider.loan(for: id, in: context)

                guard let loan = context.object(with: loanManagedObjectId) as? Persistence.Loan else { return }

                viewModel.deeplinkLoanContainer = DeeplinkLoanContainer(loan: loan)
            }
        }
    }

    private func handleIncomingURL(_ url: URL) {
        guard url.scheme == "btlb" else {
            return
        }
        guard let components = URLComponents(url: url, resolvingAgainstBaseURL: true) else {
            print("Invalid URL")
            return
        }

        guard let action = components.host, action == "search" else {
            print("Unknown URL, we can't handle this one!")
            return
        }

        guard let query = components.queryItems?.first(where: { $0.name == "query" })?.value else {
            print("Query not found")
            return
        }

        viewModel.route = .search(query: query)

    }
}
