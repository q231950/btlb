//
//  AccountLoansRows.swift
//
//
//  Created by Martin Kim Dung-Pham on 26.11.22.
//

import Foundation
import SwiftUI
import CoreData

import AccessibilityIdentifiers
import BTLBSettings
import LibraryCore
import LibraryUI
import Localization
import Persistence

/// The loans of a single account, one row per loan, to be placed inside a list section.
public struct AccountLoansRows: View {
    private let onLoanSelection: (Persistence.Loan) -> Void
    @FetchRequest private var loans: FetchedResults<Persistence.Loan>

    /// - Parameters:
    ///   - objectId: the managed object identifier of the account whose loans are shown
    ///   - onLoanSelection: called with the loan a person taps
    public init(account objectId: NSManagedObjectID, onLoanSelection: @escaping (Persistence.Loan) -> Void) {
        self.onLoanSelection = onLoanSelection
        _loans = FetchRequest(
            sortDescriptors: [SortDescriptor(\.loanExpiryDate, order: .forward),
                              SortDescriptor(\.loanTitle, order: .forward)],
            predicate: NSPredicate(format: "loanAccount == %@", objectId)
        )
    }

    public var body: some View {
        ForEach(loans) { loan in
            LoanRow(loan: loan) {
                onLoanSelection(loan)
            }
        }
    }
}

/// A loan in the list. Besides opening the detail, VoiceOver offers the actions "Renew" and "Add bookmark" / "Remove bookmark",
/// so a loan can be renewed or bookmarked from the list. Sighted people see no difference.
private struct LoanRow: View {
    let loan: Persistence.Loan
    let onSelection: () -> Void

    @Environment(\.loanService) private var loanService: any LoanService
    @State private var isBookmarked = false
    @State private var showsRenewalConfirmation = false

    var body: some View {
        Button(action: onSelection) {
            LoanItemView(loan.objectID)
        }
        .accessibilityIdentifier(AccessibilityIdentifier.Accounts.loanRow(barcode: loan.barcode))
        .accessibilityActions {
            if loan.canRenew {
                Button(Localization.localized("loan row action renew")) {
                    showsRenewalConfirmation = true
                }
            }

            Button(LoanRowBookmarkAction(isBookmarked: isBookmarked).name) {
                Task {
                    await toggleBookmark()
                }
            }
        }
        // The same question as in the loan detail, a renewal can't be undone.
        .confirmationDialog(Localization.Detail.renewalConfirmationTitle, isPresented: $showsRenewalConfirmation) {
            Button {
                Task {
                    await renew()
                }
            } label: {
                Text(Localization.Detail.renewalConfirmationRenewButtonTitle)
            }

            Button(role: .cancel) {
                showsRenewalConfirmation = false
            } label: {
                Text(Localization.Detail.renewalConfirmationCancelButtonTitle)
            }
        }
        .task(id: loan.objectID) {
            isBookmarked = (try? await loanService.isBookmarked(identifier: loan.barcode, title: loan.title)) ?? false
        }
    }

    /// Renews like the loan detail does, which also announces the result: "Renewed. Now due ..." or that the renewal failed.
    @MainActor private func renew() async {
        let viewModel = LoanViewModel(loanService: loanService,
                                      appReviewService: BTLBSettings.AppReviewService(userDefaults: .suite),
                                      notificationScheduler: NotificationScheduler(),
                                      loan: loan)
        try? await viewModel.renew()
    }

    @MainActor private func toggleBookmark() async {
        do {
            isBookmarked = try await loanService.toggleBookmarked(loan)
            Announcer.announce(LoanRowBookmarkAction.announcement(isBookmarked: isBookmarked))
        } catch {
            print("\(error.localizedDescription)")
        }
    }
}

#Preview {
    List {
        AccountLoansRows(account: NSManagedObjectID()) { _ in

        }
    }
}
