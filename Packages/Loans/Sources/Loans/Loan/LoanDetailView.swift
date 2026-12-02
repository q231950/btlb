//
//  LoanDetail.swift
//  
//
//  Created by Martin Kim Dung-Pham on 18.08.22.
//

import Foundation
import StoreKit
import SwiftUI

import AccessibilityIdentifiers
import BTLBSettings
import LibraryCore
import LibraryUI
import Localization
import Utilities

public struct LoanDetailView<ViewModel: LibraryCore.LoanViewModel>: View {

    @ObservedObject private var viewModel: ViewModel
    @Environment(\.requestReview) private var requestReview

    public init(_ viewModel: ViewModel) {
        self.viewModel = viewModel
    }

    public var body: some View {
        GeometryReader { proxy in
            ScrollView(.vertical) {
                ExpirationNotificationView(viewModel.notificationDescription)

                if let url = viewModel.loan.iconUrl, !url.isEmpty {
                    BlurredAsyncImage(edgeLength: proxy.size.width, url: URL(string: url)) { _ in
                        EmptyView()
                    }
                    // Decoration, the title follows. Without a label VoiceOver would read the cover twice, or just "image".
                    .accessibilityHidden(true)
                }

                HStack {
                    Text("\(viewModel.loan.title) - \(viewModel.loan.subtitle)")
                        .font(.headline)
                        .padding(20)
                        // Read as "Title, subtitle" instead of with a dash, and a heading to jump to.
                        .accessibilityLabel(titleAccessibilityLabel)
                        .accessibilityAddTraits(.isHeader)

                    Spacer()
                }

                PairView(key: "Loaned until".localized,
                         value: viewModel.loan.dueDate.formatted(date: .long, time: .omitted),
                         status: DueStatus(dueDate: viewModel.loan.dueDate).text)

                PairView(key: "Prolonged".localized, value: "\(viewModel.loan.renewalCount)")

                PairView(key: "Reservations".localized, value: viewModel.lockedByPreorderDescription)

                // A missing volume has no row, a placeholder like "n\a" would be read as "n backslash a".
                if let volume = viewModel.loan.volume, !volume.isEmpty {
                    PairView(key: "Volume No.".localized, value: volume)
                }
                PairView(key: "Barcode".localized, value: viewModel.loan.barcode)

                PairView(key: "Shelf Mark".localized, value: viewModel.loan.shelfmark)

                ForEach(viewModel.loan.infos) {
                    PairView(key: $0.title.localized, value: $0.value)
                }
            }
            .navigationBarTitleDisplayMode(.large)
            .navigationTitle(viewModel.loan.title)
            .toolbar {
#if swift(>=6.2)
                if #available(iOS 26.0, *) {
                    toolbarContent
                } else {
#endif
                    legacyToolbarContent
#if swift(>=6.2)
                }
                #endif
            }
            .onAppear {
                viewModel.updateAsyncProperties()
            }
            .perform(requestReview, onChangeOf: $viewModel.shouldRequestAppReview)
        }
    }

    @ToolbarContentBuilder private var legacyToolbarContent: some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) {
            bookmarkButton
        }

        ToolbarItem(placement: .topBarLeading) {
            ProgressButton(state: viewModel.progressButtonState) {
                viewModel.showsRenewalConfirmation = true
            }
            .accessibilityLabel(Text(renewButtonAccessibilityLabel))
            .accessibilityValue(renewButtonAccessibilityValue)
            // One name to say with Voice Control, while the label changes to "renewed" or "not renewable".
            .accessibilityInputLabels([Text("renew button input label", bundle: .module)])
            .accessibilityIdentifier(AccessibilityIdentifier.LoanDetail.renew)
            .disabled(!viewModel.loan.canRenew)
            .confirmationDialog(Localization.Detail.renewalConfirmationTitle, isPresented: $viewModel.showsRenewalConfirmation) {
                Button(action: {
                    Task {
                        try await viewModel.renew()
                    }
                }, label: {
                    Text(Localization.Detail.renewalConfirmationRenewButtonTitle)
                })

                Button(role: .cancel, action: {
                    viewModel.showsRenewalConfirmation = false
                }, label: {
                    Text(Localization.Detail.renewalConfirmationCancelButtonTitle)
                })
            }
        }
    }

