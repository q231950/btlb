//
//  SignInFailureView.swift
//
//
//  Created by Martin Kim Dung-Pham on 06.12.23.
//

import Foundation
import SwiftUI

import AccessibilityIdentifiers
import LibraryCore
import LibraryUI
import Localization
import Utilities

struct SignInFailureView: View {
    
    class ViewModel: ObservableObject {
        @Published var showPasswordResetPage = false
        var shouldShowPasswordReset: Bool {
            passwordResetUrl != nil
        }

        var hints: [String] {
            var hints = [
                Localization.CreateAccount.Failure.failureHint1,
                Localization.CreateAccount.Failure.failureHint2,
                Localization.CreateAccount.Failure.failureHint3
            ]

            if passwordResetUrl != nil {
                hints += [
                    Localization.CreateAccount.Failure.failureHint4(resetButtonName: Localization.CreateAccount.Failure.resetPasswordButtonTitle)
                ]
            }

            return hints
        }

        let passwordResetUrl: URL?
        
        init(library: LibraryModel?) {
            self.passwordResetUrl = library?.isPublicHamburg ?? false ? URL(string: "https://www.buecherhallen.de/passwort-zuruecksetzen.html") : nil
        }
    }

    @Environment(\.dismiss) var dismiss: DismissAction
    @ScaledMetric(relativeTo: .largeTitle) private var symbolSize: CGFloat = 60
    @ObservedObject private var viewModel: ViewModel
    
    init(viewModel: ViewModel) {
        self.viewModel = viewModel
    }

    var body: some View {
        // Scrolls, so the hints can be read to the end at large text sizes, while the buttons stay reachable below.
        ScrollView {
            VStack {
                Image(systemName: "rectangle.and.pencil.and.ellipsis")
                    .symbolRenderingMode(.palette)
                    .foregroundStyle(Color.primary, Color.red)
                    .font(.system(size: symbolSize))
                    .padding(.top, 60)
                    // Decoration, the title below says it.
                    .accessibilityHidden(true)

                Text(Localization.CreateAccount.Failure.title)
                    .font(.title)
                    .bold()
                    .padding()
                    .accessibilityAddTraits(.isHeader)

                Spacer()
                    .frame(height: 10)

                VStack {
                    ForEach(viewModel.hints, id: \.self) { bullet in
                        Text(bullet)
                            .font(.body)
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.bottom, 15)
                            .padding([.leading, .trailing], 10)
                    }
                }
                .padding()
            }
            .padding()
        }
        .safeAreaInset(edge: .bottom) {
            VStack {
                RoundedButton({
                    dismiss()
                }) {
                    Text(Localization.CreateAccount.Failure.dismissButtonTitle)
                }
                .accessibilityIdentifier(AccessibilityIdentifier.SignIn.failureClose)
                .padding(.bottom)

                contentIf(viewModel.shouldShowPasswordReset) {
                    Button {
                        viewModel.showPasswordResetPage.toggle()
                    } label: {
                        Text(Localization.CreateAccount.Failure.resetPasswordButtonTitle)
                            .bold()
                    }
                    .accessibilityIdentifier(AccessibilityIdentifier.SignIn.failureResetPassword)
                }
            }
            .padding()
            .background(.bar)
        }
        .sheet(isPresented: $viewModel.showPasswordResetPage) {
            if let url = viewModel.passwordResetUrl {
                SafariViewWrapper(url: url)
            }
        }
    }
}

#Preview {
    SignInFailureView(viewModel: SignInFailureView.ViewModel(library: LibraryModel(name: "", subtitle: "", identifier: "HAMBURG_PUBLIC")))
}

#Preview("Largest text") {
    SignInFailureView(viewModel: SignInFailureView.ViewModel(library: LibraryModel(name: "", subtitle: "", identifier: "HAMBURG_PUBLIC")))
        .environment(\.dynamicTypeSize, .accessibility5)
}
