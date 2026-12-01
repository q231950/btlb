//
//  AppIntentRenewalItemsEmptyView.swift
//
//
//  Created by Martin Kim Dung-Pham on 11.03.24.
//

import Foundation
import SwiftUI

public struct AppIntentRenewalItemsEmptyView: View {

    @ScaledMetric(wrappedValue: 40, relativeTo: .title) private var imageSize
    @ScaledMetric(wrappedValue: 0.75, relativeTo: .title) private var offsetFactor

    /// What Siri says, the title of the snippet
    public static var dialog: LocalizedStringResource { LocalizedStringResource("no items available for renewal", bundle: .atURL(Bundle.module.bundleURL)) }

    public init() {}

    public var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Image(systemName: "multiply.circle.fill")
                .foregroundColor(Color.yellow)
                .font(.system(size: imageSize))
                .alignmentGuide(VerticalAlignment.firstTextBaseline) { d in d.height * offsetFactor }
                .accessibilityHidden(true)

            VStack {
                Text("no items available for renewal", bundle: .module)
                    .font(.title)
                    .bold()
                    .frame(maxWidth: .infinity, alignment: .leading)

                Text("renewal intent empty view hint", bundle: .module)
                    .font(.callout)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .padding()
    }
}

#Preview {
    AppIntentRenewalItemsEmptyView()
}
