//
//  PairView.swift
//  
//
//  Created by Martin Kim Dung-Pham on 30.03.22.
//

import Foundation
import SwiftUI
import Localization


public struct PairView: View {

    private let key: String
    private let value: String
    private let status: String?

    /// - Parameters:
    ///   - key: what the value is, for example "Loaned until"
    ///   - value: the value, urls in it are shown as links
    ///   - status: an optional line below the value that is read with it, for example "Due tomorrow"
    public init(key: String, value: String, status: String? = nil) {
        self.key = key
        self.value = value
        self.status = status
    }

    public var body: some View {
        VStack(alignment: .leading) {
            HStack(alignment: .top) {
                Text(key)
                    .font(.body)
                    .bold()
                    .frame(alignment: .leading)

                Spacer()
            }
            .padding(.bottom, 2)

            valueView(value)
            /// This catches any outgoing URLs.
                .handleOpenURLInApp()

            status.map {
                Text($0)
                    .font(.footnote)
                    .bold()
                    .padding(.top, 2)
            }
        }
        .padding([.leading, .trailing, .bottom], 20)
        // Key and value are read as one element, for example "Barcode, 123456". Links stay separately focusable.
        .accessibilityElement(children: containsLinks ? .contain : .combine)
    }

    private var containsLinks: Bool {
        value.hasPrefix("http://") || value.hasPrefix("https://")
    }

    @ViewBuilder private func valueView(_ value: String) -> some View {
        Group {
            if containsLinks {
                ForEach(value.components(separatedBy: .whitespacesAndNewlines)) { component in
                    if component.hasPrefix("http") {
                        Link(component, destination: URL(string: component)!)
                    } else {
                        textValue(component)
                    }
                }
            } else {
                textValue(value)
            }
        }
    }

    @ViewBuilder private func textValue(_ value: String) -> some View {
        Text(value)
            .textSelection(.enabled)
            .font(.body)
            .frame(alignment: .leading)
    }
}

extension String: @retroactive Identifiable {
    public var id: String {
        self
    }
}

#if DEBUG
struct PairView_Previews: PreviewProvider {

    static var previews: some View {
        PairView(key: "Key", value: "Value")
            .previewLayout(.sizeThatFits)

        PairView(key: "Key", value: "Value")
            .previewLayout(.sizeThatFits)
            .background(Color(UIColor.systemBackground))
            .environment(\.colorScheme, .dark)
    }
}
#endif
