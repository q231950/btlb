//
//  AiRecommenderCoordinator.swift
//  Bookmarks
//
//  Created by Martin Kim Dung-Pham on 01.07.25.
//

import SwiftUI
import ArchitectureX

import LibraryCore
import LibraryUI
import Libraries
import Utilities
import Persistence

@MainActor class AiRecommenderCoordinator: @MainActor Coordinator {
    var router: Router?

    let recommender: RecommenderProtocol
    let bookmarks: [any LibraryCore.Bookmark]

    init(recommender: RecommenderProtocol, bookmarks: [any LibraryCore.Bookmark]) {
        self.recommender = recommender
        self.bookmarks = bookmarks
    }

    @MainActor var contentView: some View {
        AiRecommenderView(viewModel: AiRecommenderViewModel(recommender, titles: bookmarks.compactMap { $0.bookmarkTitle }) { recommendation, bookRecommendation, coordinatorProvider in

            self.transition(to: coordinatorProvider.coordinator(for: .search(query: bookRecommendation.title)), style: .present(modalInPresentation: false))
        })
    }
}

class AiRecommenderViewModel: ObservableObject {
    let recommender: RecommenderProtocol
    let titles: [String]
    let onRecommendationSelection: (Recommendation?, BookRecommendation, CoordinatorProviding) -> Void

    @Published var recommendation: Recommendation?
    @Published var isLoading = true
    @Published var errorMessage: String?
    private let announce: @MainActor (String, AnnouncementPriority) -> Void

    /// - Parameters:
    ///   - announce: speaks a localized message with VoiceOver, for example an error that replaces the loading text
    init(_ recommender: RecommenderProtocol,
         titles: [String],
         onRecommendationSelection: @escaping (Recommendation?, BookRecommendation, CoordinatorProviding) -> Void,
         announce: @escaping @MainActor (String, AnnouncementPriority) -> Void = { Announcer.announce($0, priority: $1) }) {
        self.recommender = recommender
        self.titles = titles
        self.announce = announce
        self.onRecommendationSelection = onRecommendationSelection
    }

    /// Loads the recommendations. An error or an empty result is shown in place of the loading text, so it is
    /// also announced; when there are recommendations the view moves focus to the first one.
    @MainActor
    func loadRecommendations() async {
        guard !titles.isEmpty else {
            errorMessage = RecommenderError.noTitles.localizedDescription
            isLoading = false
            announceResult()
            return
        }

        isLoading = true
        errorMessage = nil

        do {
            recommendation = try await recommender.recommendations(for: titles)
        } catch let error as RecommenderError {
            errorMessage = error.localizedDescription
        } catch {
            errorMessage = RecommenderError.failed.localizedDescription
        }

        isLoading = false
        announceResult()
    }

    @MainActor private func announceResult() {
        guard let announcement = RecommenderAnnouncement(recommendation: recommendation, errorMessage: errorMessage) else { return }

        announce(announcement.message, announcement.priority)
    }
}

struct AiRecommenderView: View {
    @ObservedObject var viewModel: AiRecommenderViewModel
    @Environment(\.openURL) private var openURL
    @Environment(\.coordinatorProvider) private var coordinatorProvider
    @AccessibilityFocusState private var focusedRecommendation: BookRecommendation?

    var body: some View {
        VStack {
            if viewModel.isLoading {
                loadingView
            } else if let errorMessage = viewModel.errorMessage {
                errorView(message: errorMessage)
            } else if (viewModel.recommendation?.recommendations ?? []).isEmpty {
                emptyRecommendationsView
            } else {
                recommendationsView
            }
        }
        .navigationTitle("Recommender Title".localized(bundle: .module))
        .task {
            await viewModel.loadRecommendations()
        }
    }

    @ViewBuilder private var loadingView: some View {
        // One element, so VoiceOver reads "Loading recommendations…" with the progress, not two stops.
        VStack {
            ProgressView()
                .padding()
            Text("Loading recommendations…", bundle: .module)
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var recommendationsView: some View {
        List {
            Section {
                ForEach(viewModel.recommendation?.recommendations ?? [], id: \.self) { recommendation in
                    Button(action: {
                        viewModel.onRecommendationSelection(viewModel.recommendation, recommendation, coordinatorProvider)
                    }) {
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(recommendation.title)
                                    .font(.headline)
                                    .frame(maxWidth: .infinity, alignment: .leading)

                                Text(recommendation.author)
                                    .font(.subheadline)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            }

                            Image(systemName: "text.page.badge.magnifyingglass")
                                .foregroundColor(.secondary)
                                .accessibilityHidden(true)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityFocused($focusedRecommendation, equals: recommendation)
                }
            } footer: {
                Text("Recommendation Result Description", bundle: .module)
                    .font(.footnote)
            }
        }
        .task {
            // The list replaces the loading text in place, so VoiceOver focus moves to the first recommendation (R7).
            // The short wait lets the list reach the accessibility tree before focus is set.
            try? await Task.sleep(for: .milliseconds(500))
            focusedRecommendation = viewModel.recommendation?.recommendations.first
        }
    }

    @ViewBuilder private var emptyRecommendationsView: some View {
        Text("No recommendations found", bundle: .module)
            .padding()
    }

    private func errorView(message: String) -> some View {
        VStack(spacing: 16) {
            Image(systemName: "exclamationmark.triangle")
                .font(.largeTitle)
                .foregroundColor(.orange)
                .accessibilityHidden(true)
            Text(message)
                .multilineTextAlignment(.center)
        }
        .padding()
    }
}

#Preview {
    AiRecommenderView(viewModel: AiRecommenderViewModel(MockRecommender(), titles: ["a", "b"]) {
        _, _, _ in
    })
}

private class MockRecommender: RecommenderProtocol {
    func recommendations(for titles: [String]) async throws -> Recommendation {
        Recommendation(recommendations: [
            BookRecommendation(title: "Title 1", author: "Author 1"),
            BookRecommendation(title: "Title 2 This is long an longer and longer", author: "Author 2"),
            BookRecommendation(title: "Title 3", author: "Author 3 this is a veeery long author name"),
        ])
    }
}
