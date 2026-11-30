import XCTest

import LibraryCore
import LibraryUI
import Persistence

@testable import Search

final class SearchResultsAnnouncementTests: XCTestCase {

    func testMessagesInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The messages are only checked in English")

        XCTAssertEqual(SearchResultsAnnouncement(searchTerm: "Neuromancer", resultCount: 23).message, "23 results for Neuromancer.")
        XCTAssertEqual(SearchResultsAnnouncement(searchTerm: "Neuromancer", resultCount: 1).message, "1 result for Neuromancer.")
        XCTAssertEqual(SearchResultsAnnouncement(searchTerm: "Neuromancer", resultCount: 0).message, "No results for Neuromancer.")
    }

    @MainActor
    func testFinishedSearchAnnouncesTheNumberOfResults() async {
        let scraper = SearchScraperStub(pages: [.page(text: "Neuromancer", resultCount: 23, itemCount: 10, nextPageUrl: nil)])
        var announcements = [Announcement]()
        let viewModel = makeViewModel(scraper: scraper) { announcements.append(Announcement(message: $0, priority: $1)) }

        await viewModel.performSearch(for: "Neuromancer")

        XCTAssertEqual(viewModel.state, .results)
        XCTAssertEqual(announcements, [Announcement(message: SearchResultsAnnouncement(searchTerm: "Neuromancer", resultCount: 23).message, priority: .default)])
    }

    @MainActor
    func testSearchWithoutResultsIsAnnounced() async {
        let scraper = SearchScraperStub(pages: [.page(text: "xyz", resultCount: 0, itemCount: 0, nextPageUrl: nil)])
        var announcements = [Announcement]()
        let viewModel = makeViewModel(scraper: scraper) { announcements.append(Announcement(message: $0, priority: $1)) }

        await viewModel.performSearch(for: "xyz")

        XCTAssertEqual(announcements, [Announcement(message: SearchResultsAnnouncement(searchTerm: "xyz", resultCount: 0).message, priority: .default)])
    }

    @MainActor
    func testFailedSearchIsntAnnounced() async {
        let scraper = SearchScraperStub(pages: [])
        var announcements = [Announcement]()
        let viewModel = makeViewModel(scraper: scraper) { announcements.append(Announcement(message: $0, priority: $1)) }

        await viewModel.performSearch(for: "Neuromancer")

        XCTAssertTrue(viewModel.showsTechnicalError, "The technical error alert tells about the failure")
        XCTAssertEqual(viewModel.state, .idle)
        XCTAssertEqual(announcements, [])
    }

    @MainActor
    func testLoadingMoreResultsIsntAnnounced() async throws {
        let scraper = SearchScraperStub(pages: [
            .page(text: "Neuromancer", resultCount: 20, itemCount: 10, nextPageUrl: "https://example.com/page/2"),
            .page(text: "Neuromancer", resultCount: 20, itemCount: 10, nextPageUrl: nil)
        ])
        var announcements = [Announcement]()
        let viewModel = makeViewModel(scraper: scraper) { announcements.append(Announcement(message: $0, priority: $1)) }

        await viewModel.performSearch(for: "Neuromancer")
        // Scrolling to the fifth result from the end loads the next page.
        try await viewModel.loadMoreResultsIfNeeded(after: viewModel.searchResults[5])

        XCTAssertEqual(viewModel.searchResults.count, 20)
        XCTAssertEqual(announcements.count, 1, "Only the finished search is announced, not further pages")
    }

    @MainActor
    private func makeViewModel(scraper: SearchScraperStub, announce: @escaping @MainActor (String, AnnouncementPriority) -> Void) -> SearchSectionViewModel {
        let library = LibraryModel(name: "Central Library", subtitle: "Main branch", identifier: "abc")
        let dependencies = SearchDependencies(databaseConnection: nil,
                                              searchProvider: scraper,
                                              detailsProvider: DetailsProviderStub(),
                                              dataStackProvider: DataStackProvider())
        let coordinator = SearchSectionCoordinator(library: library, dependencies: dependencies)

        return SearchSectionViewModel(coordinator: coordinator,
                                      library: library,
                                      searchHistoryController: SearchHistoryController(),
                                      dependencies: dependencies,
                                      announce: announce)
    }
}

private struct Announcement: Equatable {
    let message: String
    let priority: AnnouncementPriority
}

/// Returns the given pages one after the other, and fails when there are no more.
private final class SearchScraperStub: SearchScraping {
    enum StubError: Error {
        case noMorePages
    }

    private var pages: [SearchResultList]

    init(pages: [SearchResultList]) {
        self.pages = pages
    }

    func search(text: String, in library: LibraryModel, nextPageUrl: String?) async throws -> SearchResultList {
        guard !pages.isEmpty else { throw StubError.noMorePages }

        return pages.removeFirst()
    }
}

private struct DetailsProviderStub: SearchResultDetailsProviding {
    struct Unsupported: Error {}

    func details(for url: URL?, in library: LibraryModel) async throws -> any SearchResultDescribing {
        throw Unsupported()
    }

    func status(availabilities: [Availability], in library: LibraryModel) -> AvailabilityStatus {
        .noneAvailable
    }
}

private extension SearchResultList {
    static func page(text: String, resultCount: UInt32, itemCount: Int, nextPageUrl: String?) -> SearchResultList {
        SearchResultList(text: text, nextPageUrl: nextPageUrl, resultCount: resultCount, items: (0..<itemCount).map { _ in
            let identifier = UUID().uuidString
            return SearchResultListItem(identifier: identifier, title: "Title \(identifier)", subtitle: nil, itemNumber: nil, detailUrl: nil, coverImageUrl: nil)
        })
    }
}
