//
//  SearchSectionView.swift
//  BTLB
//
//  Created by Martin Kim Dung-Pham on 09.02.22.
//  Copyright © 2022 neoneon. All rights reserved.
//

import Foundation
import SwiftUI

import AccessibilityIdentifiers
import ArchitectureX
import Libraries
import LibraryCore
import LibraryUI
import Persistence

struct SearchSectionView: View {

    @ObservedObject var viewModel: SearchSectionViewModel
    @FocusState private var isSearchFieldFocused: Bool
    @Environment(\.dataStackProvider) private var dataStackProvider

    @ViewBuilder var content: some View {
        switch viewModel.state {
        case .idle:
            initialSearchContent(for: viewModel)
        case .searching, .results:
            SearchResultListView(viewModel: viewModel)
                .overlay {
                    // While the search text is being edited, the search history covers the results, so
                    // the results keep their scroll position for when editing ends.
                    if isSearchFieldFocused && !viewModel.suggestions.isEmpty {
                        searchHistory
                            .background(.background)
                    }
                }
        }
    }

    private var libraryName: String {
        "\(viewModel.library.name ?? "") " + "\(viewModel.library.subtitle ?? "")"
    }

    var body: some View {
        content
        .contentMarginsForFloatingSearchField()
        // Automatic placement lets the field live in the iOS 26 search tab at the bottom of the screen.
        //
        // The search history is shown in this view's own list instead of as search suggestions, so it gets
        // the margin for the search field above the keyboard. SwiftUI presents suggestions in a list of its own.
        .searchable(text: $viewModel.searchText,
                    prompt: Text("Search in \(libraryName)", tableName: "Search" , bundle: .module))
        // Selecting the search tab activates search, which hides the navigation bar by default. Keep it, so the
        // button for selecting the library stays available while searching and after a search.
        .searchPresentationToolbarBehavior(.avoidHidingContent)
        .searchFocused($isSearchFieldFocused)
        .onSubmit(of: .search) {
            viewModel.search()
            isSearchFieldFocused = false
        }
        .sheet(isPresented: $viewModel.isShowingLibrarySelection, content: {
            NavigationView {
                LibrarySelectionCoordinator<Persistence.Library>(
                    for: .search,
                    persistentContainer: dataStackProvider.persistentContainer,
                    currentlySelected: viewModel.library.identifier,
                    librarySelection: viewModel.onLibrarySelected
                )
                .contentView
                .navigationTitle(Text("Libraries", tableName: "Search", bundle: .module))
                .toolbar {
                    ToolbarItem(placement: .topBarLeading) {
                        Button(action: {
                            Task {
                                viewModel.isShowingLibrarySelection = false
                            }
                        }) {
                            Text("CANCEL", tableName: "Applicationwide")
                        }
                    }
                }
            }
        })
        .alert(
            Text("Technical Error", tableName: "Search", bundle: .module),
            isPresented: $viewModel.showsTechnicalError,
            actions: {
                Button {} label: {
                    Text("OK", tableName: "Search", bundle: .module)
                }
            },
            message: {
                Text("Search failed in this library (\(viewModel.technicalError ?? "")).", tableName: "Search", bundle: .module)
            }
        )
        .alert(
            Text("Unsupported Library", tableName: "Search", bundle: .module),
            isPresented: $viewModel.showsLibrarySupportHint,
            actions: {
                Button {} label: {
                    Text("OK", tableName: "Search", bundle: .module)
                }
            },
            message: {
                Text("The selected library is not supported by this app at this moment. Please select a supported library.", tableName: "Search", bundle: .module)
            }
        )
        .toolbar {
            Button {
                viewModel.isShowingLibrarySelection = true
            } label: {
                Image(systemName: "building.columns.circle")
            }
            .accessibilityLabel(Text("search catalogue button accessibility label", tableName: "Search", bundle: .module))
            // A short name to say with Voice Control, the label works too.
            .accessibilityInputLabels([
                Text("search catalogue button input label", tableName: "Search", bundle: .module),
                Text("search catalogue button accessibility label", tableName: "Search", bundle: .module)
            ])
            .accessibilityIdentifier(AccessibilityIdentifier.Search.catalogue)
        }
        .navigationTitle(Text("SEARCH", tableName: "Search", bundle: .module))
    }

    @ViewBuilder private func initialSearchContent(for viewModel: SearchSectionViewModel) -> some View {
        if viewModel.previousSearchCount == 0 {
            ScrollView {
                Text("Welcome to search", tableName: "Search", bundle: .module)
                    .font(.headline)
                    .multilineTextAlignment(.center)
                    .padding()
            }
        } else {
            searchHistory
        }
    }

    /// The previous searches that match the search text.
    private var searchHistory: some View {
        List {
            Section {
                ForEach(viewModel.suggestions) { suggestion in
                    SearchSuggestionListItem(suggestion, deleteButtonLabel: deleteLabel(for: suggestion), onSelect: {
                        searchAgain(suggestion)
                    }) {
                        viewModel.deleteSuggestion(suggestion)
                    }
                    // Black and white like the app's "textColor", which the package could only look up in the main
                    // bundle. Primary also keeps the most contrast with Increase Contrast.
                    .foregroundStyle(Color.primary)
                    // One element per previous search instead of four: activating it searches again, and deleting
                    // is an action of the row. The plan keeps deleting with an action silent (R10).
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(SearchHistoryEntryAccessibility.label(for: suggestion))
                    .accessibilityAddTraits(.isButton)
                    .accessibilityIdentifier(AccessibilityIdentifier.Search.historyItem)
                    .accessibilityAction {
                        searchAgain(suggestion)
                    }
                    .accessibilityAction(named: deleteLabel(for: suggestion)) {
                        viewModel.deleteSuggestion(suggestion)
                    }
                }
            }
        }
        .listStyle(.plain)
    }

    /// Searches for the term of a previous search again
    private func searchAgain(_ suggestion: SearchSuggestionModel) {
        isSearchFieldFocused = false

        viewModel.searchText = suggestion.searchTerm

        viewModel.search()
    }

    /// "Delete search for Neuromancer"
    private func deleteLabel(for suggestion: SearchSuggestionModel) -> Text {
        Text("delete search history entry \(suggestion.searchTerm)", tableName: "Search", bundle: .module)
    }
}
