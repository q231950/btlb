//
//  SignInErrorView.swift
//
//
//  Created by Martin Kim Dung-Pham on 07.12.23.
//

import SwiftUI

import AccessibilityIdentifiers
import LibraryUI
import Localization

struct SignInErrorView: View {
    @Environment(\.dismiss) private var dismiss
    @ScaledMetric(relativeTo: .largeTitle) private var symbolSize: CGFloat = 60

    var body: some View {
        // Scrolls, so the message can be read to the end at large text sizes, while the button stays reachable below.
        ScrollView {
            VStack {
                Image(systemName: "person.crop.circle.badge.exclamationmark")
                    .font(.system(size: symbolSize))
                    // Decoration, the title below says it.
                    .accessibilityHidden(true)
                    .symbolRenderingMode(.palette)
                    .foregroundStyle(Color.yellow, Color.secondary)
                    .padding(.top, 60)

                Text(Localization.CreateAccount.Error.title)
                    .font(.title)
                    .bold()
                    .padding(.bottom)
                    .accessibilityAddTraits(.isHeader)

                Text(Localization.CreateAccount.Error.message)
                    .font(.title3)

                // TODO: it would be nice to have the actual error message here
            }
            .padding()
        }
        .safeAreaInset(edge: .bottom) {
            RoundedButton({
                dismiss()
            }) {
                Text(Localization.CreateAccount.Error.dismissButtonTitle)
            }
            .accessibilityIdentifier(AccessibilityIdentifier.SignIn.failureClose)
            .padding()
            .background(.bar)
        }
    }
}

#Preview {
    SignInErrorView()
}

#Preview("Largest text") {
    SignInErrorView()
        .environment(\.dynamicTypeSize, .accessibility5)
}
