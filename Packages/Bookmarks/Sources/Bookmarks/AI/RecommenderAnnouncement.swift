//
//  RecommenderAnnouncement.swift
//  Bookmarks
//
//  Created on 30.11.26.
//

import LibraryCore
import LibraryUI
import Localization

/// What VoiceOver says when loading recommendations finishes with text that replaces the loading text in place.
///
/// There is no announcement when recommendations arrive, because focus moves to the first one instead.
enum RecommenderAnnouncement: Equatable {
    /// Loading failed, and the given localized error message is shown.
    case failed(message: String)
    /// The recommender found nothing.
    case noRecommendations

    /// - Parameters:
    ///   - recommendation: the loaded recommendations, if any
    ///   - errorMessage: the localized error message shown instead of recommendations, if any
    init?(recommendation: Recommendation?, errorMessage: String?) {
        if let errorMessage {
            self = .failed(message: errorMessage)
        } else if (recommendation?.recommendations ?? []).isEmpty {
            self = .noRecommendations
        } else {
            return nil
        }
    }

    /// The localized sentence to announce, the same text that is shown.
    var message: String {
        switch self {
        case .failed(let message):
            message
        case .noRecommendations:
            "No recommendations found".localized(bundle: .module)
        }
    }

    /// An error needs attention, finding nothing is the result the person waited for.
    var priority: AnnouncementPriority {
        switch self {
        case .failed:
            .high
        case .noRecommendations:
            .default
        }
    }
}
