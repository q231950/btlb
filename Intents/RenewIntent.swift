import AppIntents
import Foundation
import os.log
import SwiftUI

import BTLBIntents
import BTLBSettings
import LibraryCore
import Persistence
import Utilities

public struct RenewItemsIntent: AppIntent {

    private let dataStackProvider: DataStackProviding = AppViewModel.shared.dataStackProvider

    public init() {}

    init(items: [ItemEntity]) {
        self.items = items
    }

    public static var title: LocalizedStringResource = "renew intent title"

    public static var description = IntentDescription("renew intent description",
                                                      categoryName: "renew intent category name",
                                                      searchKeywords: [
                                                        "renew intent search keyword renew",
                                                        "renew intent search keyword library",
                                                        "renew intent search keyword prolong",
                                                        "renew intent search keyword book",
                                                        "renew intent search keyword media"])

    public static var parameterSummary: some ParameterSummary {
        Summary("renew intent parameter summary")
    }

    @MainActor public func perform() async throws -> some IntentResult & ProvidesDialog & ShowsSnippetView {
        Logger.intentLogging.debug("Performing renewal \(items.map { $0.title })")

        // there are no renewable items to choose from
        guard try await ItemEntity.defaultQuery.suggestedEntities().count > 0 else {
            return .result(dialog: IntentDialog(AppIntentRenewalItemsEmptyView.dialog), view: AppIntentRenewalItemsEmptyView())
        }

        // User has not selected any item from the list of renewable items
        guard items.count > 0 else {
            return .result(dialog: IntentDialog(AppIntentRenewalNoSelectionView.dialog), view: AppIntentRenewalNoSelectionView())
        }

        let loanService = DatabaseConnectionFactory().databaseConnection(
            for: dataStackProvider.foregroundManagedObjectContext,
            accountService: AccountScraper(),
            dataStackProvider: dataStackProvider
        )

        let renewedItemResults = try await withThrowingTaskGroup(of: Result<any LibraryCore.Loan, Error>.self) { group in
            items.forEach { item in
                group.addTask {
                    try await loanService.renew(loan: item)
                }
            }

            var results = [Result<any LibraryCore.Loan, Error>]()


            for try await result in group {
                results.append(result)
            }

            try await group.waitForAll()

            return results
        }

        AppReviewService(userDefaults: .suite).increaseLatestSuccessfulRenewalCount(by: renewedItemResults.successCount)

        // Siri speaks the dialog where the snippet isn't seen, for example with AirPods, in CarPlay or with VoiceOver
        let viewModel = AppIntentRenewalResultView.ViewModel(results: renewedItemResults)
        return .result(dialog: IntentDialog(viewModel.dialog), view: AppIntentRenewalResultView(viewModel: viewModel))
    }

    @Parameter(title: "items to renew", description: "items to renew description")
    public var items: [ItemEntity]

    public static var openAppWhenRun: Bool = false

    // Keep it this way so that kids cannot renew item using Siri when they play with a locked device
    public static var authenticationPolicy: IntentAuthenticationPolicy = .requiresLocalDeviceAuthentication
}