#if swift(>=6.2)
    @available(iOS 26.0, *)
    @ToolbarContentBuilder private var toolbarContent: some ToolbarContent {

        ToolbarItem(placement: .topBarLeading) {
            bookmarkButton
        }

        ToolbarSpacer(.fixed)

        ToolbarItem(placement: .topBarLeading) {
            ProgressButton(state: viewModel.progressButtonState) {
                viewModel.showsRenewalConfirmation = true
            }
            .accessibilityLabel(Text(renewButtonAccessibilityLabel))
            .accessibilityValue(renewButtonAccessibilityValue)
            // One name to say with Voice Control, while the label changes to "renewed" or "not renewable".
            .accessibilityInputLabels([Text("renew button input label", bundle: .module)])
            .accessibilityIdentifier(AccessibilityIdentifier.LoanDetail.renew)
            .disabled(!viewModel.loan.canRenew)
            .confirmationDialog(Localization.Detail.renewalConfirmationTitle, isPresented: $viewModel.showsRenewalConfirmation) {
                Button(action: {
                    Task {
                        try await viewModel.renew()
                    }
                }, label: {
                    Text(Localization.Detail.renewalConfirmationRenewButtonTitle)
                })

                Button(role: .cancel, action: {
                    viewModel.showsRenewalConfirmation = false
                }, label: {
                    Text(Localization.Detail.renewalConfirmationCancelButtonTitle)
                })
            }
        }

        ToolbarSpacer(.flexible)

        ToolbarItem(placement: .topBarTrailing) {
                Button(action: {
                    Task {
                        await MainActor.run {
                            dismiss()
                        }
                    }
                }) {
                    Text("Done".localized)
                }
                .accessibilityIdentifier(AccessibilityIdentifier.LoanDetail.done)
            }
    }
    #endif

    /// A toggle with a stable name, so VoiceOver says "Bookmark, toggle, on" and speaks the new state itself.
    @ViewBuilder private var bookmarkButton: some View {
        Button {
            Task {
                await viewModel.toggleBookmarked()
            }
        } label: {
            Image(systemName: viewModel.isBookmarked ? "bookmark.fill" : "bookmark")
        }
        .accessibilityIdentifier(AccessibilityIdentifier.Detail.bookmark)
        .accessibilityLabel(Text(Localization.Loans.Accessibility.bookmark))
        // lint: allow no input labels, one word: "Lesezeichen"
        .accessibilityAddTraits(viewModel.isBookmarked ? [.isToggle, .isSelected] : [.isToggle])
    }

    /// "Title, subtitle", the subtitle only if there is one.
    private var titleAccessibilityLabel: String {
        [viewModel.loan.title, viewModel.loan.subtitle].filter { !$0.isEmpty }.joined(separator: ", ")
    }

    private var renewButtonAccessibilityLabel: LocalizedStringKey {
        if case ProgressButtonState.success = viewModel.progressButtonState {
            return LocalizedStringKey(Localization.Loans.Accessibility.renewed)
        } else if viewModel.loan.canRenew {
            return LocalizedStringKey(Localization.Loans.Accessibility.renew)
        } else {
            return LocalizedStringKey(Localization.Loans.Accessibility.notRenewable)
        }
    }

    /// Says that the last renewal failed, the button only turns red otherwise. Empty, and not read, in every other state.
    private var renewButtonAccessibilityValue: String {
        if case ProgressButtonState.failure = viewModel.progressButtonState {
            return Localization.Loans.Accessibility.renewalFailed
        } else {
            return ""
        }
    }
}

struct RequestAppReviewViewModifier: ViewModifier {
    @Binding var shouldRequestAppReview: Bool
    var action: RequestReviewAction

    private var appReviewService: LibraryCore.AppReviewService {
        BTLBSettings.AppReviewService(userDefaults: .suite)
    }

    func body(content: Content) -> some View {
        if #available(iOS 17.0, *) {
            return content
                .onChange(of: shouldRequestAppReview) { oldValue, newValue in
                    if newValue == true && appReviewService.shouldRequestAppReview {
                        action()
                        appReviewService.resetAppReviewRequestIndicators()
                    }
                }
        } else {
            return content
                .onChange(of: shouldRequestAppReview, perform: { value in
                    if value == true && appReviewService.shouldRequestAppReview {
                        action()
                        appReviewService.resetAppReviewRequestIndicators()
                    }
            })
        }
    }
}

