//
//  SearchSuggestionListItem.swift
//  
//
//  Created by Martin Kim Dung-Pham on 01.04.22.
//

import Foundation
import SwiftUI
import LibraryCore
import Localization

public struct SearchSuggestionListItem: View {

    private let suggestion: SearchSuggestionModel
    private let deleteButtonLabel: Text
    private let onSelect: (() -> Void)?
    private let onDelete: (() -> Void)?
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    private var dateFormatter: DateFormatter = {
        let df = DateFormatter()
        df.dateFormat = DateFormatter.dateFormat(fromTemplate: "MMM d, H:mm:ss", options: 0, locale: NSLocale.current)

        return df
    }()

    /// - Parameters:
    ///   - deleteButtonLabel: the localized name of the delete button for VoiceOver and Voice Control, for example "Delete search for Neuromancer"
    public init(_ suggestion: SearchSuggestionModel, deleteButtonLabel: Text, onSelect: (() -> Void)? = nil, onDelete: (() -> Void)? = nil) {
        self.suggestion = suggestion
        self.deleteButtonLabel = deleteButtonLabel
        self.onSelect = onSelect
        self.onDelete = onDelete
    }

    public var body: some View {
        VStack(alignment: .leading) {
            HStack(alignment: .top) {
                Button(action: {
                    onSelect?()
                }) {
                    Text(suggestion.searchTerm)
                        .font(.headline)
                        .padding(.bottom, 5)
                }

                Spacer()

                Button(action: {
                    onDelete?()
                }) {
                    Image(systemName: "xmark.circle.fill")
                        // At least 44 x 44 pt to tap, with the symbol where it was.
                        .frame(minWidth: 44, minHeight: 44, alignment: .topTrailing)
                        .contentShape(Rectangle())
                }
                .buttonStyle(BorderlessButtonStyle())
                .accessibilityLabel(deleteButtonLabel)
                // lint: allow no input labels, the search history row ignores its children and deletes with an action
            }

            // Side by side the date and the hits squeeze at accessibility text sizes, so they are stacked there.
            if dynamicTypeSize.isAccessibilitySize {
                VStack(alignment: .leading) {
                    dateText
                    hitsText
                }
            } else {
                HStack {
                    dateText

                    Spacer()

                    hitsText
                }
            }
        }
        .padding([.top, .bottom], 10)

    }

    private var dateText: some View {
        Text(suggestion.date, formatter: dateFormatter)
            .font(.subheadline)
            .foregroundStyle(.secondary)
    }

    private var hitsText: some View {
        Text(Localization.Search.Text.searchHits(suggestion.resultsCount))
            .font(.subheadline)
            .foregroundStyle(.secondary)
    }
}

#if DEBUG
struct SearchSuggestionListItem_Previews: PreviewProvider {
    static var previews: some View {
        VStack(spacing: 0) {
            SearchSuggestionListItem(SearchSuggestionModel(searchTerm: "Die drei Sonnen Die drei Sonnen Die drei Sonnen Die drei Sonnen", date: Date(), resultsCount: 23), deleteButtonLabel: Text(verbatim: "Delete search"))

            SearchSuggestionListItem(SearchSuggestionModel(searchTerm: "Die drei Sonnen", date: Date(), resultsCount: 23), deleteButtonLabel: Text(verbatim: "Delete search"))
        }
            .preferredColorScheme(.light)
//            .previewLayout(.fixed(width: 340, height: 100))

        SearchSuggestionListItem(SearchSuggestionModel(searchTerm: "Die drei Sonnen", date: Date(), resultsCount: 23), deleteButtonLabel: Text(verbatim: "Delete search"))
            .environment(\.dynamicTypeSize, .accessibility5)
            .previewDisplayName("Accessibility 5")
    }
}
#endif
