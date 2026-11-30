//
//  SearchResultListView.swift
//  BTLB
//
//  Created by Martin Kim Dung-Pham on 10.04.22.
//  Copyright © 2022 neoneon. All rights reserved.
//

import SwiftUI
import LibraryUI

struct SearchResultListView: View {

    @ObservedObject var viewModel: SearchSectionViewModel

    var body: some View {
        List {
            Section(header: Text("Number of results: \(viewModel.currentSearchResultList?.maxResults ?? 0)", tableName: "Search", bundle: .module)
                    // filter options? 😲
//                        HStack {
//                Text("Number of results: \(viewModel.currentSearchResultList?.maxResults ?? 0)")
//    Spacer()
//                Image(systemName: "slider.vertical.3")
//                }
            ) {
                ForEach(viewModel.searchResults, id: \.identifier) { result in
                    SearchResultListItemView(result: result) {
                        viewModel.show(result: $0)
                    }
                    .listRowSeparator(.hidden)
                    .onAppear {
                        Task {
                            try await viewModel.loadMoreResultsIfNeeded(after: result)
                        }
                    }
                }

                if viewModel.state == .searching {
                    HStack {
                        Spacer()
                        ProgressView()
                            .accessibilityLabel(progressAccessibilityLabel)
                        Spacer()
                    }
                    .listRowSeparator(.hidden)
                    // A new indicator for every page that loads, so it animates again in a reused row. A new identity
                    // on every update made VoiceOver lose its focus on the indicator.
                    .id(viewModel.searchResults.count)
                }
            }
        }
        .listSectionSeparator(.hidden)
        .listStyle(.plain)
    }

    /// "Searching" for the first page, "Loading more results" for the next ones
    private var progressAccessibilityLabel: Text {
        if viewModel.searchResults.isEmpty {
            Text("searching accessibility label", tableName: "Search", bundle: .module)
        } else {
            Text("loading more results accessibility label", tableName: "Search", bundle: .module)
        }
    }
}
