//
//  ItemView.swift
//  
//
//  Created by Martin Kim Dung-Pham on 09.02.23.
//

import Foundation
import LibraryCore
import SwiftUI

public extension BookmarkType {
    var systemImageName: String {
        self == .loan ? "tray.full" : "doc.text.magnifyingglass"
    }
}

public struct BadgeInfo {
    let systemImageName: String?
    let accessibilityLabel: String?

    /// - Parameters:
    ///   - systemImageName: the symbol shown as the badge
    ///   - accessibilityLabel: what VoiceOver says for the badge instead of the symbol's name, for example "From a loan"
    public init(systemImageName: String?, accessibilityLabel: String? = nil) {
        self.systemImageName = systemImageName
        self.accessibilityLabel = accessibilityLabel
    }

    var text: Text {
        let symbol = Text("\(Image(systemName: systemImageName ?? "questionmark.app"))")

        guard let accessibilityLabel else { return symbol }

        return symbol.accessibilityLabel(accessibilityLabel)
    }
}

public struct ItemView: View {

    let title: String
    let subtitle1: String?
    let subtitle2: String?
    let subtitleSystemImageName: String?
    let status: String?
    let badgeInfo: BadgeInfo?

    /// - Parameters:
    ///   - status: a short status below the subtitles, for example "Due tomorrow"
    public init(title: String, subtitle1: String? = nil, subtitle2: String? = nil, subtitleSystemImageName: String? = nil, status: String? = nil, badgeInfo: BadgeInfo? = nil) {
        self.title = title
        self.subtitle1 = subtitle1
        self.subtitle2 = subtitle2
        self.subtitleSystemImageName = subtitleSystemImageName
        self.status = status
        self.badgeInfo = badgeInfo
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(title)
                .font(.title3)
                .bold()
                .padding(.bottom, 1)

            subtitle1.map {
                Text($0)
                    .font(.subheadline)
            }

            subtitle2.map { text in
                // The symbol is decoration and a separate image, so VoiceOver reads "December 3" and not "calendar, December 3".
                HStack(alignment: .firstTextBaseline, spacing: 4) {
                    if let subtitleSystemImageName, !subtitleSystemImageName.isEmpty {
                        Image(systemName: subtitleSystemImageName)
                            .accessibilityHidden(true)
                    }

                    Text(text)
                }
                .font(.footnote)
                // Secondary adapts to Dark Mode and Increase Contrast, plain gray doesn't.
                .foregroundStyle(.secondary)
                .padding(.top, 2)
            }

            status.map {
                Text($0)
                    .font(.footnote)
                    .bold()
                    .padding(.top, 2)
            }
        }
        .badge(badgeInfo?.text)
    }
}

#if DEBUG
struct ItemViewProvider_Previews: PreviewProvider {

    static var previews: some View {
        items

        items
            .environment(\.dynamicTypeSize, .accessibility3)
            .previewDisplayName("Accessibility 3")

        items
            .environment(\.dynamicTypeSize, .accessibility5)
            .previewDisplayName("Accessibility 5")
    }

    private static var items: some View {
        List {
            ItemView(title: "Title",
                     subtitle1: "Subtitle 1",
                     subtitle2: "Subtitle 2",
                     subtitleSystemImageName: "calendar",
                     status: "Due tomorrow",
                     badgeInfo: .init(systemImageName: "bookmark"))

            ItemView(title: "Title",
                     subtitle1: "Subtitle 1")

            ItemView(title: "Title",
                     subtitle2: "Subtitle 2",
                     subtitleSystemImageName: "building.columns",
                     badgeInfo: .init(systemImageName: "bookmark.fill"))
        }
    }
}

#endif
