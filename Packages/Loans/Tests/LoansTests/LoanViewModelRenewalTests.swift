import CoreData
import XCTest

import LibraryCore
import LibraryUI
@testable import Loans

final class LoanViewModelRenewalTests: XCTestCase {

    @MainActor func testRenewalThatThrowsFailsAndStopsSpinning() async throws {
        let announcements = AnnouncementRecorder()
        let viewModel = viewModel(renewing: .throwing, announcements: announcements)

        try await viewModel.renew()

        XCTAssertEqual(viewModel.progressButtonState, .failure(systemImageName: "exclamationmark.arrow.triangle.2.circlepath"))
        XCTAssertEqual(announcements.messages, [RenewalAnnouncement.failed.message])
        XCTAssertEqual(announcements.priorities, [.high])
    }

    @MainActor func testFailedRenewalAnnouncesTheFailure() async throws {
        let announcements = AnnouncementRecorder()
        let viewModel = viewModel(renewing: .failing, announcements: announcements)

        try await viewModel.renew()

        XCTAssertEqual(viewModel.progressButtonState, .failure(systemImageName: "exclamationmark.arrow.triangle.2.circlepath"))
        XCTAssertEqual(announcements.messages, [RenewalAnnouncement.failed.message])
        XCTAssertEqual(announcements.priorities, [.high])
    }

    @MainActor func testSuccessfulRenewalAnnouncesTheNewDueDate() async throws {
        let newDueDate = Date(timeIntervalSinceReferenceDate: 820_000_000)
        let announcements = AnnouncementRecorder()
        let viewModel = viewModel(renewing: .succeeding(newDueDate: newDueDate), announcements: announcements)

        try await viewModel.renew()

        XCTAssertEqual(viewModel.progressButtonState, .success(systemImageName: "checkmark.circle"))
        XCTAssertEqual(viewModel.loan.dueDate, newDueDate)
        XCTAssertEqual(announcements.messages, [RenewalAnnouncement.renewed(newDueDate: newDueDate).message])
        XCTAssertEqual(announcements.priorities, [.default])
    }

    func testAnnouncementsInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")
        let newDueDate = Date(timeIntervalSinceReferenceDate: 820_000_000)

        XCTAssertEqual(RenewalAnnouncement.renewed(newDueDate: newDueDate).message,
                       "Renewed. Now due \(newDueDate.formatted(date: .long, time: .omitted)).")
        XCTAssertEqual(RenewalAnnouncement.failed.message, "Renewal failed.")
    }

    // MARK: Helpers

    @MainActor private func viewModel(renewing outcome: RenewingLoanServiceStub.Outcome, announcements: AnnouncementRecorder) -> Loans.LoanViewModel {
        Loans.LoanViewModel(loanService: RenewingLoanServiceStub(outcome: outcome),
                            appReviewService: AppReviewServiceStub(),
                            notificationScheduler: NotificationSchedulerMock(scheduledNotificationDates: [:]),
                            loan: Self.loan(dueDate: .now)) { message, priority in
            announcements.messages.append(message)
            announcements.priorities.append(priority)
        }
    }

    static func loan(dueDate: Date) -> LoanStub {
        LoanStub(libraryIdentifier: "HAMBURG_PUBLIC",
                 title: "Snow Crash",
                 subtitle: "",
                 dueDate: dueDate,
                 shelfmark: "SNO",
                 renewalCount: 0,
                 canRenew: true,
                 renewalToken: nil,
                 lockedByPreorder: false,
                 barcode: "123456789",
                 infos: [])
    }
}

/// Keeps what was announced with VoiceOver.
@MainActor private final class AnnouncementRecorder {
    var messages: [String] = []
    var priorities: [AnnouncementPriority] = []
}

/// Renews a loan with the given outcome.
private final class RenewingLoanServiceStub: LoanService {
    enum Outcome {
        case succeeding(newDueDate: Date)
        case failing
        case throwing
    }

    private struct RenewalError: Error {}

    private let outcome: Outcome

    init(outcome: Outcome) {
        self.outcome = outcome
    }

    @MainActor func renew(loan: any Renewable) async throws -> Result<any LibraryCore.Loan, Error> {
        switch outcome {
        case .succeeding(let newDueDate):
            return .success(LoanViewModelRenewalTests.loan(dueDate: newDueDate))
        case .failing:
            return .failure(RenewalError())
        case .throwing:
            throw RenewalError()
        }
    }

    func initiateUpdate(forAccount accountID: NSManagedObjectID, accountIdentifier temporaryAccountIdentifier: String?, password temporaryPassword: String?, libraryProvider: Any) async throws {}

    @MainActor func isBookmarked(identifier: String?, title: String?) async throws -> Bool { false }

    @MainActor func toggleBookmarked(_ loan: any LibraryCore.Loan) async throws -> Bool { false }

    func nextReturnDate() async -> Date { .now }
}

/// Never asks for a review.
private struct AppReviewServiceStub: AppReviewService {
    var shouldRequestAppReview: Bool { false }
    func resetAppReviewRequestIndicators() {}
    func increaseLatestSuccessfulRenewalCount(by count: Int) {}
    func increaseLatestAppLaunchCount(by count: Int) {}
}
