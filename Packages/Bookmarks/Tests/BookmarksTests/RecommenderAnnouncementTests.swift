import XCTest

import LibraryCore
import LibraryUI
@testable import Bookmarks

final class RecommenderAnnouncementTests: XCTestCase {

    func testAnErrorIsAnnouncedWithHighPriority() {
        let announcement = RecommenderAnnouncement(recommendation: nil, errorMessage: "Something went wrong.")

        XCTAssertEqual(announcement, .failed(message: "Something went wrong."))
        XCTAssertEqual(announcement?.message, "Something went wrong.")
        XCTAssertEqual(announcement?.priority, .high)
    }

    func testAnErrorWinsOverOldRecommendations() {
        let announcement = RecommenderAnnouncement(recommendation: Self.recommendation, errorMessage: "Something went wrong.")

        XCTAssertEqual(announcement, .failed(message: "Something went wrong."))
    }

    func testNoRecommendationsAreAnnounced() {
        XCTAssertEqual(RecommenderAnnouncement(recommendation: nil, errorMessage: nil), .noRecommendations)
        XCTAssertEqual(RecommenderAnnouncement(recommendation: Recommendation(recommendations: []), errorMessage: nil), .noRecommendations)
        XCTAssertEqual(RecommenderAnnouncement.noRecommendations.priority, .default)
    }

    func testRecommendationsAreNotAnnounced() {
        XCTAssertNil(RecommenderAnnouncement(recommendation: Self.recommendation, errorMessage: nil),
                     "Focus moves to the first recommendation instead")
    }

    func testNoRecommendationsInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(RecommenderAnnouncement.noRecommendations.message, "No recommendations found.")
    }

    // MARK: View model

    @MainActor func testLoadingAnnouncesAnError() async {
        let announcements = AnnouncementRecorder()
        let viewModel = viewModel(recommender: RecommenderStub(result: .failure(RecommenderError.rateLimited)), announcements: announcements)

        await viewModel.loadRecommendations()

        XCTAssertEqual(announcements.messages, [RecommenderError.rateLimited.localizedDescription])
        XCTAssertEqual(announcements.priorities, [.high])
    }

    @MainActor func testLoadingWithoutTitlesAnnouncesTheError() async {
        let announcements = AnnouncementRecorder()
        let viewModel = viewModel(recommender: RecommenderStub(result: .success(Self.recommendation)), titles: [], announcements: announcements)

        await viewModel.loadRecommendations()

        XCTAssertEqual(announcements.messages, [RecommenderError.noTitles.localizedDescription])
        XCTAssertEqual(announcements.priorities, [.high])
    }

    @MainActor func testLoadingAnnouncesNoRecommendations() async {
        let announcements = AnnouncementRecorder()
        let viewModel = viewModel(recommender: RecommenderStub(result: .success(Recommendation(recommendations: []))), announcements: announcements)

        await viewModel.loadRecommendations()

        XCTAssertEqual(announcements.messages, [RecommenderAnnouncement.noRecommendations.message])
        XCTAssertEqual(announcements.priorities, [.default])
    }

    @MainActor func testLoadingRecommendationsAnnouncesNothing() async {
        let announcements = AnnouncementRecorder()
        let viewModel = viewModel(recommender: RecommenderStub(result: .success(Self.recommendation)), announcements: announcements)

        await viewModel.loadRecommendations()

        XCTAssertEqual(viewModel.recommendation, Self.recommendation)
        XCTAssertTrue(announcements.messages.isEmpty)
    }

    // MARK: Helpers

    static var recommendation: Recommendation {
        Recommendation(recommendations: [BookRecommendation(title: "Neuromancer", author: "William Gibson")])
    }

    @MainActor private func viewModel(recommender: RecommenderProtocol, titles: [String] = ["Snow Crash"], announcements: AnnouncementRecorder) -> AiRecommenderViewModel {
        AiRecommenderViewModel(recommender, titles: titles, onRecommendationSelection: { _, _, _ in }) { message, priority in
            announcements.messages.append(message)
            announcements.priorities.append(priority)
        }
    }
}

/// Keeps what was announced with VoiceOver.
@MainActor final class AnnouncementRecorder {
    var messages: [String] = []
    var priorities: [AnnouncementPriority] = []
}

/// Answers with the given recommendations or error.
private struct RecommenderStub: RecommenderProtocol {
    let result: Result<Recommendation, Error>

    var isAvailable: Bool { true }

    @MainActor func recommendations(for titles: [String]) async throws -> Recommendation {
        try result.get()
    }
}
