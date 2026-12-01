import XCTest

import LibraryCore
@testable import Accounts

final class RefreshAnnouncementTests: XCTestCase {

    private let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Berlin")!
        return calendar
    }()

    private var now: Date {
        calendar.date(from: DateComponents(year: 2026, month: 11, day: 29, hour: 10))!
    }

    private func item(dueInDays days: Int) -> RenewableItem {
        RenewableItem(now: now,
                      title: "Title",
                      barcode: UUID().uuidString,
                      canRenew: true,
                      expirationDate: calendar.date(byAdding: .day, value: days, to: now)!,
                      expirationNotificationDate: nil) { _ in }
    }

    private func announcement(items: [RenewableItem], errors: [PaperErrorInternal] = [], daysThreshold: Int = 3) -> RefreshAnnouncement? {
        RefreshAnnouncement(result: .finished(hasChanges: true, renewableItems: items, returnedItems: [], errors: errors),
                            daysThreshold: daysThreshold,
                            now: now,
                            calendar: calendar)
    }

    func testWithoutLoans() {
        XCTAssertEqual(announcement(items: []), .updated)
    }

    func testWithoutLoansDueSoon() {
        XCTAssertEqual(announcement(items: [item(dueInDays: 4), item(dueInDays: 20)]), .updated)
    }

    func testCountsLoansDueWithinTheThresholdAndOverdueLoans() {
        let items = [item(dueInDays: -2), item(dueInDays: 0), item(dueInDays: 3), item(dueInDays: 4)]

        XCTAssertEqual(announcement(items: items), .updatedWithLoansDueSoon(count: 3, days: 3))
    }

    func testUsesTheGivenThreshold() {
        let items = [item(dueInDays: 1), item(dueInDays: 6)]

        XCTAssertEqual(announcement(items: items, daysThreshold: 7), .updatedWithLoansDueSoon(count: 2, days: 7))
    }

    func testNoAnnouncementWithErrors() {
        XCTAssertNil(announcement(items: [item(dueInDays: 1)], errors: [.accountUpdateFailed]))
    }

    func testNoAnnouncementForAFailedUpdate() {
        XCTAssertNil(RefreshAnnouncement(result: .error(.accountUpdateFailed), daysThreshold: 3, now: now, calendar: calendar))
    }

    func testMessagesInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(RefreshAnnouncement.updated.message, "Accounts updated.")
        XCTAssertEqual(RefreshAnnouncement.updatedWithLoansDueSoon(count: 1, days: 1).message, "Accounts updated. 1 loan due within 1 day.")
        XCTAssertEqual(RefreshAnnouncement.updatedWithLoansDueSoon(count: 2, days: 3).message, "Accounts updated. 2 loans due within 3 days.")
    }
}
