//
//  SearchResultDetailView.swift
//  BTLB
//
//  Created by Martin Kim Dung-Pham on 19.02.22.
//  Copyright © 2022 neoneon. All rights reserved.
//

import SwiftUI

import AccessibilityIdentifiers
import LibraryCore
import LibraryUI

enum BookmarkState {
    case loading
    case bookmarked(Bool)
}

struct SearchResultDetailView: View {
    @ObservedObject var viewModel: SearchResultInfoViewModel
    /// The position of the detail that has VoiceOver focus
    @AccessibilityFocusState private var focusedPairIndex: Int?

    var body: some View {
        GeometryReader { proxy in
            ScrollView {
                if let url = self.viewModel.result.imageUrl {
                    BlurredAsyncImage(edgeLength: proxy.size.width, url: url) { edgeLength in
                        Color.gray.opacity(0.1)
                            .frame(width: edgeLength, height: edgeLength, alignment: .center)
                    }
                }

                HStack {
                    Text(self.viewModel.result.title)
                        .font(.title)
                        .padding([.leading, .trailing, .bottom], 20)
                        .multilineTextAlignment(.leading)
                        .accessibilityAddTraits(.isHeader)

                    Spacer()
                }

                HStack {
                    Text(self.viewModel.result.subtitle)
                        .font(.headline)
                        .padding([.leading, .trailing, .bottom], 20)
                        .multilineTextAlignment(.leading)

                    Spacer()
                }

                if viewModel.loading {
                    ProgressView()
                        .accessibilityLabel(Text("loading details accessibility label", tableName: "Search", bundle: .module))
                } else {
                    if let details = viewModel.details {
                        // Identified by position: `content` can create new pairs on every access, which would give the
                        // rows a new identity on every update and lose VoiceOver focus.
                        ForEach(Array(details.content.enumerated()), id: \.offset) { index, pair in
                            PairView(key: pair.key.localized, value: pair.value)
                                .accessibilityFocused($focusedPairIndex, equals: index)
                        }
                    }
                }
            }
            .onAppear(perform: {
                viewModel.updateBookmarkState()
            })
            .task(id: viewModel.loading) {
                // The details replace the loading indicator in place, so VoiceOver focus moves to the first of them.
                // The short wait lets them reach the accessibility tree before focus is set.
                guard !viewModel.loading, viewModel.details?.content.isEmpty == false else { return }
                guard (try? await Task.sleep(for: .milliseconds(500))) != nil else { return }

                focusedPairIndex = 0
            }
            .navigationBarTitleDisplayMode(.inline)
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
        }
        .sheet(isPresented: $viewModel.showsAvailabilities) {
            ItemAvailabilityListView(availability: viewModel.details?.availability)
        }
    }

    @ToolbarContentBuilder var legacyToolbarContent: some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) {
            bookmarkButton
        }

        ToolbarItem(placement: .topBarLeading) {
            availabilitiesButton
        }

        ToolbarItem(placement: .topBarLeading) {
            exportButton
        }

        ToolbarItem(placement: .topBarTrailing) {
            doneButton
        }
    }

#if swift(>=6.2)
    @available(iOS 26.0, *)
    @ToolbarContentBuilder var toolbarContent: some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) {
            bookmarkButton
        }

        ToolbarSpacer(.fixed)

        ToolbarItem(placement: .topBarLeading) {
            availabilitiesButton
        }

        ToolbarSpacer(.fixed)

        ToolbarItem(placement: .topBarLeading) {
            exportButton
        }

        ToolbarSpacer(.flexible)

        ToolbarItem(placement: .topBarTrailing) {
            doneButton
        }
    }
#endif

    @ViewBuilder private var bookmarkButton: some View {
        Group {
            if case .bookmarked(let bookmarked) = viewModel.bookmarkState {
                let title = bookmarked ? "bookmark.fill" : "bookmark"

                Button(action: {
                    viewModel.toggleBookmark()
                }) {
                    Image(systemName: title)
                }
                .accessibilityIdentifier(AccessibilityIdentifier.Detail.bookmark)
                // A toggle with a stable name, so VoiceOver says "Bookmark, toggle, on" and speaks the new state itself.
                .accessibilityLabel(Text("search result bookmark button accessibility label", tableName: "Search", bundle: .module))
                // lint: allow no input labels, one word: "Lesezeichen"
                .accessibilityAddTraits(bookmarked ? [.isToggle, .isSelected] : [.isToggle])
            } else {
                ProgressView()
            }
        }
    }

    @ViewBuilder private var availabilitiesButton: some View {
        Button {
            viewModel.showsAvailabilities.toggle()
        } label: {
            Image(systemName: availabilitiesButtonImageName)
        }
        .disabled(viewModel.details == nil)
        .tint(availabilitiesButtonTint)
        // The symbol variant shows how many copies are available, so the value says it in words.
        .accessibilityLabel(Text("search result availability button accessibility label", tableName: "Search", bundle: .module))
        // lint: allow no input labels, one word: "Verfügbarkeit"
        .accessibilityValue(availabilitiesButtonAccessibilityValue)
        .accessibilityIdentifier(AccessibilityIdentifier.Search.detailAvailability)
    }

    /// The availability in words once the details are loaded, nothing while the button is disabled
    private var availabilitiesButtonAccessibilityValue: Text {
        guard viewModel.details != nil else { return Text(verbatim: "") }

        return switch viewModel.availabilityStatus {
        case .noneAvailable:
            Text("search result availability none available", tableName: "Search", bundle: .module)
        case .someAvailable:
            Text("search result availability some available", tableName: "Search", bundle: .module)
        case .allAvailable:
            Text("search result availability all available", tableName: "Search", bundle: .module)
        }
    }

    /// Exports the search result in a format to choose, once its details are loaded
    @ViewBuilder private var exportButton: some View {
        BibliographyExportMenu(
            name: viewModel.result.title,
            records: viewModel.bibliographicRecord.map { [$0] } ?? []
        )
    }

    private var availabilitiesButtonImageName: String {
        switch viewModel.availabilityStatus {
        case .noneAvailable:
            "checklist.unchecked"
        case .allAvailable:
            "checklist.checked"
        case .someAvailable:
            "checklist"
        }
    }

    private var availabilitiesButtonTint: Color {
        viewModel.details != nil ? .primary : .secondary
    }

    @ViewBuilder private var doneButton: some View {
        Button(action: {
            viewModel.dismiss()
        }) {
            Text("Done".localized)
        }
    }
}

#if DEBUG
import Persistence

struct SearchResultDetail_Previews: PreviewProvider {

    static var previews: some View {
        let result = SearchResultListItemModel(
            library: LibraryModel(name: "Central Library", subtitle: "The most central library", identifier: "abc-123"),
            identifier: "abc123",
            title: "Neuromancer",
            subtitle: "The fancy robot story",
            number: "number",
            imageUrl: URL(string: "https://cover.ekz.de/9783869641140.jpg")
        )

        return NavigationView {
            SearchResultDetailView(viewModel: SearchResultInfoViewModel(result: result, detailsProvider: MockSearchResultDetailsProviding(), dataStackProvider: DataStackProvider()))
        }
    }
}

struct MockSearchResultDetailsProviding: SearchResultDetailsProviding {
    enum MockSearchResultDetailsProvidingError: Error {
        case mock
    }

    func details(for url: URL?, in library: LibraryModel) async throws -> any SearchResultDescribing {
        throw MockSearchResultDetailsProvidingError.mock
    }

    func status(availabilities: [LibraryCore.Availability], in library: LibraryModel) -> LibraryCore.AvailabilityStatus {
        .allAvailable
    }
}
#endif
