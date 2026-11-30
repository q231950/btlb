import XCTest
@testable import Loans

final class DueStatusTests: XCTestCase {

    private let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "Europe/Berlin")!
        return calendar
    }()

    /// Late in the evening, so a due date early the next morning is still "tomorrow" and not "today".
    private var now: Date {
        calendar.date(from: DateComponents(year: 2026, month: 11, day: 29, hour: 22, minute: 30))!
    }

    private func date(daysFromNow days: Int, hour: Int = 0) -> Date {
        let day = calendar.date(byAdding: .day, value: days, to: calendar.startOfDay(for: now))!
        return calendar.date(bySettingHour: hour, minute: 0, second: 0, of: day)!
    }

    private func status(daysFromNow days: Int, hour: Int = 0) -> DueStatus {
        DueStatus(dueDate: date(daysFromNow: days, hour: hour), now: now, calendar: calendar)
    }

    func testOverdueByOneDay() {
        XCTAssertEqual(status(daysFromNow: -1), .overdue(days: 1))
    }

    func testOverdueBySeveralDays() {
        XCTAssertEqual(status(daysFromNow: -12, hour: 23), .overdue(days: 12))
    }

    func testDueTodayEarlierThanNow() {
        XCTAssertEqual(status(daysFromNow: 0, hour: 0), .dueToday)
    }

    func testDueTodayLaterThanNow() {
        XCTAssertEqual(status(daysFromNow: 0, hour: 23), .dueToday)
    }

    func testDueTomorrow() {
        XCTAssertEqual(status(daysFromNow: 1, hour: 1), .dueTomorrow)
    }

    func testDueInTwoDays() {
        XCTAssertEqual(status(daysFromNow: 2), .dueIn(days: 2))
    }

    func testDueInSeveralDaysAcrossTheEndOfDaylightSavingTime() {
        let summer = calendar.date(from: DateComponents(year: 2026, month: 10, day: 20, hour: 9))!
        let autumn = calendar.date(from: DateComponents(year: 2026, month: 11, day: 3, hour: 9))!

        XCTAssertEqual(DueStatus(dueDate: autumn, now: summer, calendar: calendar), .dueIn(days: 14))
    }

    func testOverdueAndDueTodayAreAlwaysDueSoon() {
        XCTAssertTrue(DueStatus.overdue(days: 30).isDueSoon(withinDays: 0))
        XCTAssertTrue(DueStatus.dueToday.isDueSoon(withinDays: 0))
    }

    func testDueSoonWithinTheThreshold() {
        XCTAssertTrue(DueStatus.dueTomorrow.isDueSoon(withinDays: 1))
        XCTAssertTrue(DueStatus.dueIn(days: 3).isDueSoon(withinDays: 3))
    }

    func testNotDueSoonAfterTheThreshold() {
        XCTAssertFalse(DueStatus.dueTomorrow.isDueSoon(withinDays: 0))
        XCTAssertFalse(DueStatus.dueIn(days: 4).isDueSoon(withinDays: 3))
    }

    func testEveryStatusHasAText() {
        let statuses: [DueStatus] = [.overdue(days: 1), .overdue(days: 3), .dueToday, .dueTomorrow, .dueIn(days: 2), .dueIn(days: 12)]

        for status in statuses {
            XCTAssertFalse(status.text.isEmpty)
            XCTAssertFalse(status.text.hasPrefix("loan due status"), "\(status) isn't localized: \(status.text)")
        }
    }

    func testTextsInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The texts are only checked in English")

        XCTAssertEqual(DueStatus.overdue(days: 1).text, "Overdue by 1 day")
        XCTAssertEqual(DueStatus.overdue(days: 3).text, "Overdue by 3 days")
        XCTAssertEqual(DueStatus.dueToday.text, "Due today")
        XCTAssertEqual(DueStatus.dueTomorrow.text, "Due tomorrow")
        XCTAssertEqual(DueStatus.dueIn(days: 12).text, "Due in 12 days")
    }
}
