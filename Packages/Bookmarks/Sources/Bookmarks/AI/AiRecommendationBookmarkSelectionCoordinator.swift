//
//  AiCoordinator.swift
//  Bookmarks
//
//  Created by Martin Kim Dung-Pham on 06.06.25.
//
import SwiftUI
import ArchitectureX

import AccessibilityIdentifiers
import LibraryCore
import LibraryUI
import Localization

@MainActor class AiRecommendationBookmarkSelectionCoordinator: @MainActor Coordinator {
    var router: Router?

    let bookmarks: [any LibraryCore.Bookmark]

    init(bookmarks: [any LibraryCore.Bookmark]) {
        self.bookmarks = bookmarks
    }

    var contentView: some View {
        AiRecommendationBookmarkSelectionCoordinatorView(bookmarks: bookmarks, onSelected: { selectedBookmarks, recommender in
            self.transition(to: AiRecommenderCoordinator(recommender: recommender, bookmarks: selectedBookmarks), style: .push)
        })
    }
}

struct AiRecommendationBookmarkSelectionCoordinatorView: View {
    @State private var selection = RecommenderSelection()
    @State private var showInfo = false
    @Environment(\.recommender) var recommender

    let bookmarks: [any LibraryCore.Bookmark]
    let onSelected: ([any LibraryCore.Bookmark], _ recommender: RecommenderProtocol) -> Void

    private var recommendButton: some View {
        RoundedButton({
            onSelected(selection.bookmarks, recommender)
        }) {
            Text("Generate Recommendations", bundle: .module)
        }
        .padding()
    }

    var body: some View {
        NavigationView {
            ZStack(alignment: .bottom) {
                List {
                    Section {
                        ForEach(bookmarks, id: \.bookmarkIdentifier) { bookmark in
                            let isSelected = selection.contains(bookmark)

                            Button {
                                toggleSelection(for: bookmark)
                            } label: {
                                HStack {
                                    Text(bookmark.bookmarkTitle ?? "n/a")
                                    Spacer()

                                    // The selected trait says it, so VoiceOver doesn't read "checkmark circle" or "circle".
                                    Group {
                                        if isSelected {
                                            Image(systemName: "checkmark.circle")
                                                .foregroundColor(.green)
                                        } else {
                                            Image(systemName: "circle")
                                                .foregroundStyle(.secondary)
                                        }
                                    }
                                    .accessibilityHidden(true)
                                }
                                .contentShape(Rectangle()) // Makes entire row tappable
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(isSelected ? .isSelected : [])
                        }
                    } header: {
                        Text("Recommender Selection Description", bundle: .module)
                    } footer: {
                        Text("Recommender Selection Limit", bundle: .module)
                    }
                }
                .navigationTitle("Recommender Title".localized(bundle: .module))
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    Color.clear.frame(height: 100) // Reserve space for the floating button
                }
                .toolbar {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button {
                            showInfo.toggle()
                        } label: {
                            Image(systemName: "info.circle")
                        }
                        .accessibilityLabel(Text("recommender info button accessibility label", bundle: .module))
                        // A short name to say with Voice Control, the label works too.
                        .accessibilityInputLabels([Text("recommender info button input label", bundle: .module), Text("recommender info button accessibility label", bundle: .module)])
                        .accessibilityIdentifier(AccessibilityIdentifier.Bookmarks.recommenderInfo)
                    }
                }
                .sheet(isPresented: $showInfo) {
                    AIRecommendationInfoView()
                }
                
                recommendButton
                    .disabled(selection.isEmpty)
                    .shadow(color: .black.opacity(0.2), radius: 8, x: 0, y: 4)
            }
        }
    }

    private func toggleSelection(for bookmark: any Bookmark) {
        // The server takes at most 10 titles; the footer says so. A tap that is ignored because of the limit
        // would otherwise go unnoticed, so it is announced with the footer's sentence.
        if selection.toggle(bookmark) == .limitReached {
            Announcer.announce("Recommender Selection Limit".localized(bundle: .module))
        }
    }
}

#Preview {
    AiRecommendationBookmarkSelectionCoordinator(
        bookmarks: [
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock(),
            BookmarkMock()
        ]
    ).view
}

struct BookmarkMock: Bookmark {
    let id = UUID()

    var bookmarkIdentifier: String? = UUID().uuidString

    var bookmarkTitle: String? = "Test" + UUID().uuidString

    var bookmarkAuthor: String?

    var bookmarkImageUrl: String?

    var bookmarkLibraryIdentifier: String?

    var infos: [LibraryCore.Info] = []

    static func == (lhs: BookmarkMock, rhs: BookmarkMock) -> Bool {
        lhs.bookmarkIdentifier == rhs.bookmarkIdentifier
    }


}