extension View {
    func perform(_ action: RequestReviewAction, onChangeOf value: Binding<Bool>) -> some View {
        self.modifier(RequestAppReviewViewModifier(shouldRequestAppReview: value, action: action))
    }
}

//#Preview {
//    Text("Hello, world!")
//        .modifier(OnChangeViewModifier(shouldRequestAppReview: .constant(true), action: RequestReviewAction))
//}

#if DEBUG
import LibraryCore

struct NotificationSchedulerMock: NotificationScheduling {

    func authorized() async -> Bool {
        true
    }

    func shouldScheduleNotifications(notificationsEnabled: Bool) async -> Bool {
        true
    }

    public func hasDeliveredAccountUpdateNotification() async  -> Bool {
        false
    }

    func scheduleNotification(for: LibraryCore.NotificationType, index: Int?) async {
        // does nothing when scheduling
    }

    func pendingNotificationTriggerDate(for barcode: String) async -> Date? {
        scheduledNotificationDates[barcode]
    }

    func removeAllNotifications() async {
    }

    func removeAllNotifications(for types: [NotificationType]) async {
    }

    func removeStatusNotifications(for items: [LibraryCore.RenewableItem]) async {
    }

    var scheduledNotificationDates: [String: Date]
}

class LoanStub: Loan {
    static func == (lhs: LoanStub, rhs: LoanStub) -> Bool {
        lhs.barcode == rhs.barcode
    }

    func hash(into hasher: inout Hasher) {
        hasher.combine(barcode)
    }

    static let stub1 = LoanStub(libraryIdentifier: "HAMBURG_PUBLIC",
                                title: "Snow Crash",
                                subtitle: "When the computer crashed and wrote gibberish into the bitmap, the result was something that looked vaguely like static on a broken television set—a 'snow crash'",
                                dueDate: .distantFuture,
                                shelfmark: "SNO",
                                iconUrl: "https://www.hugendubel.info/annotstream/9783104913384/COP",
                                renewalCount: 1,
                                canRenew: true,
                                renewalToken: nil,
                                lockedByPreorder: true,
                                barcode: "123456789",
                                infos: [Info(title: "Language", value: "English")])

    internal init(
        libraryIdentifier: String,
        author: String? = nil,
        title: String,
        subtitle: String,
        dueDate: Date,
        shelfmark: String,
        iconUrl: String? = nil,
        renewalCount: Int,
        canRenew: Bool,
        renewalToken: String?,
        lockedByPreorder: Bool,
        volume: String? = nil,
        barcode: String,
        infos: [LibraryCore.Info],
        notificationScheduledDate: Date? = nil
    ) {
        self.libraryIdentifier = libraryIdentifier
        self.author = author
        self.title = title
        self.subtitle = subtitle
        self.dueDate = dueDate
        self.shelfmark = shelfmark
        self.iconUrl = iconUrl
        self.renewalCount = renewalCount
        self.canRenew = canRenew
        self.renewalToken = renewalToken
        self.lockedByPreorder = lockedByPreorder
        self.volume = volume
        self.barcode = barcode
        self.infos = infos
        self.notificationScheduledDate = notificationScheduledDate
    }

    var libraryIdentifier: String

    var author: String?

    var title: String

    var subtitle: String

    var dueDate: Date

    var shelfmark: String

    var iconUrl: String?

    var renewalCount: Int

    var canRenew: Bool

    var renewalToken: String?

    var lockedByPreorder: Bool

    var volume: String?

    var barcode: String

    var infos: [LibraryCore.Info]

    var notificationScheduledDate: Date?
}

#Preview {
    NavigationStack {
        let viewModel = LoanViewModel(loanService: EnvironmentNoopLoanService.shared, 
                                      appReviewService: BTLBSettings.AppReviewService(userDefaults: UserDefaults.suite),
                                      notificationScheduler: NotificationSchedulerMock(scheduledNotificationDates: ["123456789": .now]),
                                      loan: LoanStub.stub1)
        viewModel.showsRenewalConfirmation = false
        
        return LoanDetailView(viewModel)
    }
}
#endif
