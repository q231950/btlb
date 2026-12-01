//
//  AccountsSectionViewModel.swift
//  Accounts
//
//  Created by Martin Kim Dung-Pham on 02.11.26.
//

import CoreData
import Foundation

import LibraryCore
import LibraryUI
import Persistence

@MainActor final class AccountsSectionViewModel: ObservableObject {
    @Published var isShowingErrors = false
    @Published private(set) var errors: [PaperErrorInternal] = []

    private let updateAccounts: @MainActor () async throws -> UpdateResult
    private let onLoanSelection: @MainActor (any LibraryCore.Loan, any LoanService) -> Void
    private let notificationDaysThreshold: @MainActor () -> Int
    private let announce: @MainActor (String) -> Void

    /// - Parameters:
    ///   - updateAccounts: updates all active accounts from their libraries
    ///   - onLoanSelection: shows the details of a loan, renewed and bookmarked with the given loan service
    ///   - notificationDaysThreshold: how many days before their due date loans count as due soon, from Settings
    ///   - announce: speaks a localized message with VoiceOver
    init(updateAccounts: @escaping @MainActor () async throws -> UpdateResult,
         onLoanSelection: @escaping @MainActor (any LibraryCore.Loan, any LoanService) -> Void,
         notificationDaysThreshold: @escaping @MainActor () -> Int = { Int(UserDefaults.suite.itemExpirationNotificationDaysThreshold) },
         announce: @escaping @MainActor (String) -> Void = { Announcer.announce($0) }) {
        self.updateAccounts = updateAccounts
        self.onLoanSelection = onLoanSelection
        self.notificationDaysThreshold = notificationDaysThreshold
        self.announce = announce
    }

    /// Updates all accounts and keeps the errors of the update, so they can be shown.
    ///
    /// Called when a person pulls to refresh. Without errors VoiceOver announces that the accounts were updated,
    /// with errors the error sheet opens instead.
    func refresh() async {
        var announcement: RefreshAnnouncement?

        do {
            let updateResult = try await updateAccounts()
            errors = updateResult.errors
            announcement = RefreshAnnouncement(result: updateResult, daysThreshold: notificationDaysThreshold())
        } catch let error as PaperErrorInternal {
            errors = [error]
        } catch {
            errors = [.unhandledError(error.localizedDescription)]
        }

        isShowingErrors = !errors.isEmpty

        if let announcement {
            announce(announcement.message)
        }
    }

    /// How many days before their due date loans count as due soon, for the "Due soon" rotor. The notification threshold from Settings,
    /// as in the refresh announcement.
    var dueSoonDaysThreshold: Int {
        notificationDaysThreshold()
    }

    func show(_ loan: any LibraryCore.Loan, loanService: any LoanService) {
        onLoanSelection(loan, loanService)
    }

    /// Creates the view model of the editor of an account.
    ///
    /// View models of the same account are equal, so a person stays in the editor while the list behind it updates.
    /// - Parameters:
    ///   - account: the identifier of the account to edit
    ///   - dataStackProvider: provides the context the account is edited in
    ///   - accountService: loads and deletes the account
    ///   - accountCredentialStore: holds the password of the account
    ///   - accountActivating: activates the account after a person signed in
    func accountEditViewModel(for account: NSManagedObjectID,
                              dataStackProvider: DataStackProviding,
                              accountService: LocalAccountService,
                              accountCredentialStore: AccountCredentialStoring,
                              accountActivating: AccountActivating) -> AccountEditViewModel {
        AccountEditViewModel(accountService: accountService,
                             accountCredentialStore: accountCredentialStore,
                             accountActivating: accountActivating,
                             managedObjectContext: dataStackProvider.foregroundManagedObjectContext,
                             managedObjectId: account,
                             dataStackProvider: dataStackProvider)
    }
}
