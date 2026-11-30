//
//  SearchResultsAnnouncement.swift
//  Search
//
//  Created on 30.11.26.
//

import Foundation

/// What VoiceOver says when a search a person started finishes, for example "23 results for Neuromancer."
///
/// Focus stays in the search field while the results load, so nothing else tells a VoiceOver user that they arrived.
/// Further pages loaded while scrolling aren't announced, and a failed search shows an alert, which VoiceOver reads.
struct SearchResultsAnnouncement: Equatable {
    /// The text that was searched for
    let searchTerm: String
    /// The number of results the library found, as shown in the header of the results
    let resultCount: Int

    /// The localized sentence to announce.
    var message: String {
        if resultCount > 0 {
            String(localized: "search announcement \(resultCount) results \(searchTerm)", table: "Search", bundle: .module)
        } else {
            String(localized: "search announcement no results \(searchTerm)", table: "Search", bundle: .module)
        }
    }
}
