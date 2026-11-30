//
//  AdaptiveStack.swift
//  LibraryUI
//
//  Created on 30.11.26.
//

import SwiftUI

/// Lays its content out side by side, and one below the other at accessibility text sizes,
/// where two texts side by side would squeeze each other into a few characters per line.
public struct AdaptiveStack<Content: View>: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private let horizontalAlignment: VerticalAlignment
    private let verticalAlignment: HorizontalAlignment
    private let spacing: CGFloat?
    private let content: Content

    /// - Parameters:
    ///   - horizontalAlignment: the alignment when the content is side by side
    ///   - verticalAlignment: the alignment when the content is one below the other
    ///   - spacing: the spacing between the views, or the default spacing if none is passed
    ///   - content: the views to lay out
    public init(horizontalAlignment: VerticalAlignment = .center,
                verticalAlignment: HorizontalAlignment = .leading,
                spacing: CGFloat? = nil,
                @ViewBuilder content: () -> Content) {
        self.horizontalAlignment = horizontalAlignment
        self.verticalAlignment = verticalAlignment
        self.spacing = spacing
        self.content = content()
    }

    public var body: some View {
        let layout = dynamicTypeSize.isAccessibilitySize
        ? AnyLayout(VStackLayout(alignment: verticalAlignment, spacing: spacing))
        : AnyLayout(HStackLayout(alignment: horizontalAlignment, spacing: spacing))

        layout {
            content
        }
    }
}

#Preview {
    List {
        AdaptiveStack {
            Text("Overdue fee")
            Spacer()
            Text("2,30 €")
        }
    }
    .environment(\.dynamicTypeSize, .accessibility3)
}
