//
//  BookmarkListView.swift
//  
//
//  Created by Martin Kim Dung-Pham on 16.02.23.
//

import Foundation
import SwiftUI

import AccessibilityIdentifiers
import LibraryCore
import LibraryUI
import Localization
import Persistence

struct BookmarkList<ViewModel: BookmarkListViewModelProtocol>: View {
    @FetchRequest<EDItem>(
        sortDescriptors: [SortDescriptor(\.author, order: .forward),
                          SortDescriptor(\.title, order: .forward)]
    )
    private var bookmarks: FetchedResults<EDItem>
    @FetchRequest<Persistence.Library>(sortDescriptors: [SortDescriptor(\.name, order: .forward)])
    private var libraries: FetchedResults<Persistence.Library>
    private let coordinator: BookmarkListCoordinator<ViewModel>
    @State private var aiRecommenderEnabled = false
    @State private var bookmarkPendingDeletion: EDItem?
    @State private var noMatchesAnnouncement = NoMatchesAnnouncement()
    @Environment(\.settingsService) private var settingsService
    @Environment(\.recommender) private var recommender

    @ObservedObject private var viewModel: ViewModel

    init(viewModel: ViewModel, coordinator: BookmarkListCoordinator<ViewModel>) {
        self.viewModel = viewModel
        self.coordinator = coordinator
    }

    public var body: some View {
        Group {
            if bookmarks.count > 0 {
                bookmarkList()
            } else {
                if viewModel.searchText.isEmpty {
                    PlaceholderView(imageName: "bookmark", hint: "no bookmarks hint text", bundle: .module)
                        .padding()
                } else {
                    PlaceholderView(hint: "empty search result hint text", bundle: .module)
                        .padding()
                }
            }
        }
        .searchable(text: $viewModel.searchText)
        .onChange(of: viewModel.searchText) { _, newValue in
            bookmarks.nsPredicate = newValue.isEmpty ? nil : FilterPredicateBuilder(text: newValue).predicate
        }
        .task(id: FilterResult(searchText: viewModel.searchText, matchCount: bookmarks.count)) {
            // Waits until typing pauses, then says "No matching bookmarks." once when the filter leaves nothing (R9).
            // Any change of the text or the matches cancels this and starts over.
            let searchText = viewModel.searchText
            let matchCount = bookmarks.count
            do {
                try await Task.sleep(for: .seconds(1))
            } catch {
                return
            }

            if noMatchesAnnouncement.shouldAnnounce(searchText: searchText, matchCount: matchCount) {
                Announcer.announce(NoMatchesAnnouncement.message, priority: .low)
            }
        }
        .navigationTitle(Localization.Titles.bookmarks)
        .toolbar {
            if bookmarks.count > 0 {
                ToolbarItem(placement: .topBarTrailing) {
                    BibliographyExportMenu(name: Localization.Titles.bookmarks, records: bibliographicRecords)
                }
            }

            if aiRecommenderEnabled {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        viewModel.onRecommendationButtonTap(coordinator: coordinator, bookmarks: bookmarks.map { $0 } )
                    } label: {
                        Image(systemName: "sparkles")
                    }
                    .accessibilityLabel(Text("recommender button accessibility label", bundle: .module))
                    // A short name to say with Voice Control, the label works too.
                    .accessibilityInputLabels([Text("recommender button input label", bundle: .module), Text("recommender button accessibility label", bundle: .module)])
                    .accessibilityIdentifier(AccessibilityIdentifier.Bookmarks.recommender)
                }
            }
        }
        .task {
            // Hidden where the recommender can't work (no App Attest), whatever the setting says.
            aiRecommenderEnabled = settingsService.aiRecommenderEnabled && recommender.isAvailable
        }
    }

    /// The records of the bookmarks in the list, which are the ones that match the search
    private var bibliographicRecords: [BibliographicRecord] {
        var libraryNames = [String: String]()
        for library in libraries {
            if let identifier = library.identifier, let name = library.name {
                libraryNames[identifier] = name
            }
        }

        return bookmarks.map { bookmark in
            bookmark.bibliographicRecord(libraryName: bookmark.libraryIdentifier.flatMap { libraryNames[$0] })
        }
    }

    @ViewBuilder private func bookmarkList() -> some View {
        List {
            ForEach(bookmarks) { bookmark in
                Button {
                    viewModel.show(bookmark, coordinator: coordinator)
                } label: {
                    BookmarkItemView(bookmark.objectID)
                }
                .accessibilityIdentifier(AccessibilityIdentifier.Bookmarks.listItem)
                // VoiceOver offers the swipe action as an action of the row.
                .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                    Button {
                        bookmarkPendingDeletion = bookmark
                    } label: {
                        Label {
                            Text("delete bookmark button", bundle: .module)
                        } icon: {
                            Image(systemName: "trash")
                        }
                    }
                    .tint(.red)
                }
            }
        }
        .confirmationDialog(Text("delete bookmark confirmation title", bundle: .module),
                            isPresented: showsDeleteConfirmation,
                            presenting: bookmarkPendingDeletion) { bookmark in
            Button(role: .destructive) {
                Task {
                    await viewModel.delete(bookmark)
                }
            } label: {
                Text("delete bookmark button", bundle: .module)
            }

            Button(role: .cancel) {
                bookmarkPendingDeletion = nil
            } label: {
                Text("cancel delete bookmark button", bundle: .module)
            }
        }
    }

    private var showsDeleteConfirmation: Binding<Bool> {
        Binding {
            bookmarkPendingDeletion != nil
        } set: { isPresented in
            if !isPresented {
                bookmarkPendingDeletion = nil
            }
        }
    }
}

