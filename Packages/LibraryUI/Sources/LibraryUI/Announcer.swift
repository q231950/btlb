//
//  Announcer.swift
//  LibraryUI
//
//  Created on 29.11.26.
//

import SwiftUI

/// How urgently VoiceOver speaks an announcement.
public enum AnnouncementPriority: Sendable {
    /// Nice to know: queued, and dropped when something else is spoken.
    case low
    /// The result of an action a person started.
    case `default`
    /// An error or something that needs attention: interrupts current speech and isn't interrupted.
    case high
}

/// Speaks the result of an action with VoiceOver when nothing else on screen would tell a person about it,
/// for example when a renewal or a refresh finishes in place.
///
/// Pass messages that are already localized. Only announce when the app is in the foreground and the
/// person started the action; sheets, alerts and changing labels of the focused element are spoken by the system.
@MainActor
public enum Announcer {

    /// Posts an announcement for assistive technologies such as VoiceOver.
    /// - Parameters:
    ///   - message: the localized sentence to speak, result first, for example "Renewed. Now due December 20, 2026."
    ///   - priority: how urgently to speak it
    public static func announce(_ message: String, priority: AnnouncementPriority = .default) {
        var text = AttributedString(message)

        switch priority {
        case .low:
            text.accessibilitySpeechAnnouncementPriority = .low
        case .default:
            text.accessibilitySpeechAnnouncementPriority = .default
        case .high:
            text.accessibilitySpeechAnnouncementPriority = .high
        }

        AccessibilityNotification.Announcement(text).post()
    }
}
