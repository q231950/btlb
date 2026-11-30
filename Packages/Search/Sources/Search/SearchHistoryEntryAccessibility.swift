//
//  SearchHistoryEntryAccessibility.swift
//  Search
//
//  Created on 30.11.26.
//

import Foundation

import LibraryCore
import Localization

/// How VoiceOver reads a previous search in the search history: as one element with the term, the number of hits and
/// the day of the search, for example "Neuromancer, 23 hits, May 3, 2026".
///
/// The row shows the time down to the second, which is too long to listen to, so the label only says the day.
enum SearchHistoryEntryAccessibility {

    /// - Parameters:
    ///   - suggestion: the previous search
    ///   - locale: the locale to format the day in
    /// - Returns: the localized accessibility label of the history row
    static func label(for suggestion: SearchSuggestionModel, locale: Locale = .current) -> String {
        [
            suggestion.searchTerm,
            Localization.Search.Text.searchHits(suggestion.resultsCount),
            suggestion.date.formatted(Date.FormatStyle(date: .abbreviated, time: .omitted, locale: locale))
        ]
        .joined(separator: ", ")
    }
}