/// What the bookmark filter matched, so the "No matching bookmarks" announcement waits for changes of either.
private struct FilterResult: Equatable {
    let searchText: String
    let matchCount: Int
}

struct FilterPredicateBuilder {
    let components: [String]
    init(text: String) {
        components = text.components(separatedBy: CharacterSet(arrayLiteral: " "))
    }

    public var predicate: NSPredicate {
        let componentPredicates = components.map(componentPredicate)

        return NSCompoundPredicate(andPredicateWithSubpredicates: componentPredicates)
    }

    private func componentPredicate(text: String) -> NSPredicate {
        guard !text.isEmpty else { return NSPredicate(value: true) }

        let predicates = [
            NSPredicate(format: "title CONTAINS[c] %@", text),
            NSPredicate(format: "author CONTAINS[c] %@", text),
            NSPredicate(format: "shelfmark CONTAINS[c] %@", text)
        ]

        return NSCompoundPredicate(type: .or, subpredicates: predicates)
    }
}

import Combine
import CoreData
import LibraryCore
import Utilities

import ArchitectureX

class ViewModel: BookmarkListViewModelProtocol {
    var searchText: String = ""

    func show(_ bookmark: any LibraryCore.Bookmark, coordinator: any ArchitectureX.Coordinator) {
    }

    func onRecommendationButtonTap(coordinator: BookmarkListCoordinator<some BookmarkListViewModelProtocol>, bookmarks: [any LibraryCore.Bookmark]) {
    }

    func delete(_ bookmark: any LibraryCore.Bookmark) async {
    }
}

#Preview {
    let dataStackProvider = DataStackProvider()
    dataStackProvider.loadInMemory()
    let moc = dataStackProvider.foregroundManagedObjectContext
    let controller = BookmarkService(managedObjectContext: moc)

    try! controller.bookmarkSearchResult(.init(library: LibraryMock(), ISBN: "nil", title: "A", author: "a", image: nil, imageURL: nil, barcode: "", content: [Pair(key: "x", value: "a")]), identifier: "123")

    try! controller.bookmarkSearchResult(.init(library: LibraryMock(), ISBN: "n", title: "B", author: "b", image: nil, imageURL: nil, barcode: "s", content: [Pair(key: "c", value: "a")]), identifier: "234")

    try! moc.save()

    let viewModel = ViewModel()
    let coordinator = BookmarkListCoordinator(viewModel: viewModel)

    return NavigationView {
        BookmarkList(viewModel: viewModel, coordinator: coordinator)
    }
    .environment(\.managedObjectContext,
                  moc)
}

public final class LibraryMock: LibraryCore.Library {

    public init() {}

    public var name: String? = "Library A"
    public var subtitle: String?

    public var baseURL: String?
    public var catalogUrl: String?

    public var enabledForLogin: Bool = true
    public var enabledForSearch: Bool = true

    public var identifier: String? = "Mock Library Identifier"

    public static func == (lhs: LibraryMock, rhs: LibraryMock) -> Bool {
        lhs.identifier == rhs.identifier
    }

    public func hash(into hasher: inout Hasher) {
        hasher.combine(identifier)
    }
}
