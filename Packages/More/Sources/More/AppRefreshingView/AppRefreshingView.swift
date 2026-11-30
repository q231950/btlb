//
//  AppRefreshingView.swift
//  More
//
//  Created by Martin Kim Dung-Pham on 03.10.24.
//
import Foundation
import SwiftUI

public struct AppRefreshingView: View {

    @State private var isAnimating = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init() {
    }

    public var body: some View {
        VStack {
            Text("bɪtlɪb")
                // The phonetic spelling would be read letter by letter
                .accessibilityLabel(Text(verbatim: "BTLB"))

            Spacer()

            Image(systemName: "book")
                .font(.largeTitle)
                .foregroundColor(
                    .primary
                )
                .scaleEffect(
                    isAnimating || reduceMotion ? 1 : 0.9
                )
                .animation(
                    reduceMotion ? nil : Animation.spring(
                        duration: 2,
                        bounce: 3
                    ).repeatForever(),
                    value: isAnimating
                )
                .onAppear {
                    self.isAnimating = true
                }
                .accessibilityHidden(true)

            Spacer()

            Text("refreshing accounts…", bundle: .module)
                .foregroundStyle(.secondary)
                .padding(.bottom)
        }
    }
}

#Preview {
    AppRefreshingView()
        .environment(\.locale, .init(identifier: "DE-de"))
}
