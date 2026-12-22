//
//  BookmarkDetailView.swift
//  
//
//  Created by Martin Kim Dung-Pham on 16.02.23.
//

import Foundation
import SwiftUI

import AccessibilityIdentifiers
import LibraryCore
import LibraryUI
import Utilities
import Localization

struct BookmarkDetailView<ViewModel: BookmarkViewModelProtocol>: View {

    @ObservedObject private var viewModel: ViewModel

    init(viewModel: ViewModel) {
        self.viewModel = viewModel
    }

    var body: some View {
        GeometryReader { proxy in
            ScrollView {
                if let imageUrl = self.viewModel.bookmark.bookmarkImageUrl {
                    BlurredAsyncImage(edgeLength: proxy.size.width, url: URL(string: imageUrl)) { _ in
                        EmptyView()
                    }
                    // The cover is drawn twice and has no description; the title below says what it is.
                    .accessibilityHidden(true)
                }

                if let title = self.viewModel.bookmark.bookmarkTitle {
                    HStack {
                        Text(title)
                            .font(.title)
                            .padding([.leading, .trailing, .bottom], 20)
                            .multilineTextAlignment(.leading)
                            .accessibilityAddTraits(.isHeader)

                        Spacer()
                    }
                }

                if let author = self.viewModel.bookmark.bookmarkAuthor {
                    HStack {
                        Text(author)
                            .font(.headline)
                            .padding([.leading, .trailing, .bottom], 20)
                            .multilineTextAlignment(.leading)

                        Spacer()
                    }
                }

                ForEach(viewModel.bookmark.infos, id: \.self) { info in
                    PairView(key: info.title.localized, value: info.value)
                }
            }
            .toolbar {
                ToolbarItem(placement: .automatic) {
                    BibliographyExportMenu(
                        name: viewModel.bookmark.bookmarkTitle ?? "",
                        records: [viewModel.bookmark.bibliographicRecord()]
                    )
                }

                ToolbarItem(placement: .automatic) {
                    Button {
                        viewModel.showsDeleteConfirmation.toggle()
                    } label: {
                        Image(systemName: "trash")
                    }
                    .accessibilityLabel(Text("delete bookmark button", bundle: .module))
                    // A short name to say with Voice Control, the label works too.
                    .accessibilityInputLabels([Text("delete bookmark button input label", bundle: .module), Text("delete bookmark button", bundle: .module)])
                    .accessibilityIdentifier(AccessibilityIdentifier.Bookmarks.detailDelete)
                    .confirmationDialog(Text("delete bookmark confirmation title", bundle: .module), isPresented: $viewModel.showsDeleteConfirmation) {
                        Button(action: {
                            Task {
                                viewModel.delete()
                            }
                        }, label: {
                            Text("delete bookmark button", bundle: .module)
                        })

                        Button(action: {
                            viewModel.showsDeleteConfirmation = false
                        }, label: {
                            Text("cancel delete bookmark button", bundle: .module)
                        })
                    }
                }
            }
        }
    }
}
